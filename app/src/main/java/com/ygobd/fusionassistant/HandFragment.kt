package com.ygobd.fusionassistant

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.ygobd.fusionassistant.databinding.FragmentHandBinding

class HandFragment : Fragment() {

    private var _b: FragmentHandBinding? = null
    private val b get() = _b!!

    private lateinit var handAdapter: SimpleCardsAdapter
    private lateinit var fieldAdapter: SimpleCardsAdapter
    private lateinit var fusionAdapter: ComboHitAdapter
    private lateinit var searchAdapter: CardsAdapter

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
        fieldAdapter = SimpleCardsAdapter(
            onClick = { card, _ -> openCard(card.id) },
            onDoubleClick = { _, pos -> AppState.removeFromField(pos) }
        )
        handAdapter = SimpleCardsAdapter(
            onClick = { _, pos ->
                val handIdxList = AppState.handIndices.toList()
                if (pos in handIdxList.indices) {
                    AppState.addToFieldFromHand(handIdxList[pos])
                }
            }
        )
        fusionAdapter = ComboHitAdapter { hit ->
            AppState.addFusionToField(hit.result.id, hit.componentIndices)
        }
        searchAdapter = CardsAdapter(onClick = { card, _ ->
            // Encontrar el primer indice de esta carta en el mazo que no esté en mano
            val pos = AppState.deckIds.indices.firstOrNull {
                AppState.deckIds[it] == card.id && !AppState.handIndices.contains(it)
            }
            if (pos != null) {
                AppState.toggleHand(pos)
            }
            b.searchInput.setText("")
            b.searchOverlay.visibility = View.GONE
            hideKeyboard()
        })

        b.fieldList.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        b.fieldList.adapter = fieldAdapter

        b.handList.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        b.handList.adapter = handAdapter

        b.fusionList.layoutManager = LinearLayoutManager(requireContext())
        b.fusionList.adapter = fusionAdapter

        b.searchList.layoutManager = LinearLayoutManager(requireContext())
        b.searchList.adapter = searchAdapter

        b.searchInput.doAfterTextChanged { runSearch() }
        b.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard()
                true
            } else {
                false
            }
        }

        AppState.addListener(stateListener)
        refreshAll()
    }

    override fun onDestroyView() {
        AppState.removeListener(stateListener)
        _b = null
        super.onDestroyView()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        if (!hidden && _b != null) refreshAll()
    }

    private fun refreshAll() {
        val deckSnapshot = AppState.deckIds.toList()
        val handIdxSnapshot = AppState.handIndices.toList()
        val fieldSnapshot = AppState.fieldIds.toList()
        val gameFilter = AppState.gameFilter

        bg {
            val handCardIds = handIdxSnapshot.mapNotNull { deckSnapshot.getOrNull(it) }
            val handCards = Db.cardsByIds(handCardIds)
            val fieldCards = Db.cardsByIds(fieldSnapshot)

            // Fusiones: Mano + Campo
            val combinedIds = handCardIds + fieldSnapshot
            val hits = Db.combo(combinedIds, gameFilter)

            // Ajustar los hits para que componentIndices se refiera a handIndices
            val adjustedHits = hits.map { hit ->
                val filteredComponents = hit.componentIndices
                    .filter { it < handCardIds.size }
                    .map { handIdxSnapshot[it] }
                hit.copy(componentIndices = filteredComponents)
            }

            ui {
                val vb = _b ?: return@ui
                handAdapter.submit(handCards)
                fieldAdapter.submit(fieldCards)
                fusionAdapter.submit(adjustedHits)

                val hasFusions = adjustedHits.isNotEmpty()
                vb.fusionList.visibility = if (hasFusions) View.VISIBLE else View.GONE
                vb.fusionEmpty.visibility = if (hasFusions) View.GONE else View.VISIBLE
            }
        }
    }

    private fun runSearch() {
        val query = b.searchInput.text.toString().trim()
        if (query.isEmpty()) {
            b.searchOverlay.visibility = View.GONE
            return
        }

        bg {
            val deckIds = AppState.deckIds.toList()
            val deckCards = Db.cardsByIds(deckIds).distinctBy { it.id }
            val results = deckCards.filter { 
                it.name.contains(query, ignoreCase = true) || it.id.toString() == query 
            }
            ui {
                if (_b == null) return@ui
                searchAdapter.submit(results)
                b.searchOverlay.visibility = View.VISIBLE
            }
        }
    }

    private fun openCard(id: Int) {
        startActivity(Intent(requireContext(), CardActivity::class.java).putExtra(CardActivity.EXTRA_ID, id))
    }

    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(b.searchInput.windowToken, 0)
    }
}
