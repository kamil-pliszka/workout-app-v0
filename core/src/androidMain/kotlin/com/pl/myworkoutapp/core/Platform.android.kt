package com.pl.myworkoutapp.core

import android.os.Build

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
    override fun isMobile(): Boolean = true
}

actual fun getPlatform(): Platform = AndroidPlatform()