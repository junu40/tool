package com.example.photokeyboard

import android.content.Context

object Mode {
    private const val PREF = "mode"
    private const val KEY = "batch"

    fun batch(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY, true)

    fun set(ctx: Context, v: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY, v).apply()
    }
}
