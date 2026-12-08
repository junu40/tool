package com.example.photokeyboard

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.widget.TextView

object Ui {
    const val BLUE = "#1A73E8"
    const val BG = "#F1F3F6"
    const val TEXT = "#111827"
    const val SUB = "#6B7280"

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun badge(ctx: Context, n: Int): TextView = TextView(ctx).apply {
        text = n.toString()
        setTextColor(Color.WHITE)
        textSize = 11f
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(BLUE))
        }
    }

    fun rounded(ctx: Context, color: Int, radiusDp: Int, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(ctx, radiusDp).toFloat()
            if (strokeColor != null) setStroke(dp(ctx, 1), strokeColor)
        }

    /** চাপলে ঢেউ (ripple) দেখায় এমন গোলকোণা ব্যাকগ্রাউন্ড */
    fun ripple(ctx: Context, fill: Int, radiusDp: Int): RippleDrawable {
        val mask = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = dp(ctx, radiusDp).toFloat()
        }
        return RippleDrawable(
            ColorStateList.valueOf(Color.parseColor("#22000000")),
            rounded(ctx, fill, radiusDp), mask
        )
    }
}
