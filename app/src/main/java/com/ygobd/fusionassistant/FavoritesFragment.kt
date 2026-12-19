package com.ygobd.fusionassistant

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.ygobd.fusionassistant.databinding.FragmentFavoritesBinding

/** Combinaciones guardadas y cartas favoritas. */
class FavoritesFragment : Fragment() {

    private var _b: FragmentFavoritesBinding? = null
    private val b get() = _b!!

    private lateinit var comboAdapter: SavedComboAdapter
    private lateinit var cardAdapter: CardsAdapter
    private var request = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _b = FragmentFavoritesBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        comboAdapter = SavedComboAdapter(
            onLoad = { combo ->
                AppState.setCombo(combo.ids)
                (activity as? MainActivity)?.selectTab(3)
            },
            onDelete = { combo ->
                FavStore.deleteCombo(combo.label, combo.ids)
                refresh()
            }
        )
        cardAdapter = CardsAdapter(
            onClick = { card, _ -> openCard(card.id) },
            actionIcon = R.drawable.ic_star,
            actionTint = R.color.accent_gold,
            onAction = { card, _ ->
                FavStore.toggleCard(card.id)   // en esta lista, tocar la estrella la quita
                refresh()
            }
        )

        b.comboList.layoutManager = LinearLayoutManager(requireContext())
        b.comboList.adapter = comboAdapter
        b.cardList.layoutManager = LinearLayoutManager(requireContext())
        b.cardList.adapter = cardAdapter

        refresh()
    }

    override fun onResume() {
        super.onResume()
        if (_b != null) refresh()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && _b != null) refresh()
    }

    override fun onDestroyView() {
        _b = null
        super.onDestroyView()
    }

    private fun refresh() {
        if (_b == null) return
        val token = ++request
        val ids = FavStore.favCardIds()
        val combos = FavStore.savedCombos()

        bg {
            val cards = Db.cardsByIds(ids)
            ui {
                if (token != request) return@ui
                val vb = _b ?: return@ui
                cardAdapter.submit(cards)
                comboAdapter.submit(combos)
                vb.emptyCards.visibility = if (cards.isEmpty()) View.VISIBLE else View.GONE
                vb.emptyCombos.visibility = if (combos.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun openCard(id: Int) {
        startActivity(Intent(requireContext(), CardActivity::class.java).putExtra(CardActivity.EXTRA_ID, id))
    }
}
