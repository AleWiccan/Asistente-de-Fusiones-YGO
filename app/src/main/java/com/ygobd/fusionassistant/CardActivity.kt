package com.ygobd.fusionassistant

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.ygobd.fusionassistant.databinding.ActivityCardBinding

/** Ficha de carta: datos, fusiones, formas de conseguirla y equipos. */
class CardActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "card_id"
        private const val PAGE = 50
    }

    private lateinit var b: ActivityCardBinding

    private var cardId = 0
    private var card: CardFull? = null
    private var variants: List<Variant> = emptyList()
    private var selectedVariant = 0

    private lateinit var fuseAdapter: FusionAdapter
    private lateinit var waysAdapter: PairAdapter

    private var fuseOffset = 0
    private var fuseTotal = 0
    private var waysOffset = 0
    private var waysTotal = 0
    private var loadingFuse = false
    private var loadingWays = false
    private var fuseToken = 0
    private var waysToken = 0
    private var alive = true

    private val filterListener: () -> Unit = {
        if (alive && card != null) {
            variantIndexFor(AppState.gameFilter)?.let { selectedVariant = it }
            renderVariantBar()
            renderStats()
            loadFusions(true)
            loadWays(true)
        }
    }

    /** Índice de la variante (YFM / FL) que corresponde al filtro de juego; null si es "Ambos" o no existe. */
    private fun variantIndexFor(game: String): Int? {
        if (game == Db.GAME_ALL) return null
        return variants.indexOfFirst { it.game == game }.takeIf { it >= 0 }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Db.init(this)
        AppState.init(this)
        FavStore.init(this)
        CardImages.init(this)

        b = ActivityCardBinding.inflate(layoutInflater)
        setContentView(b.root)

        setSupportActionBar(b.toolbar)
        b.toolbar.title = ""
        b.toolbar.setNavigationIcon(R.drawable.ic_back)
        b.toolbar.navigationIcon?.setTint(ContextCompat.getColor(this, R.color.on_brand))
        b.toolbar.setNavigationOnClickListener { finish() }

        cardId = intent.getIntExtra(EXTRA_ID, 0)
        if (cardId <= 0) {
            finish()
            return
        }

        fuseAdapter = FusionAdapter { openCard(it.id) }
        waysAdapter = PairAdapter { openCard(it.id) }
        b.fuseList.layoutManager = LinearLayoutManager(this)
        b.fuseList.adapter = fuseAdapter
        b.waysList.layoutManager = LinearLayoutManager(this)
        b.waysList.adapter = waysAdapter

        b.btnFav.setOnClickListener { toggleFav() }
        b.btnCombo.setOnClickListener { addToCombo() }
        b.btnDeck.setOnClickListener { addToDeck() }
        b.btnMoreFuse.setOnClickListener { loadFusions(false) }
        b.btnMoreWays.setOnClickListener { loadWays(false) }

        AppState.addListener(filterListener)
        load()
    }

    override fun onDestroy() {
        alive = false
        AppState.removeListener(filterListener)
        super.onDestroy()
    }

    // ------------------------------------------------------------------
    //  Carga inicial
    // ------------------------------------------------------------------

    private fun load() {
        bg {
            val c = Db.card(cardId)
            if (c == null) {
                ui { finish() }
                return@bg
            }
            val vs = Db.variants(cardId)
            val equips = Db.equips(cardId)
            ui {
                if (!alive) return@ui
                card = c
                variants = if (vs.isEmpty()) {
                    listOf(
                        Variant(
                            c.id, "YFM", c.type, c.attribute, c.level, c.attack, c.defense,
                            c.star1, c.star2, c.password, c.description
                        )
                    )
                } else {
                    vs
                }
                selectedVariant = variantIndexFor(AppState.gameFilter) ?: 0
                renderHeader()
                renderEquips(equips.first, equips.second)
                loadFusions(true)
                loadWays(true)
            }
        }
    }

    private fun renderHeader() {
        val c = card ?: return
        supportActionBar?.title = c.name
        b.name.text = c.name
        addGameBadges(b.badges, c.games)
        b.imgArt.loadArt(c.img, 224, 320)
        updateFavButton()
        renderVariantBar()
        renderStats()
    }

    private fun renderVariantBar() {
        b.variantBar.removeAllViews()
        if (variants.size < 2) {
            b.variantBar.visibility = View.GONE
            return
        }
        b.variantBar.visibility = View.VISIBLE

        val label = TextView(this).apply {
            text = "Estadísticas:"
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@CardActivity, R.color.text_secondary))
        }
        b.variantBar.addView(label, LinearLayout.LayoutParams(-2, -2).apply {
            marginEnd = dp(8f)
        })

        variants.forEachIndexed { i, v ->
            val chip = makeChip(this, v.game, i == selectedVariant) {
                selectedVariant = i
                renderVariantBar()
                renderStats()
            }
            b.variantBar.addView(chip, LinearLayout.LayoutParams(-2, -2).apply {
                marginEnd = dp(6f)
            })
        }
    }

    private fun renderStats() {
        val c = card ?: return
        val v = variants.getOrNull(selectedVariant) ?: return

        b.typeText.text = v.type ?: "—"
        b.typeIcon.loadTypeIcon(v.type)
        b.attrText.text = v.attribute ?: "—"
        b.attrIcon.loadAttrIcon(v.attribute)

        b.statText.text = "Nivel ${v.level ?: "—"}   ·   ATK ${v.attack ?: "—"} / DEF ${v.defense ?: "—"}"
        b.starText.text = "Guardian Stars: ${v.star1 ?: "—"} / ${v.star2 ?: "—"}"
        b.pwdText.text = "Contraseña: ${v.password ?: "—"}"

        val desc = v.description?.takeIf { it.isNotBlank() }
            ?: c.description?.takeIf { it.isNotBlank() }
            ?: "Sin descripción."
        b.descText.text = desc
    }

    // ------------------------------------------------------------------
    //  Fusiones
    // ------------------------------------------------------------------

    private fun loadFusions(reset: Boolean) {
        if (!reset && loadingFuse) return
        loadingFuse = true
        val token = ++fuseToken
        if (reset) {
            fuseOffset = 0
            fuseTotal = 0
            fuseAdapter.submit(emptyList())
            b.btnMoreFuse.visibility = View.GONE
        }
        val game = AppState.gameFilter
        val offset = fuseOffset

        bg {
            val total = Db.countFusionsOf(cardId, game)
            val rows = Db.fusionsOf(cardId, game, PAGE, offset)
            ui {
                if (!alive || token != fuseToken) return@ui
                loadingFuse = false
                fuseTotal = total
                if (reset) fuseAdapter.submit(rows) else fuseAdapter.add(rows)
                fuseOffset = offset + rows.size
                b.fuseTitle.text = getString(R.string.sec_fuses_with) + " ($fuseTotal)"
                b.btnMoreFuse.visibility = if (fuseOffset < fuseTotal) View.VISIBLE else View.GONE
                b.fuseEmpty.visibility = if (fuseTotal == 0) View.VISIBLE else View.GONE
                b.fuseEmpty.text = "No hay fusiones para este filtro de juego."
            }
        }
    }

    private fun loadWays(reset: Boolean) {
        if (!reset && loadingWays) return
        loadingWays = true
        val token = ++waysToken
        if (reset) {
            waysOffset = 0
            waysTotal = 0
            waysAdapter.submit(emptyList())
            b.btnMoreWays.visibility = View.GONE
        }
        val game = AppState.gameFilter
        val offset = waysOffset

        bg {
            val total = Db.countWaysToMake(cardId, game)
            val rows = Db.waysToMake(cardId, game, PAGE, offset)
            ui {
                if (!alive || token != waysToken) return@ui
                loadingWays = false
                waysTotal = total
                if (reset) waysAdapter.submit(rows) else waysAdapter.add(rows)
                waysOffset = offset + rows.size
                b.waysTitle.text = getString(R.string.sec_obtained) + " ($waysTotal)"
                b.btnMoreWays.visibility = if (waysOffset < waysTotal) View.VISIBLE else View.GONE
                b.waysEmpty.visibility = if (waysTotal == 0) View.VISIBLE else View.GONE
                b.waysEmpty.text = "No se obtiene por fusión con este filtro."
            }
        }
    }

    // ------------------------------------------------------------------
    //  Equipos
    // ------------------------------------------------------------------

    private fun renderEquips(gives: List<CardLite>, takes: List<CardLite>) {
        if (gives.isEmpty() && takes.isEmpty()) {
            b.equipTitle.visibility = View.GONE
            b.equipText.visibility = View.GONE
            return
        }
        b.equipTitle.visibility = View.VISIBLE
        b.equipText.visibility = View.VISIBLE

        val sb = StringBuilder()
        if (gives.isNotEmpty()) {
            sb.append("Equipa a: ").append(gives.joinToString(", ") { it.name })
        }
        if (takes.isNotEmpty()) {
            if (sb.isNotEmpty()) sb.append("\n\n")
            sb.append("Es equipada por: ").append(takes.joinToString(", ") { it.name })
        }
        b.equipText.text = sb.toString()
    }

    // ------------------------------------------------------------------
    //  Acciones
    // ------------------------------------------------------------------

    private fun toggleFav() {
        val added = FavStore.toggleCard(cardId)
        updateFavButton()
        Toast.makeText(
            this,
            if (added) "Añadida a favoritos" else "Quitada de favoritos",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun updateFavButton() {
        b.btnFav.text = getString(
            if (FavStore.isFavCard(cardId)) R.string.btn_fav_del else R.string.btn_fav_add
        )
    }

    private fun addToCombo() {
        val added = AppState.addToCombo(cardId)
        AppState.wantComboTab = true
        Toast.makeText(
            this,
            if (added) "Añadida al combinador" else "Ya estaba en el combinador",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun addToDeck() {
        val added = AppState.addToDeck(cardId)
        Toast.makeText(
            this,
            if (added) "Añadida al mazo ${AppState.gameLabel()} (${AppState.deckIds.size}/${AppState.MAX_DECK})"
            else "El mazo ya tiene ${AppState.MAX_DECK} cartas",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun openCard(id: Int) {
        if (id == cardId) return
        startActivity(Intent(this, CardActivity::class.java).putExtra(EXTRA_ID, id))
    }
}