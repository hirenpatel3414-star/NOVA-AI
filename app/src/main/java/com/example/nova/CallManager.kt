package com.example.nova

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

class CallManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager

    // --- MAIN CALL FUNCTION ---
    @SuppressLint("MissingPermission")
    fun makeCall(targetNameOrNumber: String, isSpeaker: Boolean): String {

        // 1. Check Permissions
        if (!hasPermission(Manifest.permission.CALL_PHONE)) {
            return "I don't have permission to make calls."
        }
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
            return "I need permission to read your contacts."
        }

        // 2. Identify Number or Name
        var finalNumber: String? = null
        var finalName: String = targetNameOrNumber

        if (targetNameOrNumber.any { it.isDigit() } && targetNameOrNumber.length > 9) {
            // Agar user ne number bola hai (e.g. "98765...")
            finalNumber = targetNameOrNumber
        } else {
            // Agar user ne naam bola hai (e.g. "Aryan")
            // Search Contact Info (Name + Number)
            val contactInfo = getContactInfo(targetNameOrNumber)

            if (contactInfo != null) {
                finalName = contactInfo.first  // Asli Contact Name (e.g. "Aryan Vankachh")
                finalNumber = contactInfo.second // Number
            } else {
                return "I couldn't find any contact named $targetNameOrNumber."
            }
        }

        // 3. Make the Call
        if (finalNumber != null) {
            try {
                val intent = Intent(Intent.ACTION_CALL)
                intent.data = Uri.parse("tel:$finalNumber")
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)

                if (isSpeaker) enableSpeaker()

                // 🔥 Nova bolega: "Found Aryan Vankachh. OK Sir, calling."
                return "Found $finalName. OK Sir, calling."

            } catch (e: Exception) {
                e.printStackTrace()
                return "Error trying to call."
            }
        }

        return "Invalid number."
    }

    // --- ANSWER CALL ---
    @SuppressLint("MissingPermission")
    fun answerCall(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (hasPermission(Manifest.permission.ANSWER_PHONE_CALLS)) {
                try {
                    telecomManager.acceptRingingCall()
                    return "Call answered."
                } catch (e: Exception) {
                    return "Failed to answer."
                }
            }
        }
        return "I cannot answer calls on this Android version."
    }

    // --- REJECT CALL ---
    @SuppressLint("MissingPermission")
    fun rejectCall(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (hasPermission(Manifest.permission.ANSWER_PHONE_CALLS)) {
                try {
                    telecomManager.endCall()
                    return "Call ended."
                } catch (e: Exception) {
                    return "Failed to end call."
                }
            }
        }
        return "I cannot end calls on this Android version."
    }

    // --- 🔍 SMART CONTACT SEARCH (Returns Name & Number) ---
    @SuppressLint("Range")
    private fun getContactInfo(name: String): Pair<String, String>? {
        val resolver = context.contentResolver

        // Query: Name ke andar dhoondo (Partial Match)
        // E.g. "Aryan" search karne pe "Aryan 1" aur "Aryan Vankachh" dono milenge
        val cursor = resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$name%"), // % symbol ka matlab aage peeche kuch bhi ho sakta hai
            null
        )

        var bestName: String? = null
        var bestNumber: String? = null

        if (cursor != null) {
            if (cursor.moveToFirst()) {
                // Pehla match utha lo
                bestName = cursor.getString(cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME))
                bestNumber = cursor.getString(cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER))
            }
            cursor.close()
        }

        return if (bestName != null && bestNumber != null) {
            Pair(bestName, bestNumber)
        } else {
            null
        }
    }

    private fun enableSpeaker() {
        Thread {
            try {
                Thread.sleep(1000) // Call connect hone ka thoda wait
                audioManager.mode = AudioManager.MODE_IN_CALL
                audioManager.isSpeakerphoneOn = true
            } catch (e: Exception) {}
        }.start()
    }

    private fun hasPermission(perm: String) =
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
}
