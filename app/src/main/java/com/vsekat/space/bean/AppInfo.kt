package com.vsekat.space.bean

import android.graphics.drawable.Drawable


data class AppInfo(
    val name: String,
    val icon: Drawable?,
    val packageName: String,
    val sourceDir: String,
    val isXpModule: Boolean,
    val isAddAction: Boolean = false,
    val isSystemApp: Boolean = false
)
