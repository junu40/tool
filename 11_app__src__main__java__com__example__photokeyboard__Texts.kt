package com.example.photokeyboard

import android.content.Context

object Texts {
    private const val PREF = "texts"
    private const val KEY = "list"
    private const val SEP = "\u0001"

    fun list(ctx: Context): List<String> {
        val s = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        return if (s.isEmpty()) emptyList() else s.split(SEP).filter { it.isNotEmpty() }
    }

    fun save(ctx: Context, items: List<String>) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY, items.joinToString(SEP)).apply()
    }
}
