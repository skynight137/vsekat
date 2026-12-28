package com.vsekat.space.view.list

import android.view.View
import android.view.ViewGroup
import com.vsekat.space.widget.rv.RVHolder
import com.vsekat.space.widget.rv.RVHolderFactory
import com.vsekat.space.R
import com.vsekat.space.bean.InstalledAppBean
import com.vsekat.space.databinding.ItemPackageBinding



class ListAdapter : RVHolderFactory() {

    override fun createViewHolder(parent: ViewGroup?, viewType: Int, item: Any): RVHolder<out Any> {
        return ListVH(inflate(R.layout.item_package,parent))
    }

    class ListVH(itemView:View) :RVHolder<InstalledAppBean>(itemView){

        val binding = ItemPackageBinding.bind(itemView)
        override fun setContent(item: InstalledAppBean, isSelected: Boolean, payload: Any?) {
            binding.icon.setImageDrawable(item.icon)
            binding.name.text = item.name
            binding.packageName.text = item.packageName
            binding.cornerLabel.visibility = if (item.isInstall) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
    }
}