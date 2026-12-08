package com.example.photokeyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView

class AppPickerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pm = packageManager
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launch, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }

        val allowed = Allowed.get(this).toMutableSet()
        val list = ListView(this).apply {
            choiceMode = ListView.CHOICE_MODE_MULTIPLE
            adapter = ArrayAdapter(
                this@AppPickerActivity,
                android.R.layout.simple_list_item_multiple_choice,
                apps.map { it.second }
            )
        }
        apps.forEachIndexed { i, a -> list.setItemChecked(i, allowed.contains(a.first)) }
        list.setOnItemClickListener { _, _, pos, _ ->
            val pkg = apps[pos].first
            if (list.isItemChecked(pos)) allowed.add(pkg) else allowed.remove(pkg)
            Allowed.set(this, allowed)
        }

        val pad = (16 * resources.displayMetrics.density).toInt()
        val header = TextView(this).apply {
            text = "যে অ্যাপে প্যানেল দেখাবে সেগুলো টিক দিন"
            textSize = 16f
            setPadding(pad, pad, pad, pad)
        }
        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            addView(header)
            addView(list, android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        setContentView(root)
    }
}
