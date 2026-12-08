package com.example.photokeyboard

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Button
import android.widget.TextView
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

class PanelService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var panel: LinearLayout? = null
    private var strip: LinearLayout? = null
    private var sendBtn: Button? = null
    private var textStrip: LinearLayout? = null
    private val textItems = ArrayList<String>()
    private val selectedTexts = ArrayList<Int>()
    private val selected = ArrayList<String>()
    private val bitmaps = HashMap<String, Bitmap>()
    private lateinit var wm: WindowManager

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        handler.removeCallbacks(check)
        handler.postDelayed(check, 200)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        hide()
        super.onDestroy()
    }

    private val check = Runnable {
        val ime = windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        val appPkg = currentAppPackage()
        if (ime == null) dismissed = false
        if (dismissed || ime == null || appPkg == null || !Allowed.get(this).contains(appPkg)) {
            hide()
        } else {
            val r = Rect()
            ime.getBoundsInScreen(r)
            // প্যানেল বসবে চ্যাটের লেখার বক্সের ওপরে; বক্স না পেলে কিবোর্ডের ওপরে
            val box = Rect()
            findInput()?.takeIf { it.isEditable }?.getBoundsInScreen(box)
            val half = resources.displayMetrics.heightPixels / 3
            show(if (box.top in half until r.top) box.top - dp(12) else r.top)
        }
    }

    private fun currentAppPackage(): String? {
        val w = windows.firstOrNull {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && (it.isActive || it.isFocused)
        }
        return w?.root?.packageName?.toString() ?: rootInActiveWindow?.packageName?.toString()
    }

    private var dismissed = false
    private var dragY = 0
    private var anchor = 0

    private fun round(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun buildPanel(): LinearLayout {
        val wrap = LinearLayout.LayoutParams.WRAP_CONTENT
        val full = LinearLayout.LayoutParams.MATCH_PARENT
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(Color.WHITE, 18).apply { setStroke(dp(1), Color.parseColor("#E0E3E8")) }
            setPadding(dp(12), dp(4), dp(12), dp(10))
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val handle = TextView(this).apply {
            text = "≡  টেনে সরান"
            textSize = 13f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.parseColor("#6B7280"))
        }
        var lastY = 0f
        handle.setOnTouchListener { _, e ->
            if (e.action == android.view.MotionEvent.ACTION_MOVE) {
                dragY += (e.rawY - lastY).toInt()
                show(anchor)
            }
            lastY = e.rawY
            true
        }
        header.addView(handle, LinearLayout.LayoutParams(0, dp(36), 1f))
        val close = TextView(this).apply {
            text = "✕"
            contentDescription = "বন্ধ করুন"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#374151"))
            setOnClickListener { dismissed = true; hide() }
        }
        header.addView(close, LinearLayout.LayoutParams(dp(40), dp(36)))
        root.addView(header)

        // ছবির সারি (এক লাইনে, পাশে স্ক্রল হয়) + ডান পাশে ছোট সেন্ড বাটন
        val s = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(s)
        }, LinearLayout.LayoutParams(0, dp(66), 1f))

        val b = Button(this).apply {
            isAllCaps = false
            textSize = 13f
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(0, 0, 0, 0)
            text = "সেন্ড"
            setTextColor(Color.WHITE)
            background = round(Color.BLACK, 20).apply {
                color = android.content.res.ColorStateList(
                    arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
                    intArrayOf(Color.parseColor("#9CA3AF"), Color.parseColor("#1A73E8")))
            }
            setOnClickListener { sendAll() }
        }
        row.addView(b, LinearLayout.LayoutParams(dp(60), dp(40)).apply { leftMargin = dp(8) })
        root.addView(row, LinearLayout.LayoutParams(full, wrap))

        val ts = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        root.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(ts)
        }, LinearLayout.LayoutParams(full, wrap).apply { topMargin = dp(6) })
        strip = s
        sendBtn = b
        textStrip = ts
        return root
    }

    private fun reload() {
        val files = Photos.list(this)
        selected.clear()
        files.forEach { selected.add(it.name) }
        bitmaps.clear()
        for (f in files) {
            val bmp = BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = 8 })
            if (bmp != null) bitmaps[f.name] = bmp
        }
        textItems.clear()
        textItems.addAll(Texts.list(this))
        selectedTexts.clear()
        textItems.indices.forEach { selectedTexts.add(it) }
        rebuildTexts()
        rebuildStrip()
    }

    private fun rebuildTexts() {
        val ts = textStrip ?: return
        ts.removeAllViews()
        textItems.forEachIndexed { i, t ->
            val order = selectedTexts.indexOf(i)
            val on = order >= 0
            val chip = TextView(this).apply {
                text = if (on) "${order + 1}. $t" else t
                textSize = 13f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = dp(150)
                setTextColor(if (on) Color.WHITE else Color.parseColor("#444444"))
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(if (on) Color.parseColor("#1A73E8") else Color.parseColor("#DDDDDD"))
                }
                setOnClickListener {
                    if (!selectedTexts.remove(i)) selectedTexts.add(i)
                    rebuildTexts()
                }
            }
            ts.addView(chip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, dp(6), 0)
            })
        }
        updateSendLabel()
    }

    private fun updateSendLabel() {
        sendBtn?.contentDescription = "সেন্ড: ছবি ${selected.size}, লেখা ${selectedTexts.size}"
    }

    private fun rebuildStrip() {
        val s = strip ?: return
        s.removeAllViews()
        for (f in Photos.list(this)) {
            val order = selected.indexOf(f.name)
            val on = order >= 0
            val img = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                bitmaps[f.name]?.let { setImageBitmap(it) }
                alpha = if (on) 1f else 0.3f
            }
            val cell = FrameLayout(this).apply {
                addView(img, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER))
                if (on) {
                    addView(Ui.badge(this@PanelService, order + 1),
                        FrameLayout.LayoutParams(dp(20), dp(20), Gravity.TOP or Gravity.START))
                }
                setOnClickListener {
                    if (!selected.remove(f.name)) selected.add(f.name)
                    rebuildStrip()
                }
            }
            s.addView(cell, LinearLayout.LayoutParams(dp(62), dp(62)).apply { setMargins(0, 0, dp(6), 0) })
        }
        updateSendLabel()
    }

    private fun show(keyboardTop: Int) {
        if (Photos.list(this).isEmpty() && Texts.list(this).isEmpty()) {
            hide()
            return
        }
        anchor = keyboardTop
        val first = panel == null
        if (first) {
            panel = buildPanel()
            reload()
        }
        val p = panel ?: return
        p.measure(
            View.MeasureSpec.makeMeasureSpec(resources.displayMetrics.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val h = p.measuredHeight
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = (keyboardTop - h + dragY).coerceIn(0, maxOf(0, keyboardTop - h))
            dragY = y - (keyboardTop - h)
        }
        if (first) {
            p.alpha = 0f
            wm.addView(p, lp)
            p.animate().alpha(1f).setDuration(180).start()
        } else wm.updateViewLayout(p, lp)
    }

    private fun hide() {
        panel?.let { runCatching { wm.removeView(it) } }
        panel = null
        strip = null
        sendBtn = null
        textStrip = null
        bitmaps.clear()
    }

    private fun sendAll() {
        val all = Photos.list(this)
        val files = selected.mapNotNull { n -> all.firstOrNull { it.name == n } }
        val texts = selectedTexts.mapNotNull { textItems.getOrNull(it) }
        if (files.isEmpty() && texts.isEmpty()) {
            Toast.makeText(this, "পাঠানোর মতো কিছু বাছাই করা নেই", Toast.LENGTH_SHORT).show()
            return
        }
        val pkg = currentAppPackage()
        if (pkg == null) {
            Toast.makeText(this, "চ্যাট অ্যাপ পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            return
        }
        if (Mode.batch(this) && files.size >= 2) {
            startShare(files, pkg, texts)
            return
        }
        sendBtn?.isEnabled = false
        val chat = readChatTitle()
        var t = 0L
        for (f in files) {
            handler.postDelayed({ if (sameChat(pkg, chat)) pasteOne(f, pkg) }, t)
            t += 4000L
        }
        if (texts.isNotEmpty()) {
            handler.postDelayed({ startTexts(pkg, chat, texts) }, t)
        } else {
            handler.postDelayed({ sendBtn?.isEnabled = true }, t)
        }
    }

    private var shareTitle: String? = null
    private var sharePkg: String? = null
    private var shareTexts: List<String> = emptyList()
    private var shareStep = 0
    private var shareStart = 0L
    private var stepStart = 0L

    private fun chatTitleLimit(): Int = (resources.displayMetrics.heightPixels * 0.18).toInt()

    private fun readChatTitle(): String? {
        val root = rootInActiveWindow ?: return null
        val limit = chatTitleLimit()
        val ignore = setOf("active now", "active", "online", "typing...", "সক্রিয়", "অনলাইন")
        val found = ArrayList<Triple<Int, Int, String>>()
        fun walk(n: AccessibilityNodeInfo) {
            val t = n.text?.toString()?.trim()
            if (!t.isNullOrEmpty() && !n.isEditable && t.length <= 60 &&
                t.lowercase() !in ignore && !t.all { it.isDigit() || it == ':' }) {
                val r = Rect()
                n.getBoundsInScreen(r)
                if (r.top in 0..limit) found.add(Triple(r.top, r.left, t))
            }
            for (i in 0 until n.childCount) {
                val c = n.getChild(i) ?: continue
                walk(c)
            }
        }
        walk(root)
        return found.sortedWith(compareBy({ it.first }, { it.second })).firstOrNull()?.third
    }

    private fun startShare(files: List<File>, pkg: String, texts: List<String>) {
        val title = readChatTitle()
        if (title == null) {
            Toast.makeText(this, "চ্যাটের নাম পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            return
        }
        val uris = ArrayList<Uri>()
        for (f in files) {
            val u = FileProvider.getUriForFile(this, "$packageName.files", f)
            grantUriPermission(pkg, u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            uris.add(u)
        }
        val clip = ClipData.newUri(contentResolver, "photos", uris[0])
        for (i in 1 until uris.size) clip.addItem(ClipData.Item(uris[i]))
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/*"
            setPackage(pkg)
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "এই অ্যাপে একসাথে শেয়ার করা যায়নি। পাঠানোর ধরন বদলে দেখুন", Toast.LENGTH_LONG).show()
            return
        }
        sendBtn?.isEnabled = false
        shareTitle = title
        sharePkg = pkg
        shareTexts = texts
        shareStep = 1
        shareStart = System.currentTimeMillis()
        stepStart = shareStart
        handler.removeCallbacks(shareTick)
        handler.postDelayed(shareTick, 2000)
    }

    private val shareTick: Runnable = object : Runnable {
        override fun run() {
            if (shareStep == 0) return
            val now = System.currentTimeMillis()
            if (now - shareStart > 30000) {
                Toast.makeText(this@PanelService, "চ্যাট বা সেন্ড বাটন পাওয়া যায়নি। নিজে বাছাই করুন", Toast.LENGTH_LONG).show()
                finishShare(false)
                return
            }
            val root = rootInActiveWindow
            if (root != null && root.packageName?.toString() == sharePkg) {
                if (shareStep == 1) {
                    val title = shareTitle ?: ""
                    val limit = chatTitleLimit()
                    val matches = root.findAccessibilityNodeInfosByText(title).filter {
                        !it.isEditable && it.text?.toString()?.trim().equals(title, true) &&
                            bounds(it).top > limit
                    }
                    if (matches.size > 1) {
                        stopShare("একই নামে একাধিক জন আছে। নিজে বাছাই করুন")
                        return
                    }
                    val node = matches.firstOrNull()
                    if (node != null) {
                        val y = bounds(node).centerY()
                        // শুধু ওই নামের সারির সেন্ড বাটন
                        val rowSend = sendButtons(root).filter { Math.abs(bounds(it).centerY() - y) < dp(36) }
                        if (rowSend.size == 1) {
                            val ok = rowSend[0].performAction(AccessibilityNodeInfo.ACTION_CLICK)
                            finishShare(ok)
                            return
                        }
                        if (rowSend.isEmpty() && clickUp(node)) {
                            shareStep = 2
                            stepStart = now
                        }
                    }
                } else if (shareStep == 2) {
                    val low = (resources.displayMetrics.heightPixels * 0.6).toInt()
                    val btns = sendButtons(root).filter { bounds(it).centerY() > low }
                    if (btns.size == 1) {
                        finishShare(btns[0].performAction(AccessibilityNodeInfo.ACTION_CLICK))
                        return
                    }
                    if (now - stepStart > 7000) {
                        stopShare("সেন্ড বাটন নিশ্চিত হওয়া যায়নি। নিজে চাপুন")
                        return
                    }
                }
            }
            handler.postDelayed(this, 600)
        }
    }

    private fun bounds(n: AccessibilityNodeInfo) = Rect().also { n.getBoundsInScreen(it) }

    private fun sendButtons(n: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        fun walk(x: AccessibilityNodeInfo) {
            val label = ((x.text?.toString() ?: "") + " " + (x.contentDescription?.toString() ?: "")).trim().lowercase()
            if (x.isClickable && x.isVisibleToUser &&
                listOf("send", "পাঠান", "সেন্ড").any { label == it || label.startsWith("$it ") }) out.add(x)
            for (i in 0 until x.childCount) x.getChild(i)?.let { walk(it) }
        }
        walk(n)
        return out
    }

    private fun stopShare(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        finishShare(false)
    }

    // একই অ্যাপের একই চ্যাট খোলা আছে কি না
    private fun sameChat(pkg: String, title: String?): Boolean {
        val ok = rootInActiveWindow?.packageName?.toString() == pkg &&
            (title == null || readChatTitle() == title)
        if (!ok) Toast.makeText(this, "চ্যাট বদলে গেছে, তাই পাঠানো থামানো হলো", Toast.LENGTH_LONG).show()
        return ok
    }

    private fun clickUp(n: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = n
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur.isClickable) return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            cur = cur.parent
            depth++
        }
        return false
    }

    private fun finishShare(ok: Boolean) {
        val texts = shareTexts
        val title = shareTitle
        val pkg = sharePkg
        shareStep = 0
        shareTitle = null
        shareTexts = emptyList()
        sendBtn?.isEnabled = true
        if (ok && pkg != null && texts.isNotEmpty()) {
            startTexts(pkg, title, texts, 200L)
        }
    }

    private fun findInput(): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        return root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: findEditable(root)
    }

    private fun findEditable(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (n.isEditable) return n
        for (i in 0 until n.childCount) {
            val c = n.getChild(i) ?: continue
            findEditable(c)?.let { return it }
        }
        return null
    }

    private fun pasteOne(f: File, pkg: String) {
        val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
        grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newUri(contentResolver, f.name, uri))
        val input = findInput()
        if (input == null) {
            Toast.makeText(this, "লেখার বক্সে চাপ দিয়ে আবার চেষ্টা করুন", Toast.LENGTH_SHORT).show()
            return
        }
        input.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        input.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        handler.postDelayed({ clickSend() }, 1800)
    }

    // লেখাগুলো একটার পর একটা পাঠায়: চ্যাট স্ক্রিন ফিরে আসা পর্যন্ত অপেক্ষা করে,
    // লেখা বসায়, সেন্ড বাটন পেলে চাপে, তারপর পরের লেখা।
    private val textQueue = ArrayDeque<String>()
    private var textPkg: String? = null
    private var textTitle: String? = null
    private var textStage = 0
    private var textTries = 0

    private fun startTexts(pkg: String, title: String?, texts: List<String>, delay: Long = 0L) {
        textQueue.clear()
        textQueue.addAll(texts)
        textPkg = pkg
        textTitle = title
        textStage = 0
        textTries = 0
        sendBtn?.isEnabled = false
        handler.removeCallbacks(textTick)
        handler.postDelayed(textTick, delay)
    }

    private fun endTexts() {
        textPkg = null
        textQueue.clear()
        sendBtn?.isEnabled = true
    }

    private val textTick: Runnable = object : Runnable {
        override fun run() {
            val pkg = textPkg ?: return
            if (textQueue.isEmpty()) {
                endTexts()
                return
            }
            if (++textTries > 80) {
                Toast.makeText(this@PanelService, "লেখা পাঠানো যায়নি: চ্যাটের লেখার বক্স বা সেন্ড বাটন পাওয়া যায়নি", Toast.LENGTH_LONG).show()
                endTexts()
                return
            }
            val inChat = rootInActiveWindow?.packageName?.toString() == pkg &&
                (textTitle == null || readChatTitle() == textTitle)
            val input = if (inChat) findInput()?.takeIf { it.isEditable } else null
            if (input == null) {
                handler.postDelayed(this, 250)
                return
            }
            if (textStage == 0) {
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, textQueue.first())
                }
                input.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                textStage = 1
                handler.postDelayed(this, 300)
            } else if (clickSend()) {
                textQueue.removeFirst()
                textStage = 0
                textTries = 0
                handler.postDelayed(this, 400)
            } else {
                handler.postDelayed(this, 250)
            }
        }
    }

    private fun clickSend(): Boolean {
        val root = rootInActiveWindow ?: return false
        val labels = listOf("send", "পাঠান", "সেন্ড")
        return findClickable(root, labels)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
    }

    private fun findClickable(n: AccessibilityNodeInfo, labels: List<String>): AccessibilityNodeInfo? {
        val t = (n.text?.toString() ?: "") + " " + (n.contentDescription?.toString() ?: "")
        val low = t.trim().lowercase()
        if (n.isClickable && labels.any { low == it || low.startsWith("$it ") }) return n
        for (i in 0 until n.childCount) {
            val c = n.getChild(i) ?: continue
            findClickable(c, labels)?.let { return it }
        }
        return null
    }
}
