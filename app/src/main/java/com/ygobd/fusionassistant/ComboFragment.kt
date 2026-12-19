package com.ygobd.fusionassistant

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.ygobd.fusionassistant.databinding.FragmentComboBinding

/**
 * Combinador: se eligen varias cartas y se muestran todas las fusiones
 * posibles entre ellas.
 */
class ComboFragment : Fragment() {

    private var _b: FragmentComboBinding? = null
    private val b get() = _b!!

    private lateinit var searchAdapter: CardsAdapter
    private lateinit var resultAdapter: ComboHitAdapter

    private val handler = Handler(Looper.getMainLooper())
    private var scheduled: Runnable? = null

    private var searchRequest = 0
    private var comboRequest = 0
    private var chipsRequest = 0

    private val stateListener: () -> Unit = {
        if (_b != null) refreshAll()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _b = FragmentComboBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        searchAdapter = CardsAdapter(onClick = { card, _ -> addCard(card) })
        resultAdapter = ComboHitAdapter { openCard(it.result.id) }

        b.searchList.layoutManager = LinearLayoutManager(requireContext())
        b.searchList.adapter = searchAdapter
        b.resultList.layoutManager = LinearLayoutManager(requireContext())
        b.resultList.adapter = resultAdapter

        b.searchInput.doAfterTextChanged { scheduleSearch() }
        b.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard()
                true
            } else {
                false
            }
        }
        b.btnClear.setOnClickListener {
            AppState.clearCombo()
            b.searchInput.setText("")
        }
        b.btnSave.setOnClickListener { saveCombo() }

        AppState.addListener(stateListener)
        refreshAll()
    }

    override fun onDestroyView() {
        scheduled?.let { handler.removeCallbacks(it) }
        AppState.removeListener(stateListener)
        _b = null
        super.onDestroyView()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && _b != null) refreshAll()
    }

    private fun refreshAll() {
        renderChips()
        refreshResults()
        updateEmpty()
    }

    // ------------------------------------------------------------------
    //  Seleccion
    // ------------------------------------------------------------------

    private fun addCard(card: CardLite) {
        if (AppState.addToCombo(card.id)) {
            b.searchInput.setText("")
            b.searchList.visibility = View.GONE
            updateEmpty()
        } else {
            Toast.makeText(requireContext(), "Ya está en la combinación", Toast.LENGTH_SHORT).show()
        }
    }

    private fun renderChips() {
        val ids = AppState.comboIds.toList()
        b.chips.removeAllViews()

        if (ids.isEmpty()) {
            val tv = TextView(requireContext()).apply {
                text = "Ninguna carta seleccionada"
                textSize = 13f
                setTextColor(ContextCompat.getColor(requireContext(), R.color.text_disabled))
                setPadding(0, dpLocal(8f), 0, dpLocal(8f))
            }
            b.chips.addView(tv)
            return
        }

        // Placeholder inmediato con los ids; luego se reemplaza con los nombres
        val token = ++chipsRequest
        bg {
            val cards = Db.cardsByIds(ids)
            ui {
                if (token != chipsRequest || !isAdded) return@ui
                val vb = _b ?: return@ui
                vb.chips.removeAllViews()
                val ctx = requireContext()
                for (c in cards) {
                    val chip = TextView(ctx).apply {
                        text = "${c.name}  ✕"
                        textSize = 13f
                        setPadding(ctx.dp(12f), ctx.dp(6f), ctx.dp(12f), ctx.dp(6f))
                        background = ContextCompat.getDrawable(ctx, R.drawable.bg_segmented_item)
                        isSelected = true
                        setTextColor(ContextCompat.getColorStateList(ctx, R.color.segmented_text))
                        setOnClickListener { AppState.removeFromCombo(c.id) }
                    }
                    vb.chips.addView(chip, LinearLayout.LayoutParams(-2, -2).apply {
                        marginEnd = ctx.dp(6f)
                    })
                }
            }
        }
    }

    // ------------------------------------------------------------------
    //  Resultados
    // ------------------------------------------------------------------

    private fun refreshResults() {
        val ids = AppState.comboIds.toList()
        val game = AppState.gameFilter

        if (ids.size < 2) {
            resultAdapter.submit(emptyList())
            b.resultInfo.text = if (ids.size == 1) "Añade otra carta para ver sus fusiones" else "Añade cartas para combinarlas entre sí"
            updateEmpty()
            return
        }

        val token = ++comboRequest
        bg {
            val hits = Db.combo(ids, game)
            ui {
                if (token != comboRequest) return@ui
                if (_b == null || !isAdded) return@ui
                resultAdapter.submit(hits)
                b.resultInfo.text = "${hits.size} combinación(es) · ${ids.size} cartas · ${AppState.gameLabel()}"
                updateEmpty()
            }
        }
    }

    private fun updateEmpty() {
        val vb = _b ?: return
        val searching = vb.searchInput.text?.toString()?.trim()?.isNotEmpty() == true
        if (searching) {
            vb.empty.visibility = if (searchAdapter.itemCount == 0) View.VISIBLE else View.GONE
            vb.empty.text = getString(R.string.no_results)
        } else if (AppState.comboIds.size < 2) {
            vb.empty.visibility = View.VISIBLE
            vb.empty.text = "Busca arriba y añade al menos 2 cartas.\nVerás todas sus fusiones posibles."
        } else {
            vb.empty.visibility = if (resultAdapter.itemCount == 0) View.VISIBLE else View.GONE
            vb.empty.text = "Ninguna combinación de las cartas elegidas produce una fusión con este filtro."
        }
    }

    // ------------------------------------------------------------------
    //  Busqueda para anadir
    // ------------------------------------------------------------------

    private fun scheduleSearch() {
        scheduled?.let { handler.removeCallbacks(it) }
        val r = Runnable { runSearch() }
        scheduled = r
        handler.postDelayed(r, 220)
    }

    private fun runSearch() {
        val vb = _b ?: return
        val query = vb.searchInput.text?.toString()?.trim() ?: ""
        if (query.isEmpty()) {
            vb.searchList.visibility = View.GONE
            searchAdapter.submit(emptyList())
            updateEmpty()
            return
        }
        val game = AppState.gameFilter
        val token = ++searchRequest
        bg {
            val results = Db.searchCards(query, game, 60)
            ui {
                if (token != searchRequest) return@ui
                if (!isAdded) return@ui
                val v = _b ?: return@ui
                searchAdapter.submit(results)
                v.searchList.visibility = View.VISIBLE
                updateEmpty()
            }
        }
    }

    // ------------------------------------------------------------------
    //  Acciones
    // ------------------------------------------------------------------

    private fun saveCombo() {
        val ids = AppState.comboIds.toList()
        if (ids.size < 2) {
            Toast.makeText(requireContext(), "Añade al menos 2 cartas", Toast.LENGTH_SHORT).show()
            return
        }
        bg {
            val names = Db.cardsByIds(ids).map { it.name }
            val label = names.joinToString(" + ")
            ui {
                FavStore.saveCombo(label, ids)
                Toast.makeText(requireContext(), "Combinación guardada", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openCard(id: Int) {
        startActivity(Intent(requireContext(), CardActivity::class.java).putExtra(CardActivity.EXTRA_ID, id))
    }

    private fun hideKeyboard() {
        val imm = requireContext()
            .getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        imm?.hideSoftInputFromWindow(b.searchInput.windowToken, 0)
    }

    private fun dpLocal(v: Float): Int = requireContext().dp(v)
}
