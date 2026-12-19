package com.ygobd.fusionassistant

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.ygobd.fusionassistant.databinding.ItemCardBinding

/**
 * Lista de cartas (resultados de busqueda, favoritos, etc.).
 *
 * [actionIcon] y [onAction] permiten mostrar un icono de accion a la derecha
 * (por ejemplo la estrella de favoritos).
 */
class CardsAdapter(
    private val onClick: (CardLite, Int) -> Unit,
    private var actionIcon: Int? = null,
    private var actionTint: Int? = null,
    private val onAction: ((CardLite, Int) -> Unit)? = null,
    private val onLongClick: ((CardLite, Int) -> Unit)? = null,
    private val isSelected: ((CardLite, Int) -> Boolean)? = null,
    /** Si se indica, decide el icono de la acción para cada carta (p. ej. estrella llena o vacía). */
    private val dynamicIcon: ((CardLite) -> Int)? = null
) : RecyclerView.Adapter<CardsAdapter.VH>() {

    private val items = ArrayList<CardLite>()

    fun submit(list: List<CardLite>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun itemAt(position: Int): CardLite = items[position]

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val card = items[position]
        val b = holder.b
        val ctx = b.root.context
        
        b.name.text = card.name
        b.meta.text = card.metaText()
        b.imgArt.loadArt(card.img, 92, 132)
        b.typeIcon.loadTypeIcon(card.type)
        b.attrIcon.loadAttrIcon(card.attribute)
        addGameBadges(b.badges, card.games)

        // Resaltado (para la mano en el creador de mazo)
        val selected = isSelected?.invoke(card, position) ?: false
        b.root.setBackgroundColor(
            if (selected) ContextCompat.getColor(ctx, R.color.selected_bg)
            else ContextCompat.getColor(ctx, android.R.color.transparent)
        )

        val icon = dynamicIcon?.invoke(card) ?: actionIcon
        if (icon != null && onAction != null) {
            b.action.visibility = View.VISIBLE
            b.action.setImageResource(icon)
            val tint = actionTint?.let { ContextCompat.getColor(b.root.context, it) }
            b.action.setColorFilter(tint ?: ContextCompat.getColor(b.root.context, R.color.icon_tint))
            b.action.setOnClickListener { onAction.invoke(card, position) }
        } else {
            b.action.visibility = View.GONE
            b.action.setOnClickListener(null)
            b.action.colorFilter = null
        }
        b.root.setOnClickListener { onClick(card, position) }
        b.root.setOnLongClickListener { 
            onLongClick?.invoke(card, position)
            onLongClick != null
        }
    }

    class VH(val b: ItemCardBinding) : RecyclerView.ViewHolder(b.root)
}
