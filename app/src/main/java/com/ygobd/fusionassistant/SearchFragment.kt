package com.ygobd.fusionassistant

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.ygobd.fusionassistant.databinding.FragmentSearchBinding

class SearchFragment : Fragment() {

    private var _b: FragmentSearchBinding? = null
    private val b get() = _b!!

    private lateinit var adapter: CardsAdapter
    private val handler = Handler(Looper.getMainLooper())
    private var scheduled: Runnable? = null
    private var requestId = 0
    private var totalCards = ""

    private val stateListener: () -> Unit = {
        if (_b != null) runSearch()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _b = FragmentSearchBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = CardsAdapter(
            onClick = { card, _ -> openCard(card.id) },
            actionIcon = R.drawable.ic_star_outline,
            actionTint = R.color.accent_gold,
            onAction = { card, pos ->
                FavStore.toggleCard(card.id)
                adapter.notifyItemChanged(pos)
            },
            dynamicIcon = { card ->
                if (FavStore.isFavCard(card.id)) R.drawable.ic_star else R.drawable.ic_star_outline
            }
        )
        b.list.layoutManager = LinearLayoutManager(requireContext())
        b.list.adapter = adapter

        b.searchInput.doAfterTextChanged { scheduleSearch() }
        b.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard()
                true
            } else {
                false
            }
        }

        AppState.addListener(stateListener)
        runSearch()

        bg {
            val n = Db.meta()["cards"]
            ui {
                if (n != null) {
                    totalCards = n
                    val vb = _b ?: return@ui
                    if (vb.searchInput.text.isNullOrEmpty()) {
                        vb.countText.text = "$n cartas en la base · escribe para buscar"
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        scheduled?.let { handler.removeCallbacks(it) }
        AppState.removeListener(stateListener)
        _b = null
        super.onDestroyView()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && _b != null) runSearch()
    }

    override fun onResume() {
        super.onResume()
        if (_b != null && !isHidden) adapter.notifyDataSetChanged()
    }

    private fun scheduleSearch() {
        scheduled?.let { handler.removeCallbacks(it) }
        val r = Runnable { runSearch() }
        scheduled = r
        handler.postDelayed(r, 220)
    }

    private fun runSearch() {
        val view = _b ?: return
        val query = view.searchInput.text?.toString()?.trim() ?: ""
        val game = AppState.gameFilter
        val token = ++requestId

        bg {
            val results = Db.searchCards(query, game)
            ui {
                if (token != requestId) return@ui
                val vb = _b ?: return@ui
                adapter.submit(results)
                if (query.isEmpty()) {
                    vb.countText.text = if (totalCards.isNotEmpty())
                        "$totalCards cartas en la base · escribe para buscar"
                    else "Escribe para buscar"
                    vb.empty.visibility = View.INVISIBLE
                    vb.empty.text = getString(R.string.empty_search)
                } else {
                    vb.countText.text = "${results.size} resultado(s)"
                    vb.empty.visibility = if (results.isEmpty()) View.VISIBLE else View.GONE
                    vb.empty.text = getString(R.string.no_results)
                }
            }
        }
    }

    private fun openCard(id: Int) {
        startActivity(Intent(requireContext(), CardActivity::class.java).putExtra(CardActivity.EXTRA_ID, id))
    }

    private fun hideKeyboard() {
        val imm = requireContext()
            .getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(b.searchInput.windowToken, 0)
    }
}
