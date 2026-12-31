package com.ranbirstudio.keyboard

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class NumbersVaultActivity : Activity() {

    private lateinit var db: VaultDbHelper
    private lateinit var listContainer: LinearLayout
    private lateinit var tvEmpty: TextView
    private lateinit var etLabel: EditText
    private lateinit var etNumber: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_numbers_vault)

        db = VaultDbHelper(this)
        listContainer = findViewById(R.id.vault_list_container)
        tvEmpty = findViewById(R.id.tv_vault_empty)
        etLabel = findViewById(R.id.et_vault_label)
        etNumber = findViewById(R.id.et_vault_number)

        findViewById<Button>(R.id.btn_vault_add).setOnClickListener {
            val label = etLabel.text.toString().trim()
            val number = etNumber.text.toString().trim()
            if (label.isEmpty() || number.isEmpty()) {
                Toast.makeText(this, "नाम और नंबर दोनों लिखें", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            db.addEntry(label, number)
            etLabel.setText("")
            etNumber.setText("")
            Toast.makeText(this, "सेव हो गया ✅", Toast.LENGTH_SHORT).show()
            reloadList()
        }

        reloadList()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    private fun reloadList() {
        listContainer.removeAllViews()
        val entries = db.listEntries()
        tvEmpty.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE

        for (item in entries) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_control_key)
                setPadding(dp(12), dp(10), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvName = TextView(this).apply {
                text = item.name
                setTextColor(Color.parseColor("#4DFF9B"))
                textSize = 14f
                setTypeface(null, android.graphics.Typeface.BOLD)
            }

            val tvPhone = TextView(this).apply {
                text = item.phone
                setTextColor(Color.WHITE)
                textSize = 15f
            }

            textCol.addView(tvName)
            textCol.addView(tvPhone)

            val btnCopy = Button(this).apply {
                text = "Copy"
                textSize = 11f
                setTextColor(Color.WHITE)
                setBackgroundResource(R.drawable.bg_topbar_slot)
                layoutParams = LinearLayout.LayoutParams(dp(58), dp(36)).apply { marginEnd = dp(4) }
                setOnClickListener {
                    val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(item.name, item.phone))
                    Toast.makeText(this@NumbersVaultActivity, "Copy हो गया ✅", Toast.LENGTH_SHORT).show()
                }
            }

            val btnCall = Button(this).apply {
                text = "Call"
                textSize = 11f
                setTextColor(Color.WHITE)
                setBackgroundResource(R.drawable.bg_key_bright_green)
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(36)).apply { marginEnd = dp(4) }
                setOnClickListener {
                    ShortcutLauncher.openDialer(this@NumbersVaultActivity, item.phone)
                }
            }

            val btnDel = Button(this).apply {
                text = "✕"
                textSize = 12f
                setTextColor(Color.parseColor("#FF7A7A"))
                setBackgroundResource(R.drawable.bg_topbar_slot)
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(36))
                setOnClickListener {
                    db.removeEntry(item.id)
                    reloadList()
                }
            }

            card.addView(textCol)
            card.addView(btnCopy)
            card.addView(btnCall)
            card.addView(btnDel)
            listContainer.addView(card)
        }
    }

    override fun onDestroy() {
        db.close()
        super.onDestroy()
    }
}
