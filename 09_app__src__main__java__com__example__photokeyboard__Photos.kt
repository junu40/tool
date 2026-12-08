package com.example.photokeyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import java.io.File

object Photos {
    private const val PREF = "photos"
    private const val KEY = "order"

    fun dir(ctx: Context): File = File(ctx.filesDir, "photos").also { it.mkdirs() }

    private fun save(ctx: Context, names: List<String>) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY, names.joinToString("\n")).apply()
    }

    fun list(ctx: Context): List<File> {
        val all = (dir(ctx).listFiles() ?: emptyArray()).associateBy { it.name }
        val saved = (ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY, "") ?: "").split("\n").filter { it.isNotEmpty() && all.containsKey(it) }
        val rest = all.values.filter { it.name !in saved }.sortedBy { it.lastModified() }
        val result = saved.map { all.getValue(it) } + rest
        if (rest.isNotEmpty()) save(ctx, result.map { it.name })
        return result
    }

    fun reorder(ctx: Context, names: List<String>) = save(ctx, names)

    fun move(ctx: Context, name: String, delta: Int): Boolean {
        val names = list(ctx).map { it.name }.toMutableList()
        val i = names.indexOf(name)
        val j = i + delta
        if (i < 0 || j < 0 || j >= names.size) return false
        names.removeAt(i)
        names.add(j, name)
        save(ctx, names)
        return true
    }

    fun delete(ctx: Context, name: String) {
        File(dir(ctx), name).delete()
        save(ctx, list(ctx).map { it.name })
    }

    fun clear(ctx: Context) {
        dir(ctx).listFiles()?.forEach { it.delete() }
        save(ctx, emptyList())
    }

    @Suppress("DEPRECATION")
    fun rotate(f: File, deg: Int): Boolean {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var s = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / s > 3000) s *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = s }
            val src = BitmapFactory.decodeFile(f.absolutePath, opts) ?: return false
            val m = Matrix().apply { postRotate(deg.toFloat()) }
            val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
            val fmt = when {
                f.name.endsWith(".png") -> Bitmap.CompressFormat.PNG
                f.name.endsWith(".webp") -> Bitmap.CompressFormat.WEBP
                else -> Bitmap.CompressFormat.JPEG
            }
            f.outputStream().use { out.compress(fmt, 92, it) }
            true
        } catch (e: Exception) {
            false
        }
    }
}
