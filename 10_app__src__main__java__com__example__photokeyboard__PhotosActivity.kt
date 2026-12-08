package com.example.photokeyboard

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.os.Bundle
import android.util.LruCache
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.util.concurrent.Executors

/**
 * ছবি সাজানোর পেজ।
 * - ছবি চেপে ধরে (long press) টেনে আনলে অ্যান্ড্রয়েড হোম স্ক্রিনের অ্যাপের মতো জায়গা বদলায়।
 * - একবার চাপলে ছবি বাছাই হয়; নিচের বারে ◀ ▶ ঘোরান মুছুন।
 */
class PhotosActivity : Activity() {
    private val items = ArrayList<File>()
    private var selName: String? = null
    private val cache = object : LruCache<String, Bitmap>(80) {}
    private val bg = Executors.newSingleThreadExecutor()
    private lateinit var rv: RecyclerView
    private lateinit var info: TextView
    private lateinit var empty: TextView
    private lateinit var bar: LinearLayout
    private lateinit var adapter: PhotoAdapter
    private var cell = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = Ui.dp(this, 12)
        val cols = 3
        val margin = Ui.dp(this, 4)
        cell = (resources.displayMetrics.widthPixels - pad * 2) / cols - margin * 2

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(Ui.BG))
            setPadding(pad, pad, pad, pad)
        }
        root.addView(TextView(this).apply {
            text = "ছবি সাজান"
            textSize = 22f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor(Ui.TEXT))
            setPadding(margin, 0, margin, 0)
        })
        info = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor(Ui.SUB))
            setPadding(margin, Ui.dp(this@PhotosActivity, 4), margin, Ui.dp(this@PhotosActivity, 8))
        }
        root.addView(info)

        val frame = FrameLayout(this)
        adapter = PhotoAdapter()
        rv = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@PhotosActivity, cols)
            adapter = this@PhotosActivity.adapter
            clipChildren = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        frame.addView(rv, FrameLayout.LayoutParams(-1, -1))
        empty = TextView(this).apply {
            text = "কোনো ছবি নেই।\nপ্রধান পেজ থেকে \"ছবি যোগ করুন\" চাপুন।"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(Ui.SUB))
        }
        frame.addView(empty, FrameLayout.LayoutParams(-1, -1))
        root.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))

        bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.rounded(this@PhotosActivity, Color.WHITE, 16)
            setPadding(Ui.dp(this@PhotosActivity, 6), Ui.dp(this@PhotosActivity, 6),
                Ui.dp(this@PhotosActivity, 6), Ui.dp(this@PhotosActivity, 6))
            visibility = View.GONE
        }
        fun act(label: String, color: String = Ui.TEXT, run: () -> Unit) {
            bar.addView(Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 14f
                minWidth = 0
                minimumWidth = 0
                setTextColor(Color.parseColor(color))
                background = Ui.ripple(this@PhotosActivity, Color.TRANSPARENT, 12)
                setOnClickListener { run() }
            }, LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f))
        }
        act("◀ আগে") { moveSel(-1) }
        act("পরে ▶") { moveSel(1) }
        act("⟳ ঘোরান") { rotateSel() }
        act("মুছুন", "#DC2626") { deleteSel() }
        root.addView(bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@PhotosActivity, 8) })
        setContentView(root)

        // চেপে ধরে টানলে ছবির জায়গা বদলাবে (ফোনের হোম স্ক্রিনের মতো)
        val touch = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT, 0
        ) {
            override fun onMove(r: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
                val from = vh.bindingAdapterPosition
                val to = target.bindingAdapterPosition
                if (from < 0 || to < 0) return false
                items.add(to, items.removeAt(from))
                adapter.notifyItemMoved(from, to)
                return true
            }

            override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {}

            override fun onSelectedChanged(vh: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(vh, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && vh != null) {
                    vh.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    vh.itemView.animate().scaleX(1.12f).scaleY(1.12f).alpha(0.9f).setDuration(120).start()
                    info.text = "ছেড়ে দিলে এই জায়গায় বসবে"
                }
            }

            override fun clearView(r: RecyclerView, vh: RecyclerView.ViewHolder) {
                super.clearView(r, vh)
                vh.itemView.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120).start()
                Photos.reorder(this@PhotosActivity, items.map { it.name })
                adapter.notifyItemRangeChanged(0, items.size) // নম্বর ঠিক করা
                updateInfo()
            }
        })
        touch.attachToRecyclerView(rv)
        reload()
    }

    override fun onDestroy() {
        bg.shutdownNow()
        super.onDestroy()
    }

    private fun reload() {
        items.clear()
        items.addAll(Photos.list(this))
        if (selName != null && items.none { it.name == selName }) selName = null
        adapter.notifyDataSetChanged()
        updateInfo()
    }

    private fun updateInfo() {
        empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        bar.visibility = if (selName != null) View.VISIBLE else View.GONE
        val n = items.indexOfFirst { it.name == selName }
        info.text = when {
            items.isEmpty() -> ""
            n >= 0 -> "${n + 1} নম্বর ছবি বাছাই করা আছে। চেপে ধরে টেনেও সরাতে পারবেন"
            else -> "ছবি চেপে ধরে টানুন — জায়গা বদলাবে। একবার চাপলে বাছাই হবে (ঘোরান/মুছুন)"
        }
    }

    private fun selectedIndex(): Int {
        val i = items.indexOfFirst { it.name == selName }
        if (i < 0) Toast.makeText(this, "আগে একটি ছবি বাছাই করুন", Toast.LENGTH_SHORT).show()
        return i
    }

    private fun moveSel(delta: Int) {
        val i = selectedIndex()
        if (i < 0) return
        val j = i + delta
        if (j < 0 || j >= items.size) return
        items.add(j, items.removeAt(i))
        Photos.reorder(this, items.map { it.name })
        adapter.notifyItemMoved(i, j)
        adapter.notifyItemRangeChanged(minOf(i, j), 2)
        rv.smoothScrollToPosition(j)
        updateInfo()
    }

    private fun rotateSel() {
        val i = selectedIndex()
        if (i < 0) return
        val f = items[i]
        bg.execute {
            val ok = Photos.rotate(f, 90)
            runOnUiThread {
                if (!ok) Toast.makeText(this, "ঘোরানো যায়নি", Toast.LENGTH_SHORT).show()
                else {
                    f.setLastModified(System.currentTimeMillis())
                    cache.evictAll()
                    adapter.notifyItemChanged(items.indexOfFirst { it.name == f.name })
                }
            }
        }
    }

    private fun deleteSel() {
        val i = selectedIndex()
        if (i < 0) return
        AlertDialog.Builder(this)
            .setMessage("${i + 1} নম্বর ছবিটি মুছে ফেলবেন?")
            .setPositiveButton("মুছুন") { _, _ ->
                Photos.delete(this, items[i].name)
                selName = null
                reload()
            }
            .setNegativeButton("বাতিল", null)
            .show()
    }

    private inner class PhotoHolder(val frame: FrameLayout, val img: ImageView, val num: TextView) :
        RecyclerView.ViewHolder(frame) {
        var key = ""
    }

    private inner class PhotoAdapter : RecyclerView.Adapter<PhotoHolder>() {
        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PhotoHolder {
            val ctx = this@PhotosActivity
            val frame = FrameLayout(ctx).apply {
                layoutParams = RecyclerView.LayoutParams(cell, cell).apply {
                    val m = Ui.dp(ctx, 4)
                    setMargins(m, m, m, m)
                }
            }
            val r = Ui.dp(ctx, 12).toFloat()
            val img = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) {
                        o.setRoundRect(0, 0, v.width, v.height, r)
                    }
                }
            }
            frame.addView(img, FrameLayout.LayoutParams(-1, -1))
            val num = Ui.badge(ctx, 0)
            frame.addView(num, FrameLayout.LayoutParams(Ui.dp(ctx, 24), Ui.dp(ctx, 24),
                Gravity.TOP or Gravity.START).apply { setMargins(Ui.dp(ctx, 6), Ui.dp(ctx, 6), 0, 0) })
            return PhotoHolder(frame, img, num)
        }

        override fun onBindViewHolder(h: PhotoHolder, position: Int) {
            val ctx = this@PhotosActivity
            val f = items[position]
            val key = f.name + f.lastModified()
            h.key = key
            h.num.text = (position + 1).toString()
            val sel = f.name == selName
            val m = if (sel) Ui.dp(ctx, 3) else 0
            h.frame.background = if (sel) Ui.rounded(ctx, Color.parseColor(Ui.BLUE), 14) else null
            (h.img.layoutParams as FrameLayout.LayoutParams).setMargins(m, m, m, m)
            h.img.requestLayout()
            h.itemView.setOnClickListener {
                val p = h.bindingAdapterPosition
                if (p < 0) return@setOnClickListener
                val old = items.indexOfFirst { it.name == selName }
                selName = if (items[p].name == selName) null else items[p].name
                if (old >= 0) adapter.notifyItemChanged(old)
                adapter.notifyItemChanged(p)
                updateInfo()
            }
            val cached = cache.get(key)
            if (cached != null) {
                h.img.setImageBitmap(cached)
            } else {
                h.img.setImageDrawable(null)
                val path = f.absolutePath
                bg.execute {
                    val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })
                        ?: return@execute
                    cache.put(key, bmp)
                    runOnUiThread { if (h.key == key) h.img.setImageBitmap(bmp) }
                }
            }
        }
    }
}
