package com.patriziopezzilli.mypantry.core

fun interface AppClock {
    fun now(): Long

    companion object {
        val system: AppClock = AppClock { System.currentTimeMillis() }
    }
}
