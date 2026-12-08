package com.example.photokeyboard

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** ছবির পরে যাওয়ার লেখা। চাপলে বদলানো/মোছা যায়, চেপে ধরে টেনে ক্রম ঠিক করা যায়। */
class TextsActivity : Activity() {
    private val items = ArrayList<String>()
    private lateinit var rv: RecyclerView
    private lateinit var empty: TextView
    private lateinit var adapter: TextAdapter

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(Ui.BG))
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        root.addView(TextView(this).apply {
            text = "ছবির পরে যাওয়ার লেখা"
            textSize = 22f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor(Ui.TEXT))
        })
        root.addView(TextView(this).apply {
            text = "ছবি যাওয়ার পর লেখাগুলো ওপর থেকে নিচে একটার পর একটা যাবে। চাপলে বদলাবে বা মুছবে, চেপে ধরে টেনে ক্রম বদলান।"
            textSize = 13f
            setTextColor(Color.parseColor(Ui.SUB))
            setPadding(0, dp(4), 0, dp(10))
        })
        root.addView(Button(this).apply {
            text = "＋ নতুন লেখা যোগ করুন"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = Ui.ripple(this@TextsActivity, Color.parseColor(Ui.BLUE), 14)
            setOnClickListener { edit(-1) }
        }, LinearLayout.LayoutParams(-1, dp(48)))

        adapter = TextAdapter()
        rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@TextsActivity)
            adapter = this@TextsActivity.adapter
            clipToPadding = false
            clipChildren = false
        }
        empty = TextView(this).apply {
            text = "এখনও কোনো লেখা নেই"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(Ui.SUB))
        }
        val holder = android.widget.FrameLayout(this)
        holder.addView(rv, android.widget.FrameLayout.LayoutParams(-1, -1))
        holder.addView(empty, android.widget.FrameLayout.LayoutParams(-1, -1))
        root.addView(holder, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(10) })
        setContentView(root)

        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun onMove(r: RecyclerView, vh: RecyclerView.ViewHolder, t: RecyclerView.ViewHolder): Boolean {
                val from = vh.bindingAdapterPosition
                val to = t.bindingAdapterPosition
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
                    vh.itemView.animate().scaleX(1.03f).scaleY(1.03f).alpha(0.92f).setDuration(120).start()
                }
            }

            override fun clearView(r: RecyclerView, vh: RecyclerView.ViewHolder) {
                super.clearView(r, vh)
                vh.itemView.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120).start()
                Texts.save(this@TextsActivity, items)
                adapter.notifyItemRangeChanged(0, items.size)
            }
        }).attachToRecyclerView(rv)
        refresh()
    }

    private fun refresh() {
        items.clear()
        items.addAll(Texts.list(this))
        adapter.notifyDataSetChanged()
        empty.visibility = if (items.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
    }

    private inner class TextHolder(val row: LinearLayout, val num: TextView, val label: TextView) :
        RecyclerView.ViewHolder(row)

    private inner class TextAdapter : RecyclerView.Adapter<TextHolder>() {
        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TextHolder {
            val row = LinearLayout(this@TextsActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = Ui.ripple(this@TextsActivity, Color.WHITE, 14)
                layoutParams = RecyclerView.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
            }
            val num = Ui.badge(this@TextsActivity, 0).apply { textSize = 12f }
            row.addView(num, LinearLayout.LayoutParams(dp(26), dp(26)).apply { rightMargin = dp(12) })
            val label = TextView(this@TextsActivity).apply {
                textSize = 15f
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(Color.parseColor(Ui.TEXT))
            }
            row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(TextView(this@TextsActivity).apply {
                text = "≡"
                textSize = 22f
                setTextColor(Color.parseColor("#9CA3AF"))
            }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
            return TextHolder(row, num, label)
        }

        override fun onBindViewHolder(h: TextHolder, position: Int) {
            h.num.text = (position + 1).toString()
            h.label.text = items[position]
            h.row.setOnClickListener {
                val p = h.bindingAdapterPosition
                if (p >= 0) edit(p)
            }
        }
    }

    private fun edit(index: Int) {
        val list = Texts.list(this).toMutableList()
        val et = EditText(this).apply {
            setText(if (index >= 0) list[index] else "")
            minLines = 3
            gravity = Gravity.TOP
        }
        val b = AlertDialog.Builder(this)
            .setTitle(if (index >= 0) "লেখা বদলান" else "নতুন লেখা")
            .setView(et)
            .setPositiveButton("সেভ") { _, _ ->
                val v = et.text.toString().trim()
                if (v.isNotEmpty()) {
                    if (index >= 0) list[index] = v else list.add(v)
                    Texts.save(this, list)
                    refresh()
                }
            }
        if (index >= 0) {
            b.setNegativeButton("মুছুন") { _, _ ->
                list.removeAt(index)
                Texts.save(this, list)
                refresh()
            }
            b.setNeutralButton("বাতিল", null)
        } else {
            b.setNegativeButton("বাতিল", null)
        }
        b.show()
    }
}
