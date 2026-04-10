package io.github.martinezanthony.qslider.utils

import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog

/*
 * Utility dialog for displaying a titled option list with optional description text
 */
fun AppCompatActivity.showOptionsDialog(
    title: String,
    options: Array<String>,
    message: String? = null,
    onSelected: (Int) -> Unit
) {
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, dpToPxInt(16f), 0, dpToPxInt(8f))
    }

    if (!message.isNullOrBlank()) {
        val messageView = TextView(this).apply {
            text = message
            textSize = 14f
            alpha = 0.8f
            setPadding(dpToPxInt(24f), 0, dpToPxInt(24f), dpToPxInt(12f))
        }
        content.addView(messageView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    val listView = ListView(this).apply {
        adapter = object : ArrayAdapter<String>(this@showOptionsDialog, android.R.layout.simple_list_item_1, options) {
            override fun getView(position: Int, convertView: android.view.View?, parent: ViewGroup): android.view.View {
                val view = super.getView(position, convertView, parent)
                val textView = view.findViewById<TextView>(android.R.id.text1)
                textView.setPadding(dpToPxInt(24f), textView.paddingTop, dpToPxInt(24f), textView.paddingBottom)
                return view
            }
        }
    }

    content.addView(listView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

    var dialog: AlertDialog? = null

    listView.setOnItemClickListener { _, _, position, _ ->
        try {
            onSelected(position)
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            dialog?.dismiss()
        }
    }

    dialog = AlertDialog.Builder(this)
        .setTitle(title)
        .setView(content)
        .show()
}