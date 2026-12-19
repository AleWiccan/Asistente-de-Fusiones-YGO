package com.ygobd.fusionassistant

import android.content.Context
import android.content.SharedPreferences

/**
 * Estado compartido por las pantallas: filtro de juego, mazo, mano y campo.
 */
object AppState {

    private const val PREFS = "fusiones_prefs"
    private const val KEY_GAME = "game_filter"
    private const val KEY_COMBO = "combo_ids"
    private const val KEY_DECK = "deck_ids"

    private var prefs: SharedPreferences? = null

    /** "ALL" | "YFM" | "FL" */
    var gameFilter: String = Db.GAME_ALL
        private set

    /** Ids canonicos seleccionados en el combinador, en orden. */
    val comboIds = ArrayList<Int>()

    /** Ids canonicos en el mazo. Sin limite. */
    val deckIds = ArrayList<Int>()

    /** Indices del mazo que están actualmente "en mano". Máximo 5. */
    val handIndices = LinkedHashSet<Int>()

    /** Ids de cartas actualmente en el "campo". Máximo 5. */
    val fieldIds = ArrayList<Int>()

    /** Puesto a true por la ficha de carta para pedir ver el combinador. */
    var wantComboTab = false

    private val listeners = ArrayList<() -> Unit>()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        gameFilter = p.getString(KEY_GAME, Db.GAME_ALL) ?: Db.GAME_ALL
        
        p.getString(KEY_COMBO, "")!!.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .forEach { if (!comboIds.contains(it)) comboIds.add(it) }

        p.getString(KEY_DECK, "")!!.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .forEach { deckIds.add(it) }
    }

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

    // --- deck ---

    fun deckContains(id: Int) = deckIds.contains(id)

    fun addToDeck(id: Int) {
        deckIds.add(id)
        persistDeck()
        notifyListeners()
    }

    fun removeFromDeck(pos: Int) {
        if (pos in 0 until deckIds.size) {
            deckIds.removeAt(pos)
            val newHand = LinkedHashSet<Int>()
            for (h in handIndices) {
                if (h < pos) newHand.add(h)
                else if (h > pos) newHand.add(h - 1)
            }
            handIndices.clear()
            handIndices.addAll(newHand)
            persistDeck()
            notifyListeners()
        }
    }

    fun toggleHand(pos: Int) {
        if (handIndices.contains(pos)) {
            handIndices.remove(pos)
        } else {
            if (handIndices.size < 5) {
                handIndices.add(pos)
            }
        }
        notifyListeners()
    }

    fun clearHand() {
        handIndices.clear()
        notifyListeners()
    }

    fun clearDeck() {
        deckIds.clear()
        handIndices.clear()
        fieldIds.clear()
        persistDeck()
        notifyListeners()
    }

    // --- campo ---

    fun addToFieldFromHand(pos: Int) {
        if (fieldIds.size < 5 && handIndices.contains(pos)) {
            val id = deckIds[pos]
            fieldIds.add(id)
            handIndices.remove(pos)
            notifyListeners()
        }
    }

    fun addFusionToField(resultId: Int, componentIndices: List<Int>) {
        if (fieldIds.size < 5) {
            fieldIds.add(resultId)
            // Eliminar componentes de la mano
            componentIndices.forEach { handIndices.remove(it) }
            notifyListeners()
        }
    }

    fun removeFromField(index: Int) {
        if (index in 0 until fieldIds.size) {
            fieldIds.removeAt(index)
            notifyListeners()
        }
    }

    fun clearField() {
        fieldIds.clear()
        notifyListeners()
    }

    private fun persistDeck() {
        prefs?.edit()?.putString(KEY_DECK, deckIds.joinToString(","))?.apply()
    }
}
