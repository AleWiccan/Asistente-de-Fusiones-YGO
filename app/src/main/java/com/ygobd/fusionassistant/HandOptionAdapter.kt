package com.ygobd.fusionassistant

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.ygobd.fusionassistant.databinding.ItemCardBinding

/** Fila de [HandOption] con su descripción ("En el mazo" o "Fusión: A + B"). */
class HandOptionAdapter(
    private val onClick: (HandOption) -> Unit
) : RecyclerView.Adapter<HandOptionAdapter.VH>() {

    private val items = ArrayList<Pair<HandOption, String>>()

    fun submit(list: List<Pair<HandOption, String>>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val (option, note) = items[position]
        val card = option.card
        val b = holder.b
        b.name.text = card.name
        b.meta.text = note
        b.imgArt.loadArt(card.img, 92, 132)
        b.typeIcon.loadTypeIcon(card.type)
        b.attrIcon.loadAttrIcon(card.attribute)
        addGameBadges(b.badges, card.games)
        b.root.setBackgroundColor(
            ContextCompat.getColor(b.root.context, android.R.color.transparent)
        )
        b.action.visibility = View.GONE
        b.root.setOnClickListener { onClick(option) }
    }

    class VH(val b: ItemCardBinding) : RecyclerView.ViewHolder(b.root)
}
