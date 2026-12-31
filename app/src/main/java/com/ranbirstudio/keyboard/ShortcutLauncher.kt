package com.ranbirstudio.keyboard

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Exact link & app package mapping locked per RS-MASTER-301226-001 (Rule #24).
 * - Only 2 YouTube channel links (no Instagram links).
 * - WhatsApp button launches WhatsApp Business (com.whatsapp.w4b) directly.
 * - Telegram button launches normal Telegram (org.telegram.messenger).
 * - ChatGPT & Gemini resume active task/folder without CLEAR_TASK unless a custom folder URL is configured.
 * - Facebook uses updated profile ID 61597776497333.
 */
object ShortcutLauncher {

    const val URL_CHANNEL_KDM = "https://youtube.com/@kdmranabir2925?si=IGC69cdh2n_Okh7s"
    const val URL_CHANNEL_AMR = "https://youtube.com/@animemovierrealistic?si=JzqnY4W1Powb8XWd"
    const val URL_FACEBOOK = "https://www.facebook.com/profile.php?id=61597776497333"
    const val FB_PROFILE_ID = "61597776497333"

    const val PKG_TELEGRAM = "org.telegram.messenger"
    const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    const val PKG_YT_STUDIO = "com.google.android.apps.youtube.creator"
    const val PKG_YT_CREATE = "com.google.android.apps.youtube.producer"
    const val PKG_YOUTUBE_NORMAL = "com.google.android.youtube"
    const val PKG_GEMINI = "com.google.android.apps.bard"
    const val PKG_CHATGPT = "com.openai.chatgpt"
    const val PKG_FACEBOOK = "com.facebook.katana"

    fun openUrl(ctx: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
        } catch (e: Exception) {
            toast(ctx, "लिंक खोलने के लिए ब्राउज़र नहीं मिला")
        }
    }

    /**
     * Resumes an installed app directly in its existing task/screen whenever it is alive in memory.
     * Avoids FLAG_ACTIVITY_CLEAR_TASK / CLEAR_TOP so ChatGPT/Gemini stay on your active folder/chat.
     */
    fun openAppOrWeb(ctx: Context, packageName: String, fallbackUrl: String, friendlyName: String) {
        try {
            val launchIntent = ctx.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                ctx.startActivity(launchIntent)
                return
            }
        } catch (_: Exception) {
            // Fall through to browser fallback
        }
        toast(ctx, "$friendlyName ऐप नहीं मिला, ब्राउज़र खोल रहे हैं...")
        openUrl(ctx, fallbackUrl)
    }

    fun openFacebookProfile(ctx: Context) {
        // Prefer Facebook app with direct profile link, fallback to app launch, then web URL
        try {
            val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("fb://facewebmodal/f?href=$URL_FACEBOOK")).apply {
                setPackage(PKG_FACEBOOK)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (appIntent.resolveActivity(ctx.packageManager) != null) {
                ctx.startActivity(appIntent)
                return
            }
        } catch (_: Exception) { }

        openAppOrWeb(ctx, PKG_FACEBOOK, URL_FACEBOOK, "Facebook")
    }

    fun openWhatsAppBusiness(ctx: Context) {
        // Strictly targets WhatsApp Business (com.whatsapp.w4b) first per user requirement
        openAppOrWeb(ctx, PKG_WHATSAPP_BUSINESS, "https://wa.me", "WhatsApp Business")
    }

    fun openTelegram(ctx: Context) {
        openAppOrWeb(ctx, PKG_TELEGRAM, "https://web.telegram.org", "Telegram")
    }

    fun openYtStudio(ctx: Context) {
        openAppOrWeb(ctx, PKG_YT_STUDIO, "https://studio.youtube.com", "YouTube Studio")
    }

    fun openYtCreate(ctx: Context) {
        openAppOrWeb(ctx, PKG_YT_CREATE, "https://www.youtube.com", "YouTube Create")
    }

    fun openNormalYouTube(ctx: Context) {
        openAppOrWeb(ctx, PKG_YOUTUBE_NORMAL, "https://www.youtube.com", "YouTube")
    }

    fun openChatGpt(ctx: Context) {
        val customUrl = Prefs.getCustomChatGptUrl(ctx)
        if (customUrl.startsWith("http://") || customUrl.startsWith("https://")) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(customUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(intent)
                return
            } catch (_: Exception) { }
        }
        openAppOrWeb(ctx, PKG_CHATGPT, "https://chatgpt.com", "ChatGPT")
    }

    fun openGemini(ctx: Context) {
        val customUrl = Prefs.getCustomGeminiUrl(ctx)
        if (customUrl.startsWith("http://") || customUrl.startsWith("https://")) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(customUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(intent)
                return
            } catch (_: Exception) { }
        }
        openAppOrWeb(ctx, PKG_GEMINI, "https://gemini.google.com", "Gemini")
    }

    fun openDialer(ctx: Context, number: String = "") {
        try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
        } catch (_: Exception) {
            toast(ctx, "फोन डायलर उपलब्ध नहीं है")
        }
    }

    fun openNumbersVault(ctx: Context) {
        val intent = Intent(ctx, NumbersVaultActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    fun openSettings(ctx: Context) {
        val intent = Intent(ctx, SettingsActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    private fun toast(ctx: Context, msg: String) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }
}
