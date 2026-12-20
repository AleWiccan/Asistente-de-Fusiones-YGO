package com.ygobd.fusionassistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.ygobd.fusionassistant.databinding.FragmentDeckBinding

/**
 * Mazo: hasta [AppState.MAX_DECK] cartas, guardadas en el dispositivo.
 * Se añaden buscando por nombre o contraseña y se quitan con la ✕.
 */
class DeckFragment : Fragment() {

    private var _b: FragmentDeckBinding? = null
    private val b get() = _b!!

    private lateinit var searchAdapter: CardsAdapter
    private lateinit var deckAdapter: CardsAdapter

    private val handler = Handler(Looper.getMainLooper())
    private var scheduled: Runnable? = null
    private var searchRequest = 0
    private var deckRequest = 0

    private val stateListener: () -> Unit = {
        if (_b != null) refreshAll()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _b = FragmentDeckBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        searchAdapter = CardsAdapter(onClick = { card, _ -> addToDeck(card) })

        deckAdapter = CardsAdapter(
            onClick = { card, _ -> openCard(card.id) },
            actionIcon = R.drawable.ic_close,
            onAction = { _, pos -> AppState.removeFromDeck(pos) }
        )

        b.searchList.layoutManager = LinearLayoutManager(requireContext())
        b.searchList.adapter = searchAdapter

        b.deckList.layoutManager = LinearLayoutManager(requireContext())
        b.deckList.adapter = deckAdapter

        b.searchInput.doAfterTextChanged { scheduleSearch() }
        b.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard()
                true
            } else {
                false
            }
        }
        b.btnClearDeck.setOnClickListener { AppState.clearDeck() }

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
        val ids = AppState.deckIds.toList()

        b.deckCount.text = getString(R.string.deck_count, ids.size, AppState.MAX_DECK, AppState.gameLabel())
        b.btnClearDeck.isEnabled = ids.isNotEmpty()
        updateEmpty()

        val token = ++deckRequest
        bg {
            val cards = Db.cardsByIds(ids)
            ui {
                if (token != deckRequest || _b == null) return@ui
                deckAdapter.submit(cards)
            }
        }
    }

    private fun updateEmpty() {
        val vb = _b ?: return
        val searching = vb.searchList.visibility == View.VISIBLE
        vb.empty.visibility =
            if (AppState.deckIds.isEmpty() && !searching) View.VISIBLE else View.GONE
    }

    private fun addToDeck(card: CardLite) {
        if (!AppState.addToDeck(card.id)) {
            Toast.makeText(
                requireContext(),
                getString(R.string.deck_full, AppState.MAX_DECK),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        Toast.makeText(
            requireContext(),
            getString(R.string.deck_added, card.name, AppState.gameLabel()),
            Toast.LENGTH_SHORT
        ).show()
        b.searchInput.setText("")
        b.searchList.visibility = View.GONE
        updateEmpty()
        hideKeyboard()
    }

    private fun scheduleSearch() {
        scheduled?.let { handler.removeCallbacks(it) }
        val r = Runnable { runSearch() }
        scheduled = r
        handler.postDelayed(r, 250)
    }

    private fun runSearch() {
        val vb = _b ?: return
        val query = vb.searchInput.text?.toString()?.trim() ?: ""
        if (query.isEmpty()) {
            searchRequest++
            vb.searchList.visibility = View.GONE
            updateEmpty()
            return
        }
        val game = AppState.gameFilter
        val token = ++searchRequest
        bg {
            val results = Db.searchCards(query, game, 60)
            ui {
                if (token != searchRequest || _b == null) return@ui
                searchAdapter.submit(results)
                b.searchList.visibility = if (results.isNotEmpty()) View.VISIBLE else View.GONE
                updateEmpty()
            }
        }
    }

    private fun openCard(id: Int) {
        startActivity(Intent(requireContext(), CardActivity::class.java).putExtra(CardActivity.EXTRA_ID, id))
    }

    private fun hideKeyboard() {
        val imm = requireContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(b.searchInput.windowToken, 0)
    }
}
