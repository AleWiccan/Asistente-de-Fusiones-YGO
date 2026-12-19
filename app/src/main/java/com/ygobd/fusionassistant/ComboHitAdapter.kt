package com.ygobd.fusionassistant

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ygobd.fusionassistant.databinding.ItemComboHitBinding

/** Resultado del combinador: "A + B → resultado" */
class ComboHitAdapter(
    private val onClick: (ComboHit) -> Unit
) : RecyclerView.Adapter<ComboHitAdapter.VH>() {

    private val items = ArrayList<ComboHit>()

    fun submit(list: List<ComboHit>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemComboHitBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val h = items[position]
        val b = holder.b
        b.nameA.text = h.a.name
        b.imgA.loadArt(h.a.img, 64, 92)
        b.nameB.text = h.b.name
        b.imgB.loadArt(h.b.img, 64, 92)
        b.nameResult.text = h.result.name
        b.metaResult.text = h.result.metaText()
        b.imgResult.loadArt(h.result.img, 80, 116)
        addGameBadges(b.badges, h.games)

        b.root.setOnClickListener { onClick(h) }
        b.imgA.setOnClickListener { onClick(h) }
        b.nameA.setOnClickListener { onClick(h) }
        b.imgB.setOnClickListener { onClick(h) }
        b.nameB.setOnClickListener { onClick(h) }
    }

    class VH(val b: ItemComboHitBinding) : RecyclerView.ViewHolder(b.root)
}
