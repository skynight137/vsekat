package com.vsekat.space.widget.rv

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/**
 * Minimal in-house RecyclerView adapter (replaces the legacy
 * Gitee/JitPack RVAdapter). Same call shape the UI already uses:
 * factory creates holders, adapter owns the item list + click hooks.
 */
abstract class RVHolder<T>(itemView: View) : RecyclerView.ViewHolder(itemView) {
    abstract fun setContent(item: T, isSelected: Boolean, payload: Any?)
}

abstract class RVHolderFactory {
    abstract fun createViewHolder(parent: ViewGroup?, viewType: Int, item: Any): RVHolder<out Any>

    protected fun inflate(layoutId: Int, parent: ViewGroup?): View =
        LayoutInflater.from(parent?.context).inflate(layoutId, parent, false)
}

class RVAdapter<T>(
    @Suppress("unused") private val context: Context,
    private val factory: RVHolderFactory
) : RecyclerView.Adapter<RVHolder<out Any>>() {

    private val items = mutableListOf<T>()
    private var itemClick: ((View, T, Int) -> Unit)? = null
    private var itemLongClick: ((View, T, Int) -> Unit)? = null

    fun bind(recyclerView: RecyclerView): RVAdapter<T> {
        recyclerView.adapter = this
        return this
    }

    fun setItemClickListener(listener: (View, T, Int) -> Unit): RVAdapter<T> {
        itemClick = listener
        return this
    }

    fun setItemLongClickListener(listener: (View, T, Int) -> Unit): RVAdapter<T> {
        itemLongClick = listener
        return this
    }

    fun setItems(newItems: List<T>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun getItems(): List<T> = items

    fun replaceAt(position: Int, item: T) {
        if (position in items.indices) {
            items[position] = item
            notifyItemChanged(position)
        }
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RVHolder<out Any> =
        factory.createViewHolder(parent, viewType, items.firstOrNull() ?: Any())

    @Suppress("UNCHECKED_CAST")
    override fun onBindViewHolder(holder: RVHolder<out Any>, position: Int) {
        val item = items[position]
        (holder as RVHolder<T>).setContent(item, false, null)
        holder.itemView.setOnClickListener { view ->
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION && pos in items.indices) {
                itemClick?.invoke(view, items[pos], pos)
            }
        }
        holder.itemView.setOnLongClickListener { view ->
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION && pos in items.indices) {
                itemLongClick?.invoke(view, items[pos], pos)
                true
            } else {
                false
            }
        }
    }
}
