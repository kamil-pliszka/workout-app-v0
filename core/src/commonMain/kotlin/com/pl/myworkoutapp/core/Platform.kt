package com.pl.myworkoutapp.core

interface Platform {
    val name: String
    fun isMobile(): Boolean
}

expect fun getPlatform(): Platform