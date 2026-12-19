package com.ygobd.fusionassistant

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.ygobd.fusionassistant.databinding.FragmentDeckBinding

class DeckFragment : Fragment() {

    private var _b: FragmentDeckBinding? = null
    private val b get() = _b!!

    private lateinit var searchAdapter: CardsAdapter
    private lateinit var deckAdapter: CardsAdapter

    private val handler = Handler(Looper.getMainLooper())
    private var scheduled: Runnable? = null
    private var searchRequest = 0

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
            onLongClick = { _, pos -> AppState.removeFromDeck(pos) }
        )

        b.searchList.layoutManager = LinearLayoutManager(requireContext())
        b.searchList.adapter = searchAdapter

        b.deckList.layoutManager = GridLayoutManager(requireContext(), 2)
        b.deckList.adapter = deckAdapter

        b.searchInput.doAfterTextChanged { scheduleSearch() }
        b.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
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
        if (!hidden && _b != null) refreshAll()
    }

    private fun refreshAll() {
        val ids = AppState.deckIds.toList()

        b.deckCount.text = getString(R.string.deck_count, ids.size)
        b.empty.visibility = if (ids.isEmpty()) View.VISIBLE else View.GONE

        // Cargar cartas del mazo
        bg {
            val cards = Db.cardsByIds(ids)
            ui {
                if (_b == null) return@ui
                deckAdapter.submit(cards)
            }
        }
    }

    private fun addToDeck(card: CardLite) {
        AppState.addToDeck(card.id)
        b.searchInput.setText("")
        b.searchList.visibility = View.GONE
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
            vb.searchList.visibility = View.GONE
            return
        }
        val token = ++searchRequest
        bg {
            val results = Db.searchCards(query, AppState.gameFilter, 40)
            ui {
                if (token != searchRequest || _b == null) return@ui
                searchAdapter.submit(results)
                vb.searchList.visibility = if (results.isNotEmpty()) View.VISIBLE else View.GONE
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
}
