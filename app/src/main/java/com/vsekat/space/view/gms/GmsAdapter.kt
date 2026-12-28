package com.vsekat.space.view.gms

import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import com.vsekat.space.widget.rv.RVHolder
import com.vsekat.space.widget.rv.RVHolderFactory
import com.vsekat.space.R
import com.vsekat.space.bean.GmsBean
import com.vsekat.space.databinding.ItemGmsBinding


class GmsAdapter(
    private val onWipeClicked: (GmsBean) -> Unit,
) : RVHolderFactory() {

    override fun createViewHolder(parent: ViewGroup?, viewType: Int, item: Any): RVHolder<out Any> {
        return GmsVH(inflate(R.layout.item_gms, parent), onWipeClicked)
    }


    class GmsVH(
        itemView: View,
        private val onWipeClicked: (GmsBean) -> Unit,
    ) : RVHolder<GmsBean>(itemView) {

        private val binding = ItemGmsBinding.bind(itemView)
        override fun setContent(item: GmsBean, isSelected: Boolean, payload: Any?) {
            binding.tvTitle.text = item.userName
            binding.checkbox.isChecked = item.isInstalledGms
            binding.btnWipe.isVisible = item.hasGmsTraces
            binding.btnWipe.setOnClickListener {
                onWipeClicked(item)
            }
            binding.checkbox.setOnCheckedChangeListener  { buttonView, _ ->
                if(buttonView.isPressed){
                    binding.root.performClick()
                }
            }
        }
    }
}