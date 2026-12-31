package com.ranbirstudio.keyboard

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.Toast

class SettingsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val swHaptic = findViewById<Switch>(R.id.sw_haptic)
        val swSound = findViewById<Switch>(R.id.sw_sound)
        val etChatGpt = findViewById<EditText>(R.id.et_chatgpt_link)
        val etGemini = findViewById<EditText>(R.id.et_gemini_link)

        swHaptic.isChecked = Prefs.isHapticEnabled(this)
        swSound.isChecked = Prefs.isSoundEnabled(this)
        etChatGpt.setText(Prefs.getCustomChatGptUrl(this))
        etGemini.setText(Prefs.getCustomGeminiUrl(this))

        swHaptic.setOnCheckedChangeListener { _, checked ->
            Prefs.setHapticEnabled(this, checked)
        }
        swSound.setOnCheckedChangeListener { _, checked ->
            Prefs.setSoundEnabled(this, checked)
        }

        findViewById<Button>(R.id.btn_save_links).setOnClickListener {
            Prefs.setCustomChatGptUrl(this, etChatGpt.text.toString())
            Prefs.setCustomGeminiUrl(this, etGemini.text.toString())
            Toast.makeText(this, "सेटिंग्स सेव हो गईं ✅", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btn_launch_yt_studio).setOnClickListener {
            ShortcutLauncher.openYtStudio(this)
        }
        findViewById<Button>(R.id.btn_launch_yt_create).setOnClickListener {
            ShortcutLauncher.openYtCreate(this)
        }
        findViewById<Button>(R.id.btn_launch_yt_normal).setOnClickListener {
            ShortcutLauncher.openNormalYouTube(this)
        }

        findViewById<Button>(R.id.btn_settings_mic).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "Mic Permission चालू है ✅", Toast.LENGTH_SHORT).show()
                } else {
                    requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 102)
                }
            }
        }
    }
}
