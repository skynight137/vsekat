package com.vsekat.space.util

import androidx.annotation.StringRes
import com.vsekat.space.app.App


fun getString(@StringRes id:Int,vararg arg:String):String{
    if(arg.isEmpty()){
        return App.getContext().getString(id)
    }
    return App.getContext().getString(id,*arg)
}

