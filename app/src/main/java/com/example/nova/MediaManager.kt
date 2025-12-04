package com.example.nova

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.view.KeyEvent

class MediaManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    // --- 🎵 1. PLAY / PAUSE ---
    fun playPause() {
        if (audioManager.isMusicActive) {
            // If playing, pause it
            sendMediaButton(KeyEvent.KEYCODE_MEDIA_PAUSE)
        } else {
            // If not playing, try to play
            sendMediaButton(KeyEvent.KEYCODE_MEDIA_PLAY)
            // Fallback: If no app is open, launch Spotify/Music app
            if (!audioManager.isMusicActive) {
                launchMusicApp()
            }
        }
    }

    // --- ⏭️ 2. NEXT SONG ---
    fun nextSong() {
        sendMediaButton(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    // --- ⏮️ 3. PREVIOUS SONG ---
    fun previousSong() {
        sendMediaButton(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    // --- 🔊 4. VOLUME CONTROL ---
    fun setVolume(raise: Boolean) {
        val direction = if (raise) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    }

    // --- HELPER: Simulate Button Press ---
    private fun sendMediaButton(keyCode: Int) {
        val downEvent = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
        val upEvent = KeyEvent(KeyEvent.ACTION_UP, keyCode)
        audioManager.dispatchMediaKeyEvent(downEvent)
        audioManager.dispatchMediaKeyEvent(upEvent)
    }

    // --- HELPER: Launch Player if nothing is playing ---
    private fun launchMusicApp() {
        try {
            // Try opening Spotify first
            val intent = context.packageManager.getLaunchIntentForPackage("com.spotify.music")
                ?: context.packageManager.getLaunchIntentForPackage("com.google.android.apps.youtube.music") // Or YT Music
                ?: Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC) // Default Music App

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                // Wait a bit and hit play
                Thread {
                    Thread.sleep(2000)
                    sendMediaButton(KeyEvent.KEYCODE_MEDIA_PLAY)
                }.start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
