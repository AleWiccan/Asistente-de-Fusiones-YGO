package com.ygobd.fusionassistant

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Selector del filtro global de juego (Ambos / YFM / FL).
 * Se sincroniza con [AppState] en todas las pantallas donde aparece.
 */
class GameFilterView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val chips = ArrayList<Pair<String, TextView>>()

    private val syncListener: () -> Unit = { sync() }

    init {
        orientation = HORIZONTAL
        val options = listOf(
            Db.GAME_ALL to context.getString(R.string.game_filter_all),
            Db.GAME_YFM to context.getString(R.string.game_filter_yfm),
            Db.GAME_FL to context.getString(R.string.game_filter_fl)
        )
        for ((key, label) in options) {
            val tv = makeChip(context, label, key == AppState.gameFilter) {
                AppState.setGameFilter(key)
            }
            addView(
                tv,
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = context.dp(8f)
                }
            )
            chips.add(key to tv)
        }
        sync()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        AppState.addListener(syncListener)
        sync()
    }

    override fun onDetachedFromWindow() {
        AppState.removeListener(syncListener)
        super.onDetachedFromWindow()
    }

    private fun sync() {
        for ((key, tv) in chips) tv.isSelected = key == AppState.gameFilter
    }
}
