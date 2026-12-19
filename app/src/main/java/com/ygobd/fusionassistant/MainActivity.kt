package com.ygobd.fusionassistant

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.ygobd.fusionassistant.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Datos y cache de imagenes (offline)
        Db.init(this)
        AppState.init(this)
        FavStore.init(this)
        CardImages.init(this)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        binding.tabSearch.setOnClickListener { showTab(0) }
        binding.tabDeck.setOnClickListener { showTab(1) }
        binding.tabHand.setOnClickListener { showTab(2) }
        binding.tabCombo.setOnClickListener { showTab(3) }
        binding.tabFavs.setOnClickListener { showTab(4) }

        showTab(savedInstanceState?.getInt(STATE_TAB) ?: 0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_TAB, currentTab)
    }

    override fun onResume() {
        super.onResume()
        if (AppState.wantComboTab) {
            AppState.wantComboTab = false
            showTab(3)
        }
    }

    /** Permite a los fragments cambiar de pestana (p. ej. al abrir una combinacion guardada). */
    fun selectTab(index: Int) = showTab(index)

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_about) {
            showAbout()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun showAbout() {
        val meta = Db.meta()
        val cards = meta["cards"] ?: "?"
        val fusions = meta["fusions"] ?: "?"
        AlertDialog.Builder(this)
            .setTitle(R.string.about_title)
            .setMessage(
                getString(R.string.about_message) +
                        "\n\nCartas: $cards\nFusiones: $fusions"
            )
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun showTab(index: Int) {
        currentTab = index
        val fm = supportFragmentManager
        val tx = fm.beginTransaction()

        // Los fragmentos se buscan por etiqueta: así, tras girar la pantalla, se reutilizan
        // los que restauró el sistema en vez de crear copias superpuestas.
        for (i in TAGS.indices) {
            val f = fm.findFragmentByTag(TAGS[i])
            if (f != null && i != index && !f.isHidden) tx.hide(f)
        }

        val existing = fm.findFragmentByTag(TAGS[index])
        if (existing == null) {
            val f: Fragment = when (index) {
                0 -> SearchFragment()
                1 -> DeckFragment()
                2 -> HandFragment()
                3 -> ComboFragment()
                else -> FavoritesFragment()
            }
            tx.add(R.id.content, f, TAGS[index])
        } else {
            tx.show(existing)
        }
        tx.commit()

        supportActionBar?.title = when (index) {
            0 -> getString(R.string.app_name)
            1 -> getString(R.string.tab_deck)
            2 -> getString(R.string.tab_hand)
            3 -> getString(R.string.tab_combo)
            else -> getString(R.string.tab_favs)
        }
        updateTabs()
    }

    private fun updateTabs() {
        val tabs = listOf(
            Triple(binding.tabSearchIcon, binding.tabSearchText, 0),
            Triple(binding.tabDeckIcon, binding.tabDeckText, 1),
            Triple(binding.tabHandIcon, binding.tabHandText, 2),
            Triple(binding.tabComboIcon, binding.tabComboText, 3),
            Triple(binding.tabFavsIcon, binding.tabFavsText, 4)
        )
        for ((icon, text, idx) in tabs) {
            val color = ContextCompat.getColor(
                this,
                if (idx == currentTab) R.color.icon_tint_selected else R.color.icon_tint
            )
            icon.setColorFilter(color)
            text.setTextColor(color)
        }
    }

    companion object {
        private const val STATE_TAB = "tab"
        private val TAGS = arrayOf("tab_search", "tab_deck", "tab_hand", "tab_combo", "tab_favs")
    }
}
