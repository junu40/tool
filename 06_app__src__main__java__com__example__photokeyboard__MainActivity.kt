package com.example.photokeyboard

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

class MainActivity : Activity() {
    private lateinit var statusDot: View
    private lateinit var statusTitle: TextView
    private lateinit var statusSub: TextView
    private lateinit var statusBtn: Button
    private lateinit var subAdd: TextView
    private lateinit var subSort: TextView
    private lateinit var subTexts: TextView
    private lateinit var subApps: TextView
    private lateinit var segBatch: TextView
    private lateinit var segPaste: TextView
    private lateinit var modeDesc: TextView

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(28))
        }

        // ---- শিরোনাম ----
        root.addView(TextView(this).apply {
            text = "ছবি প্যানেল"
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(Ui.TEXT))
        })
        root.addView(TextView(this).apply {
            text = "চ্যাটে কিবোর্ডের ওপরে ছবি ও লেখা পাঠানোর প্যানেল"
            textSize = 13f
            setTextColor(Color.parseColor(Ui.SUB))
            setPadding(0, dp(2), 0, dp(14))
        })

        // ---- অবস্থা কার্ড ----
        val status = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.rounded(this@MainActivity, Color.WHITE, 16)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        statusDot = View(this)
        top.addView(statusDot, LinearLayout.LayoutParams(dp(12), dp(12)).apply { rightMargin = dp(10) })
        statusTitle = TextView(this).apply {
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(Ui.TEXT))
        }
        top.addView(statusTitle)
        status.addView(top)
        statusSub = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor(Ui.SUB))
            setPadding(0, dp(4), 0, 0)
        }
        status.addView(statusSub)
        statusBtn = Button(this).apply {
            text = "অ্যাক্সেসিবিলিটি খুলে চালু করুন"
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = Ui.ripple(this@MainActivity, Color.parseColor(Ui.BLUE), 12)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        status.addView(statusBtn, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(10) })
        root.addView(status)

        // ---- ছবি ও লেখা ----
        root.addView(section("ছবি ও লেখা"))
        val g1 = group()
        subAdd = row(g1, "🖼️", "ছবি যোগ করুন") { pickPhotos() }
        subSort = row(g1, "↔️", "ছবি সাজান") {
            startActivity(Intent(this, PhotosActivity::class.java))
        }
        subTexts = row(g1, "💬", "ছবির পরে যাওয়ার লেখা") {
            startActivity(Intent(this, TextsActivity::class.java))
        }
        root.addView(g1)

        // ---- অ্যাপ ----
        root.addView(section("কোন অ্যাপে দেখাবে"))
        val g2 = group()
        subApps = row(g2, "📱", "অ্যাপ বাছাই করুন") {
            startActivity(Intent(this, AppPickerActivity::class.java))
        }
        root.addView(g2)

        // ---- পাঠানোর ধরন ----
        root.addView(section("পাঠানোর ধরন"))
        val seg = LinearLayout(this).apply {
            background = Ui.rounded(this@MainActivity, Color.parseColor("#E3E6EB"), 14)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        fun segBtn(label: String, batch: Boolean): TextView = TextView(this).apply {
            text = label
            textSize = 14f
            gravity = Gravity.CENTER
            setOnClickListener { Mode.set(this@MainActivity, batch); refresh() }
        }
        segBatch = segBtn("একসাথে (শেয়ার)", true)
        segPaste = segBtn("একটা একটা করে", false)
        seg.addView(segBatch, LinearLayout.LayoutParams(0, dp(42), 1f))
        seg.addView(segPaste, LinearLayout.LayoutParams(0, dp(42), 1f))
        root.addView(seg)
        modeDesc = TextView(this).apply {
            textSize = 12.5f
            setTextColor(Color.parseColor(Ui.SUB))
            setPadding(dp(4), dp(8), dp(4), 0)
        }
        root.addView(modeDesc)

        // ---- মুছে ফেলা ----
        root.addView(section("অন্যান্য"))
        val g3 = group()
        row(g3, "🗑️", "সব ছবি মুছুন", danger = true) {
            android.app.AlertDialog.Builder(this)
                .setMessage("সব ছবি মুছে ফেলবেন?")
                .setPositiveButton("মুছুন") { _, _ -> Photos.clear(this); refresh() }
                .setNegativeButton("বাতিল", null)
                .show()
        }
        root.addView(g3)

        // ---- সাহায্য ----
        root.addView(TextView(this).apply {
            textSize = 12.5f
            setTextColor(Color.parseColor(Ui.SUB))
            setPadding(dp(4), dp(16), dp(4), 0)
            text = "কীভাবে চলে: ছবি যোগ করুন → অ্যাপ বাছাই করুন → প্যানেল চালু করুন। " +
                "এরপর বাছাই করা অ্যাপে লেখার বক্সে চাপলে কিবোর্ডের ওপরে প্যানেল আসবে। " +
                "ছবিতে চাপ দিয়ে বাছাই/বাদ দিন, ডান পাশের সেন্ড চাপুন।"
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.parseColor(Ui.BG))
            isFillViewport = true
            addView(root)
        })
        refresh()
    }

    private fun section(title: String) = TextView(this).apply {
        text = title
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.parseColor(Ui.SUB))
        setPadding(dp(4), dp(20), 0, dp(8))
    }

    private fun group() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = Ui.rounded(this@MainActivity, Color.WHITE, 16)
    }

    /** একটি সেটিং সারি; নিচের ছোট লেখাটির TextView ফেরত দেয় যাতে পরে বদলানো যায় */
    private fun row(parent: LinearLayout, icon: String, title: String,
                    danger: Boolean = false, onClick: () -> Unit): TextView {
        if (parent.childCount > 0) {
            parent.addView(View(this).apply { setBackgroundColor(Color.parseColor("#EEF0F3")) },
                LinearLayout.LayoutParams(-1, dp(1)).apply { leftMargin = dp(64) })
        }
        val r = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = Ui.ripple(this@MainActivity, Color.WHITE, 16)
            isClickable = true
            setOnClickListener { onClick() }
        }
        r.addView(TextView(this).apply {
            text = icon
            textSize = 20f
            gravity = Gravity.CENTER
            background = Ui.rounded(this@MainActivity, Color.parseColor(if (danger) "#FEE2E2" else "#E8F0FE"), 12)
        }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(12) })
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = title
            textSize = 16f
            setTextColor(Color.parseColor(if (danger) "#DC2626" else Ui.TEXT))
        })
        val sub = TextView(this).apply {
            textSize = 12.5f
            setTextColor(Color.parseColor(Ui.SUB))
        }
        col.addView(sub)
        r.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        if (!danger) r.addView(TextView(this).apply {
            text = "›"
            textSize = 24f
            setTextColor(Color.parseColor("#9CA3AF"))
        })
        parent.addView(r)
        return sub
    }

    private fun pickPhotos() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(i, 1)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun serviceOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        return s?.split(':')?.any { it.startsWith("$packageName/") } == true
    }

    private fun refresh() {
        val photos = Photos.list(this).size
        val texts = Texts.list(this).size
        val apps = Allowed.get(this).size
        val on = serviceOn()

        statusDot.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(Color.parseColor(if (on) "#16A34A" else "#DC2626"))
        }
        statusTitle.text = if (on) "প্যানেল চালু আছে" else "প্যানেল বন্ধ আছে"
        statusSub.text = when {
            !on -> "অ্যাক্সেসিবিলিটি থেকে \"ছবি প্যানেল\" চালু করতে হবে"
            apps == 0 -> "এখনও কোনো অ্যাপ বাছাই করা নেই — নিচে \"অ্যাপ বাছাই করুন\" চাপুন"
            photos == 0 && texts == 0 -> "এখনও কোনো ছবি বা লেখা নেই — আগে ছবি যোগ করুন"
            else -> "বাছাই করা অ্যাপে কিবোর্ড খুললেই প্যানেল আসবে"
        }
        statusBtn.visibility = if (on) View.GONE else View.VISIBLE

        subAdd.text = "গ্যালারি থেকে এক বা একাধিক ছবি · এখন ${photos}টি"
        subSort.text = "চেপে ধরে টেনে ক্রম বদলান, ঘোরান বা মুছুন"
        subTexts.text = if (texts == 0) "ছবির পরে স্বয়ংক্রিয়ভাবে পাঠানো লেখা" else "${texts}টি লেখা সংরক্ষিত"
        subApps.text = if (apps == 0) "কোনো অ্যাপ বাছাই করা নেই" else "${apps}টি অ্যাপ বাছাই করা"

        val batch = Mode.batch(this)
        fun style(t: TextView, active: Boolean) {
            t.background = if (active) Ui.rounded(this, Color.WHITE, 11) else null
            t.setTextColor(Color.parseColor(if (active) Ui.BLUE else Ui.SUB))
            t.setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
        }
        style(segBatch, batch)
        style(segPaste, !batch)
        modeDesc.text = if (batch)
            "সেন্ড চাপলে ২+ ছবি শেয়ার হয়ে ওই চ্যাটেই এক মেসেজে যায়। লেখা পরে যায়।"
        else
            "ছবিগুলো একটার পর একটা পেস্ট হয়ে আলাদা আলাদা যায়।"
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 1 || resultCode != RESULT_OK || data == null) return
        val uris = mutableListOf<Uri>()
        data.clipData?.let { c -> for (i in 0 until c.itemCount) uris.add(c.getItemAt(i).uri) }
        data.data?.let { if (uris.isEmpty()) uris.add(it) }
        Thread {
            val dir = Photos.dir(this)
            var stamp = System.currentTimeMillis()
            for (u in uris) {
                try {
                    val type = contentResolver.getType(u) ?: "image/jpeg"
                    val ext = when {
                        type.contains("png") -> ".png"
                        type.contains("webp") -> ".webp"
                        else -> ".jpg"
                    }
                    val f = File(dir, "p${stamp++}$ext")
                    contentResolver.openInputStream(u)?.use { input ->
                        f.outputStream().use { out -> input.copyTo(out) }
                    }
                } catch (e: Exception) {
                    runOnUiThread { Toast.makeText(this, "একটি ছবি যোগ হয়নি", Toast.LENGTH_SHORT).show() }
                }
            }
            runOnUiThread { refresh() }
        }.start()
    }
}
