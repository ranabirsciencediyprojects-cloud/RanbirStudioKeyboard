package com.ranbirstudio.keyboard

import android.content.Context

object Prefs {
    private const val PREF_NAME = "ranbir_keyboard_prefs"
    private const val KEY_HAPTIC = "haptic_enabled"
    private const val KEY_SOUND = "sound_enabled"
    private const val KEY_CHATGPT_URL = "custom_chatgpt_url"
    private const val KEY_GEMINI_URL = "custom_gemini_url"
    private const val KEY_UPDATE_SEEN = "update_badge_seen_v1"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isHapticEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_HAPTIC, true)
    fun setHapticEnabled(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_HAPTIC, enabled).apply()
    }

    fun isSoundEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_SOUND, false)
    fun setSoundEnabled(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun getCustomChatGptUrl(ctx: Context): String = sp(ctx).getString(KEY_CHATGPT_URL, "") ?: ""
    fun setCustomChatGptUrl(ctx: Context, url: String) {
        sp(ctx).edit().putString(KEY_CHATGPT_URL, url.trim()).apply()
    }

    fun getCustomGeminiUrl(ctx: Context): String = sp(ctx).getString(KEY_GEMINI_URL, "") ?: ""
    fun setCustomGeminiUrl(ctx: Context, url: String) {
        sp(ctx).edit().putString(KEY_GEMINI_URL, url.trim()).apply()
    }

    fun isUpdateSeen(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_UPDATE_SEEN, false)
    fun setUpdateSeen(ctx: Context, seen: Boolean) {
        sp(ctx).edit().putBoolean(KEY_UPDATE_SEEN, seen).apply()
    }
}
