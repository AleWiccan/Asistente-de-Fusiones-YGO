package com.ygobd.fusionassistant

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.ygobd.fusionassistant.databinding.ItemSavedComboBinding

/** Combinaciones guardadas en favoritos. */
class SavedComboAdapter(
    private val onLoad: (SavedCombo) -> Unit,
    private val onDelete: (SavedCombo) -> Unit
) : RecyclerView.Adapter<SavedComboAdapter.VH>() {

    private val items = ArrayList<SavedCombo>()

    fun submit(list: List<SavedCombo>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemSavedComboBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val combo = items[position]
        val b = holder.b
        b.label.text = combo.label
        b.sub.text = "${combo.ids.size} cartas · toca para reabrir"
        b.icon.setColorFilter(ContextCompat.getColor(b.root.context, R.color.icon_tint))
        b.btnDelete.setColorFilter(ContextCompat.getColor(b.root.context, R.color.icon_tint))
        b.root.setOnClickListener { onLoad(combo) }
        b.btnDelete.setOnClickListener { onDelete(combo) }
    }

    class VH(val b: ItemSavedComboBinding) : RecyclerView.ViewHolder(b.root)
}
