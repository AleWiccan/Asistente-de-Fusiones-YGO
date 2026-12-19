package com.ygobd.fusionassistant

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ygobd.fusionassistant.databinding.ItemFusionBinding

/** "carta seleccionada + otra carta → resultado" */
class FusionAdapter(
    private val onClick: (CardLite) -> Unit
) : RecyclerView.Adapter<FusionAdapter.VH>() {

    private val items = ArrayList<FusionOf>()

    fun submit(list: List<FusionOf>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun add(list: List<FusionOf>) {
        val from = items.size
        items.addAll(list)
        notifyItemRangeInserted(from, list.size)
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemFusionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val f = items[position]
        val b = holder.b
        b.nameOther.text = f.other.name
        b.metaOther.text = f.other.metaText()
        b.imgOther.loadArt(f.other.img, 80, 116)
        addGameBadges(b.badgesOther, f.other.games)

        b.nameResult.text = f.result.name
        b.metaResult.text = f.result.metaText()
        b.imgResult.loadArt(f.result.img, 80, 116)
        addGameBadges(b.badgesResult, f.games)

        b.root.setOnClickListener { onClick(f.result) }
    }

    class VH(val b: ItemFusionBinding) : RecyclerView.ViewHolder(b.root)
}
