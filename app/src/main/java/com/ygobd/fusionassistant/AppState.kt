package com.ygobd.fusionassistant

import android.content.Context
import android.content.SharedPreferences

/**
 * Estado compartido por las pantallas: filtro de juego, mazo (hasta 40 cartas),
 * selección de la mano (hasta 10 cartas) y selección del combinador.
 */
object AppState {

    const val MAX_DECK = 40
    const val MAX_HAND = 10

    private const val PREFS = "fusiones_prefs"
    private const val KEY_GAME = "game_filter"
    private const val KEY_COMBO = "combo_ids"
    private const val KEY_DECK = "deck_ids"   // clave antigua (un solo mazo): se migra a "Ambos"
    private const val KEY_HAND = "hand_ids"

    private fun deckKey(game: String) = "deck_ids_$game"
    private fun handKey(game: String) = "hand_ids_$game"

    /** Resultado de intentar añadir una carta a la mano. */
    enum class AddResult { ADDED, FULL, DUPLICATE }

    private var prefs: SharedPreferences? = null

    /** "ALL" | "YFM" | "FL" */
    var gameFilter: String = Db.GAME_ALL
        private set

    /** Ids canónicos seleccionados en el combinador, en orden. */
    val comboIds = ArrayList<Int>()

    // Un mazo y una mano independientes por cada opción del selector de juego (YFM, FL y Ambos).
    private val games = listOf(Db.GAME_ALL, Db.GAME_YFM, Db.GAME_FL)
    private val decks = games.associateWith { ArrayList<Int>() }
    private val hands = games.associateWith { ArrayList<Int>() }

    /** Ids canónicos del mazo del juego seleccionado (máximo [MAX_DECK]). Puede haber copias repetidas. */
    val deckIds: ArrayList<Int> get() = decks.getValue(gameFilter)

    /** Selección de la mano del juego seleccionado (máximo [MAX_HAND]): cartas del mazo o fusiones de ellas. */
    val handIds: ArrayList<Int> get() = hands.getValue(gameFilter)

    /** Puesto a true por la ficha de carta para pedir ver el combinador. */
    var wantComboTab = false

    private val listeners = ArrayList<() -> Unit>()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        gameFilter = p.getString(KEY_GAME, Db.GAME_ALL) ?: Db.GAME_ALL

        parseIds(p.getString(KEY_COMBO, "")).forEach { if (!comboIds.contains(it)) comboIds.add(it) }

        for (g in games) {
            // Los datos de la versión anterior (un solo mazo) pasan al espacio "Ambos".
            val legacyDeck = if (g == Db.GAME_ALL) p.getString(KEY_DECK, "") else ""
            val legacyHand = if (g == Db.GAME_ALL) p.getString(KEY_HAND, "") else ""
            parseIds(p.getString(deckKey(g), legacyDeck)).take(MAX_DECK).forEach { decks.getValue(g).add(it) }
            parseIds(p.getString(handKey(g), legacyHand)).take(MAX_HAND).forEach { hands.getValue(g).add(it) }
        }
    }

    private fun parseIds(raw: String?): List<Int> =
        (raw ?: "").split(",").mapNotNull { it.trim().toIntOrNull() }

    fun gameLabel(): String = when (gameFilter) {
        Db.GAME_YFM -> "YFM"
        Db.GAME_FL -> "FL"
        else -> "YFM + FL"
    }

    fun setGameFilter(value: String) {
        if (value == gameFilter) return
        gameFilter = value
        prefs?.edit()?.putString(KEY_GAME, value)?.apply()
        notifyListeners()
    }

    fun addListener(l: () -> Unit) {
        listeners.add(l)
    }

    fun removeListener(l: () -> Unit) {
        listeners.remove(l)
    }

    private fun notifyListeners() {
        listeners.toList().forEach { it() }
    }

    // --- combinador ---

    fun comboContains(id: Int) = comboIds.contains(id)

    fun addToCombo(id: Int): Boolean {
        if (comboIds.contains(id)) return false
        comboIds.add(id)
        persistCombo()
        notifyListeners()
        return true
    }

    fun removeFromCombo(id: Int) {
        if (comboIds.remove(id)) {
            persistCombo()
            notifyListeners()
        }
    }

    fun setCombo(ids: List<Int>) {
        if (comboIds.toList() == ids) return
        comboIds.clear()
        ids.forEach { if (!comboIds.contains(it)) comboIds.add(it) }
        persistCombo()
        notifyListeners()
    }

    fun clearCombo() = setCombo(emptyList())

    private fun persistCombo() {
        prefs?.edit()?.putString(KEY_COMBO, comboIds.joinToString(","))?.apply()
    }

    // --- mazo ---

    fun deckContains(id: Int) = deckIds.contains(id)

    fun deckCount(id: Int) = deckIds.count { it == id }

    fun deckIsFull() = deckIds.size >= MAX_DECK

    /** Devuelve false si el mazo ya tiene [MAX_DECK] cartas. */
    fun addToDeck(id: Int): Boolean {
        if (deckIsFull()) return false
        deckIds.add(id)
        persistDeck()
        notifyListeners()
        return true
    }

    fun removeFromDeck(pos: Int) {
        if (pos in 0 until deckIds.size) {
            deckIds.removeAt(pos)
            persistDeck()
            notifyListeners()
        }
    }

    fun clearDeck() {
        deckIds.clear()
        handIds.clear()
        persistDeck()
        persistHand()
        notifyListeners()
    }

    private fun persistDeck() {
        prefs?.edit()?.putString(deckKey(gameFilter), deckIds.joinToString(","))?.apply()
    }

    // --- mano ---

    fun addToHand(id: Int): AddResult {
        if (handIds.size >= MAX_HAND) return AddResult.FULL
        // Sólo se pueden tener tantas copias como haya en el mazo (mínimo una: las fusiones).
        val allowed = maxOf(1, deckCount(id))
        if (handIds.count { it == id } >= allowed) return AddResult.DUPLICATE
        handIds.add(id)
        persistHand()
        notifyListeners()
        return AddResult.ADDED
    }

    /** Quita una copia de la carta [id] de la selección. */
    fun removeFromHand(id: Int) {
        val idx = handIds.lastIndexOf(id)
        if (idx >= 0) {
            handIds.removeAt(idx)
            persistHand()
            notifyListeners()
        }
    }

    fun clearHand() {
        if (handIds.isEmpty()) return
        handIds.clear()
        persistHand()
        notifyListeners()
    }

    /** Descarta de la mano las cartas que ya no se pueden obtener con el mazo actual. */
    fun retainHand(valid: Set<Int>) {
        if (handIds.removeAll { it !in valid }) {
            persistHand()
            notifyListeners()
        }
    }

    private fun persistHand() {
        prefs?.edit()?.putString(handKey(gameFilter), handIds.joinToString(","))?.apply()
    }
}
