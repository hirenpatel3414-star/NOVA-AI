package com.example.nova

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import ai.picovoice.porcupine.PorcupineManager

class NovaService : Service() {

    private var porcupineManager: PorcupineManager? = null
    private var wakeLock: PowerManager.WakeLock? = null

    // Access Key
    private val accessKey = "u2ZBkyWqiD/tdovGkH20/oMwlu02YnQZJQO5/pqIB8CZh835IpbKTg=="
    private val assetKeywordFilename = "HELLO-NOVA_en_android_v3_0_0.ppn"

    override fun onCreate() {
        super.onCreate()

        // 1. Notification dikhana zaroori hai taaki Android service ko na maare
        startForegroundServiceNotification()

        // 2. ⚡ CPU WAKE LOCK (Sabse Zaroori Screen Off ke liye) ⚡
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Nova:WakeLock")
        // CPU ko 24/7 jagaye rakho
        wakeLock?.acquire()

        // 3. Listening shuru karo
        initPorcupine()
    }

    private fun initPorcupine() {
        try {
            val keywordPath = copyAssetToInternalStorage(assetKeywordFilename)
            porcupineManager = PorcupineManager.Builder()
                .setAccessKey(accessKey)
                .setKeywordPath(keywordPath)
                .setSensitivity(0.7f)
                .build(applicationContext) {

                    // 🎯 Jab "Hello Nova" sunai de:

                    // A. Mic free karo taaki MainActivity use kar sake
                    try { porcupineManager?.stop() } catch (e: Exception) {}

                    // B. MainActivity ko start karo (Screen ON hogi)
                    launchMainActivity()
                }
            porcupineManager?.start()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun launchMainActivity() {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        intent.putExtra("HELLO_NOVA_TRIGGER", true)
        startActivity(intent)
    }

    private fun startForegroundServiceNotification() {
        val channelId = "NovaServiceChannel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Nova Listener", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Nova is Listening")
            .setContentText("Say 'Hello Nova' even if screen is off.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        startForeground(1, notification)
    }

    private fun copyAssetToInternalStorage(filename: String): String {
        val file = getFileStreamPath(filename)
        if (!file.exists()) {
            assets.open(filename).use { input ->
                openFileOutput(filename, MODE_PRIVATE).use { output -> input.copyTo(output) }
            }
        }
        return file.absolutePath
    }

    override fun onDestroy() {
        // Safayi
        try { porcupineManager?.stop(); porcupineManager?.delete() } catch (e: Exception) {}
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (e: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
