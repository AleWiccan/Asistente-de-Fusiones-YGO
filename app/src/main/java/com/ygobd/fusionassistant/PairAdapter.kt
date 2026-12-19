package com.ygobd.fusionassistant

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ygobd.fusionassistant.databinding.ItemPairBinding

/** "material A + material B" (para conseguir la carta abierta) */
class PairAdapter(
    private val onClick: (CardLite) -> Unit
) : RecyclerView.Adapter<PairAdapter.VH>() {

    private val items = ArrayList<WayToMake>()

    fun submit(list: List<WayToMake>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun add(list: List<WayToMake>) {
        val from = items.size
        items.addAll(list)
        notifyItemRangeInserted(from, list.size)
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemPairBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val w = items[position]
        val b = holder.b
        b.nameA.text = w.a.name
        b.imgA.loadArt(w.a.img, 72, 104)
        b.nameB.text = w.b.name
        b.imgB.loadArt(w.b.img, 72, 104)
        addGameBadges(b.badges, w.games)

        b.root.setOnClickListener { onClick(w.a) }
        b.imgA.setOnClickListener { onClick(w.a) }
        b.imgB.setOnClickListener { onClick(w.b) }
        b.nameB.setOnClickListener { onClick(w.b) }
    }

    class VH(val b: ItemPairBinding) : RecyclerView.ViewHolder(b.root)
}
