package com.pl.myworkoutapp.domain.execution

interface PlatformEffects {
    fun keepScreenOn(enabled: Boolean)
    fun vibrate(durationMs: Long)
    fun playSound(type: SoundType)
    fun speak(text: String)
}
