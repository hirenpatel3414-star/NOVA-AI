package com.example.nova

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.Settings
import java.util.Locale

// 1. States Define karo (Nova kya soch raha hai)
enum class NovaState {
    NORMAL,             // Normal Mode
    WAITING_FOR_NAME,   // Naam ka wait kar raha hai
    WAITING_FOR_MSG     // Message body ka wait kar raha hai
}

class CommandProcessor(private val context: Context) {

    // Managers
    private val callManager = CallManager(context)
    private val systemManager = SystemManager(context)
    private val cameraHelper = CameraHelper(context)
    private val messageManager = MessageManager(context)
    private val mediaManager = MediaManager(context)
    private val reminderManager = ReminderManager(context)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    // 🧠 MEMORY (Yaad rakhne ke liye)
    private var currentState = NovaState.NORMAL
    private var tempContactName: String = ""

    fun execute(command: String): String {
        val lower = command.toLowerCase(Locale.ROOT)

        // 🛑 CANCEL COMMAND (Kabhi bhi baat kaatne ke liye)
        if (lower.contains("cancel") || lower.contains("stop") || lower.contains("rehne do")) {
            currentState = NovaState.NORMAL
            tempContactName = ""
            return "Cancelled. Back to normal mode."
        }

        // ==========================================
        // 🗣️ CONVERSATION MODE (Step-by-Step Baat)
        // ==========================================

        // STEP 2: Agar Nova NAAM ka wait kar raha hai
        if (currentState == NovaState.WAITING_FOR_NAME) {
            tempContactName = command // Jo bola wo naam maan liya (e.g., "Rahul")
            currentState = NovaState.WAITING_FOR_MSG
            return "Ok, sending to $tempContactName. Sir, kya message bhejna hai?"
        }

        // STEP 3: Agar Nova MESSAGE ka wait kar raha hai
        if (currentState == NovaState.WAITING_FOR_MSG) {
            val messageBody = command // Jo bola wo message maan liya (e.g., "Tomorrow is exam")

            // Action perform karo
            val result = messageManager.sendWhatsApp(tempContactName, messageBody)

            // Reset to Normal
            currentState = NovaState.NORMAL
            tempContactName = ""

            return result
        }

        // ==========================================
        // 🚀 NORMAL MODE (Direct Commands)
        // ==========================================

        // Step 1: User ne bola "Send message on WhatsApp"
        if (lower.contains("send message on whatsapp") || lower.contains("whatsapp message")) {
            currentState = NovaState.WAITING_FOR_NAME
            return "Kis ko message bhejna hai?"
        }

        // --- Baaki Normal Commands ---
        val subCommands = lower.split(" and ", " aur ", " & ", " then ")
        if (subCommands.size > 1) {
            val responses = StringBuilder()
            for (singleCmd in subCommands) {
                val res = processSingleCommand(singleCmd.trim())
                if (res.isNotEmpty() && !res.contains("didn't get")) {
                    responses.append(res).append(". ")
                }
                if (singleCmd.startsWith("open")) {
                    try { Thread.sleep(1500) } catch (e: Exception) {}
                } else {
                    try { Thread.sleep(500) } catch (e: Exception) {}
                }
            }
            return if (responses.isEmpty()) "Commands executed." else responses.toString()
        } else {
            return processSingleCommand(lower)
        }
    }

    private fun processSingleCommand(lower: String): String {
        return when {
            // YouTube Search
            lower.contains("on youtube") || (lower.contains("youtube") && (lower.startsWith("play") || lower.startsWith("search"))) -> {
                val query = lower.replace("play ", "").replace("search ", "").replace("watch ", "").replace(" on youtube", "").replace("youtube", "").trim()
                playOnYouTube(query)
                "Playing $query on YouTube."
            }

            // App Launch
            lower.startsWith("open ") || lower.startsWith("launch ") -> {
                val appName = lower.replace("open ", "").replace("launch ", "").trim()
                if (appName.isNotEmpty()) launchAppByName(appName) else "Which app?"
            }

            // Music
            lower.contains("play music") -> { mediaManager.playPause(); "Playing Music." }
            lower.contains("stop music") || lower.contains("pause") -> { mediaManager.playPause(); "Paused." }
            lower.contains("next") -> { mediaManager.nextSong(); "Next." }
            lower.contains("previous") -> { mediaManager.previousSong(); "Previous." }

            // Volume
            lower.contains("volume up") -> { mediaManager.setVolume(true); "Volume Up." }
            lower.contains("volume down") -> { mediaManager.setVolume(false); "Volume Down." }

            // Call
            lower.startsWith("call") -> {
                val target = lower.replace("call", "").trim()
                callManager.makeCall(target, true)
            }

            // System
            lower.contains("flashlight") -> {
                val on = lower.contains("on")
                systemManager.toggleFlashlight(on)
                if(on) "On." else "Off."
            }

            // Floating Widget
            lower.contains("widget") -> {
                if (systemManager.canDrawOverlays()) {
                    context.startService(Intent(context, FloatingWidgetService::class.java))
                    "Opening Widget."
                } else {
                    systemManager.requestOverlayPermission()
                    "Please grant overlay permission."
                }
            }

            else -> "I didn't get that."
        }
    }

    // --- UTILS ---
    private fun playOnYouTube(query: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$query"))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            intent.setPackage("com.google.android.youtube")
            context.startActivity(intent)
        } catch (e: Exception) {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$query"))
            webIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(webIntent)
        }
    }

    private fun launchAppByName(appName: String): String {
        val pm = context.packageManager
        if (appName.contains("music")) {
            val miuiMusic = "com.miui.player"
            if (isPackageInstalled(miuiMusic, pm)) { openPackage(miuiMusic); return "Opening Music." }
        }
        val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        var bestMatchPackage: String? = null
        for (packageInfo in packages) {
            val label = pm.getApplicationLabel(packageInfo).toString().toLowerCase(Locale.ROOT)
            if (label == appName || label.contains(appName)) {
                bestMatchPackage = packageInfo.packageName
                if (label == appName) break
            }
        }
        return if (bestMatchPackage != null) { openPackage(bestMatchPackage); "Opening." } else "App not found."
    }

    private fun openPackage(pkg: String) {
        try {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {}
    }

    private fun isPackageInstalled(pkg: String, pm: PackageManager): Boolean {
        return try { pm.getPackageInfo(pkg, 0); true } catch (e: Exception) { false }
    }
}
