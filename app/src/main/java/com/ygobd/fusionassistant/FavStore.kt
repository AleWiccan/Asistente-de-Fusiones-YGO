package com.ygobd.fusionassistant

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Cartas favoritas y combinaciones guardadas (persistidas en SharedPreferences). */
object FavStore {

    private const val PREFS = "fusiones_favs"
    private const val KEY = "data"

    private var prefs: SharedPreferences? = null

    private val cardIds = ArrayList<Int>()
    private val combos = ArrayList<SavedCombo>()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        cardIds.clear()
        combos.clear()
        val raw = p.getString(KEY, null) ?: return
        try {
            val root = JSONObject(raw)
            val cards = root.optJSONArray("cards")
            if (cards != null) {
                for (i in 0 until cards.length()) {
                    val id = cards.optInt(i, -1)
                    if (id > 0) cardIds.add(id)
                }
            }
            val cs = root.optJSONArray("combos")
            if (cs != null) {
                for (i in 0 until cs.length()) {
                    val o = cs.optJSONObject(i) ?: continue
                    val idsArr = o.optJSONArray("ids") ?: continue
                    val ids = ArrayList<Int>()
                    for (j in 0 until idsArr.length()) {
                        val id = idsArr.optInt(j, -1)
                        if (id > 0) ids.add(id)
                    }
                    if (ids.isNotEmpty()) {
                        combos.add(SavedCombo(o.optString("label", "Combinación"), ids))
                    }
                }
            }
        } catch (_: Throwable) {
            // datos corruptos: se ignoran
        }
    }

    fun isFavCard(id: Int) = cardIds.contains(id)

    /** Devuelve true si quedo marcada como favorita. */
    fun toggleCard(id: Int): Boolean {
        val added = if (cardIds.contains(id)) {
            cardIds.remove(id)
            false
        } else {
            cardIds.add(0, id)
            true
        }
        persist()
        return added
    }

    fun favCardIds(): List<Int> = cardIds.toList()

    fun savedCombos(): List<SavedCombo> = combos.toList()

    fun saveCombo(label: String, ids: List<Int>) {
        combos.removeAll { it.ids == ids }   // evita duplicados: la nueva sustituye a la anterior
        combos.add(0, SavedCombo(label, ids.toList()))
        persist()
    }

    fun deleteCombo(label: String, ids: List<Int>) {
        combos.removeAll { it.label == label && it.ids == ids }
        persist()
    }

    private fun persist() {
        val root = JSONObject()
        root.put("cards", JSONArray(cardIds))
        val arr = JSONArray()
        for (c in combos) {
            val o = JSONObject()
            o.put("label", c.label)
            o.put("ids", JSONArray(c.ids))
            arr.put(o)
        }
        root.put("combos", arr)
        prefs?.edit()?.putString(KEY, root.toString())?.apply()
    }
}
