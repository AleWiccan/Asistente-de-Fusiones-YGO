package com.ygobd.fusionassistant

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

/** Ejecuta [block] fuera del hilo principal. */
fun bg(block: () -> Unit) {
    Thread(block).start()
}

/** Ejecuta [block] en el hilo principal. */
fun ui(block: () -> Unit) {
    Handler(Looper.getMainLooper()).post(block)
}

fun Context.dp(v: Float): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

/** Iconos de tipo y atributo incluidos en los assets. */
object Icons {
    private val typeAlias = mapOf(
        "field" to "Magic",
        "spell continuous" to "Magic",
        "trap continuous" to "Trap"
    )

    fun typePath(type: String?): String? {
        if (type.isNullOrBlank()) return null
        val name = typeAlias[type.lowercase()] ?: type
        return "types/$name.webp"
    }

    fun attrPath(attr: String?): String? {
        if (attr.isNullOrBlank()) return null
        return "attribute/${attr.uppercase()}.webp"
    }
}

// ----------------------------------------------------------------------
//  Imagenes
// ----------------------------------------------------------------------

fun ImageView.loadArt(imgKey: String?, w: Int = 120, h: Int = 170) {
    CardImages.load(CardImages.path(imgKey), this, w, h)
}

fun ImageView.loadTypeIcon(type: String?) {
    CardImages.load(CardImages.asset(Icons.typePath(type)), this, 40, 40)
}

fun ImageView.loadAttrIcon(attr: String?) {
    CardImages.load(CardImages.asset(Icons.attrPath(attr)), this, 40, 40)
}

// ----------------------------------------------------------------------
//  Textos y etiquetas
// ----------------------------------------------------------------------

fun CardLite.gameLabels(): List<String> = when (games) {
    "YFM,FL" -> listOf("YFM", "FL")
    "YFM" -> listOf("YFM")
    "FL" -> listOf("FL")
    else -> emptyList()
}

/** "Dragon · Light · Nv 8 · 3000/2500" */
fun CardLite.metaText(): String {
    val parts = ArrayList<String>(4)
    if (!type.isNullOrBlank()) parts.add(type)
    if (!attribute.isNullOrBlank()) parts.add(attribute)
    if (level != null && level > 0) parts.add("Nv $level")
    if (attack != null || defense != null) parts.add("${attack ?: 0}/${defense ?: 0}")
    return parts.joinToString(" · ")
}

fun CardLite.subtitleText(): String {
    val parts = ArrayList<String>(2)
    if (!type.isNullOrBlank()) parts.add(type)
    if (attack != null || defense != null) parts.add("ATK ${attack ?: 0} / DEF ${defense ?: 0}")
    return parts.joinToString(" · ")
}

/** Anade las etiquetas de juego (YFM / FL) a un contenedor. */
fun addGameBadges(box: LinearLayout, games: String) {
    box.removeAllViews()
    val labels = when (games) {
        "YFM,FL" -> listOf("YFM", "FL")
        "YFM" -> listOf("YFM")
        "FL" -> listOf("FL")
        else -> emptyList()
    }
    val ctx = box.context
    for ((i, g) in labels.withIndex()) {
        val tv = TextView(ctx).apply {
            text = g
            textSize = 10f
            setTextColor(ContextCompat.getColor(ctx, R.color.badge_text))
            background = ContextCompat.getDrawable(
                ctx,
                if (g == "YFM") R.drawable.bg_badge_yfm else R.drawable.bg_badge_fl
            )
            setPadding(ctx.dp(6f), ctx.dp(1f), ctx.dp(6f), ctx.dp(2f))
        }
        box.addView(tv, LinearLayout.LayoutParams(-2, -2).apply {
            if (i > 0) marginStart = ctx.dp(4f)
        })
    }
}

/** Crea una "chip" seleccionable (reemplazo de las Chip de Material). */
fun makeChip(ctx: Context, text: String, selected: Boolean, onClick: (() -> Unit)?): TextView {
    return TextView(ctx).apply {
        this.text = text
        textSize = 13f
        gravity = Gravity.CENTER
        setPadding(ctx.dp(12f), ctx.dp(6f), ctx.dp(12f), ctx.dp(6f))
        background = ContextCompat.getDrawable(ctx, R.drawable.bg_segmented_item)
        setTextColor(ContextCompat.getColorStateList(ctx, R.color.segmented_text))
        isSelected = selected
        if (onClick != null) setOnClickListener { onClick() }
    }
}
