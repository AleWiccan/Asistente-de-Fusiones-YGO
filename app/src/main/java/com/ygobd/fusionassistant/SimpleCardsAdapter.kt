package com.ygobd.fusionassistant

import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ygobd.fusionassistant.databinding.ItemCardSimpleBinding

class SimpleCardsAdapter(
    private val onClick: (CardLite, Int) -> Unit,
    private val onDoubleClick: ((CardLite, Int) -> Unit)? = null
) : RecyclerView.Adapter<SimpleCardsAdapter.VH>() {

    private val items = ArrayList<CardLite>()

    fun submit(list: List<CardLite>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemCardSimpleBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val card = items[position]
        holder.b.imgArt.loadArt(card.img, 120, 160)
        
        val detector = GestureDetector(holder.b.root.context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                val pos = holder.adapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    onClick(items[pos], pos)
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                val pos = holder.adapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    onDoubleClick?.invoke(items[pos], pos)
                }
                return true
            }
        })

        holder.b.root.setOnTouchListener { _, event ->
            detector.onTouchEvent(event)
            true
        }
    }

    class VH(val b: ItemCardSimpleBinding) : RecyclerView.ViewHolder(b.root)
}
