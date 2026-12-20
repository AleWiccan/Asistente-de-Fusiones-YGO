package com.ygobd.fusionassistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.ygobd.fusionassistant.databinding.FragmentHandBinding

/**
 * Mano: se busca entre las cartas del mazo y las que salen de fusionarlas, se
 * agregan a una selección de hasta [AppState.MAX_HAND] cartas y se muestran
 * todas las fusiones posibles de esa selección.
 */
class HandFragment : Fragment() {

    private var _b: FragmentHandBinding? = null
    private val b get() = _b!!

    private lateinit var optionAdapter: HandOptionAdapter
    private lateinit var fusionAdapter: ComboHitAdapter

    /** Cartas del mazo + cartas obtenibles por fusión entre cartas del mazo (todos los juegos). */
    private var allOptions: List<HandOption> = emptyList()

    private var refreshToken = 0

    private val stateListener: () -> Unit = {
        if (_b != null) refreshAll()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _b = FragmentHandBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        optionAdapter = HandOptionAdapter { addOption(it) }
        fusionAdapter = ComboHitAdapter { openCard(it.result.id) }

        b.optionList.layoutManager = LinearLayoutManager(requireContext())
        b.optionList.adapter = optionAdapter
        b.fusionList.layoutManager = LinearLayoutManager(requireContext())
        b.fusionList.adapter = fusionAdapter

        b.searchInput.doAfterTextChanged { runSearch() }
        b.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard()
                true
            } else {
                false
            }
        }
        b.btnClearHand.setOnClickListener { AppState.clearHand() }

        AppState.addListener(stateListener)
        refreshAll()
    }

    override fun onDestroyView() {
        AppState.removeListener(stateListener)
        _b = null
        super.onDestroyView()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && _b != null) refreshAll()
    }

    // ------------------------------------------------------------------
    //  Carga de datos
    // ------------------------------------------------------------------

    private fun refreshAll() {
        val deck = AppState.deckIds.toList()
        val hand = AppState.handIds.toList()
        val game = AppState.gameFilter
        val token = ++refreshToken

        bg {
            val deckCards = Db.cardsByIds(deck)
            // Fusiones posibles entre las cartas del mazo (siempre con todos los juegos;
            // el filtro se aplica después, al mostrar).
            val deckHits = Db.combo(deck, Db.GAME_ALL)

            val options = ArrayList<HandOption>()
            val recipesByResult = LinkedHashMap<Int, MutableList<ComboHit>>()
            for (h in deckHits) recipesByResult.getOrPut(h.result.id) { ArrayList() }.add(h)

            val seen = HashSet<Int>()
            for (c in deckCards) {
                if (seen.add(c.id)) {
                    options.add(HandOption(c, true, recipesByResult[c.id] ?: emptyList()))
                }
            }
            for ((id, recipes) in recipesByResult) {
                if (seen.add(id)) options.add(HandOption(recipes[0].result, false, recipes))
            }

            val handCards = Db.cardsByIds(hand)
            val hits = Db.combo(hand, game)

            ui {
                if (token != refreshToken || !isAdded) return@ui
                val vb = _b ?: return@ui

                // Si se quitó una carta del mazo, se descartan las de la mano que ya no se pueden obtener.
                val valid = options.map { it.card.id }.toSet()
                if (hand.any { it !in valid }) {
                    AppState.retainHand(valid)   // vuelve a disparar refreshAll()
                    return@ui
                }

                allOptions = options
                renderChips(handCards)
                fusionAdapter.submit(hits)

                vb.handCount.text = getString(R.string.hand_count, hand.size, AppState.MAX_HAND, AppState.gameLabel())
                vb.btnClearHand.isEnabled = hand.isNotEmpty()

                if (hits.isEmpty()) {
                    vb.fusionEmpty.visibility = View.VISIBLE
                    vb.fusionEmpty.text = when {
                        deck.isEmpty() -> getString(R.string.hand_no_deck)
                        hand.size < 2 -> getString(R.string.hand_need_two)
                        else -> getString(R.string.hand_no_fusions)
                    }
                    vb.fusionInfo.text = ""
                } else {
                    vb.fusionEmpty.visibility = View.GONE
                    vb.fusionInfo.text = getString(R.string.hand_fusions_count, hits.size, AppState.gameLabel())
                }

                runSearch()
            }
        }
    }

    private fun renderChips(cards: List<CardLite>) {
        val vb = _b ?: return
        val ctx = requireContext()
        vb.chips.removeAllViews()
        if (cards.isEmpty()) {
            vb.chips.addView(TextView(ctx).apply {
                text = getString(R.string.hand_empty_chips)
                textSize = 13f
                setTextColor(ContextCompat.getColor(ctx, R.color.text_disabled))
                setPadding(0, ctx.dp(8f), 0, ctx.dp(8f))
            })
            return
        }
        for (c in cards) {
            val chip = makeChip(ctx, "${c.name}  ✕", true) { AppState.removeFromHand(c.id) }
            vb.chips.addView(chip, LinearLayout.LayoutParams(-2, -2).apply {
                marginEnd = ctx.dp(6f)
            })
        }
    }

    // ------------------------------------------------------------------
    //  Búsqueda dentro del mazo y sus fusiones
    // ------------------------------------------------------------------

    private fun matchesGame(games: String, game: String) =
        game == Db.GAME_ALL || games.contains(game)

    private fun runSearch() {
        val vb = _b ?: return
        val query = vb.searchInput.text?.toString()?.trim() ?: ""
        if (query.isEmpty()) {
            vb.optionList.visibility = View.GONE
            vb.optionEmpty.visibility = View.GONE
            return
        }
        val game = AppState.gameFilter
        val q = query.lowercase()
        val pwd = query.replace("-", "").replace(" ", "")

        val found = ArrayList<Pair<HandOption, String>>()
        for (o in allOptions) {
            val c = o.card
            val textMatch = c.name.lowercase().contains(q) ||
                    (pwd.isNotEmpty() && c.password?.startsWith(pwd, ignoreCase = true) == true)
            if (!textMatch) continue

            val recipes = o.recipes.filter { matchesGame(it.games, game) }
            val deckOk = o.inDeck && matchesGame(c.games, game)
            if (!deckOk && recipes.isEmpty()) continue

            val note = if (deckOk) {
                getString(R.string.hand_in_deck)
            } else {
                val r = recipes[0]
                val more = if (recipes.size > 1) " (+${recipes.size - 1})" else ""
                getString(R.string.hand_by_fusion, r.a.name, r.b.name) + more
            }
            found.add(o to note)
        }

        found.sortWith(
            compareBy<Pair<HandOption, String>>(
                { if (it.first.card.name.lowercase().startsWith(q)) 0 else 1 },
                { if (it.first.inDeck) 0 else 1 },
                { it.first.card.name.lowercase() }
            )
        )

        optionAdapter.submit(found.take(100))
        vb.optionList.visibility = if (found.isNotEmpty()) View.VISIBLE else View.GONE
        vb.optionEmpty.visibility = if (found.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun addOption(option: HandOption) {
        when (AppState.addToHand(option.card.id)) {
            AppState.AddResult.ADDED -> {
                b.searchInput.setText("")
                hideKeyboard()
            }
            AppState.AddResult.FULL -> toast(getString(R.string.hand_full, AppState.MAX_HAND))
            AppState.AddResult.DUPLICATE -> toast(getString(R.string.hand_duplicate))
        }
    }

    // ------------------------------------------------------------------
    //  Utilidades
    // ------------------------------------------------------------------

    private fun toast(msg: String) {
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }

    private fun openCard(id: Int) {
        startActivity(Intent(requireContext(), CardActivity::class.java).putExtra(CardActivity.EXTRA_ID, id))
    }

    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(b.searchInput.windowToken, 0)
    }
}
