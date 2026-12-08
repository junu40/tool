package com.example.photokeyboard

import android.content.Context

object Allowed {
    private const val PREF = "allowed_apps"
    private const val KEY = "packages"

    fun get(ctx: Context): Set<String> =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet()) ?: emptySet()

    fun set(ctx: Context, pkgs: Set<String>) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY, HashSet(pkgs)).apply()
    }
}
