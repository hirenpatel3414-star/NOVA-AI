package com.example.nova

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.net.URLEncoder

class MessageManager(private val context: Context) {

    // --- 🟢 1. SEND SMS ---
    fun sendSMS(targetName: String, messageBody: String): String {
        if (!hasPermission(Manifest.permission.SEND_SMS)) return "I need SMS permission."

        val number = getContactNumber(targetName) ?: return "I couldn't find contact $targetName."

        return try {
            val smsManager = SmsManager.getDefault()
            smsManager.sendTextMessage(number, null, messageBody, null, null)
            "SMS sent to $targetName."
        } catch (e: Exception) {
            e.printStackTrace()
            "Failed to send SMS. Error: ${e.message}"
        }
    }

    // --- 🟢 2. SEND WHATSAPP ---
    fun sendWhatsApp(targetName: String, messageBody: String): String {
        val number = getContactNumber(targetName) ?: return "I couldn't find $targetName in contacts."

        // Clean number (remove spaces, dashes)
        val cleanNumber = number.replace(Regex("[^0-9]"), "")
        // Add country code if missing (Simple Logic: defaults to 91 for India if length is 10)
        val finalNumber = if (cleanNumber.length == 10) "91$cleanNumber" else cleanNumber

        return try {
            val url = "https://api.whatsapp.com/send?phone=$finalNumber&text=${URLEncoder.encode(messageBody, "UTF-8")}"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse(url)
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opening WhatsApp chat with $targetName."
        } catch (e: Exception) {
            "WhatsApp is not installed or an error occurred."
        }
    }

    // --- 🟢 3. READ LAST MESSAGE ---
    fun readLastSMS(): String {
        if (!hasPermission(Manifest.permission.READ_SMS)) return "I need permission to read SMS."

        return try {
            val cursor = context.contentResolver.query(
                Uri.parse("content://sms/inbox"),
                null, null, null, "date DESC LIMIT 1"
            )

            if (cursor != null && cursor.moveToFirst()) {
                val body = cursor.getString(cursor.getColumnIndexOrThrow("body"))
                val address = cursor.getString(cursor.getColumnIndexOrThrow("address")) // Sender Number
                cursor.close()
                "Last message from $address says: $body"
            } else {
                "No messages found."
            }
        } catch (e: Exception) {
            "Could not read messages."
        }
    }

    // --- 🟢 4. OPEN INSTAGRAM DM ---
    fun openInstagramDM(): String {
        return try {
            val uri = Uri.parse("https://instagram.com/direct/inbox")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.instagram.android")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opening Instagram Direct Messages."
        } catch (e: Exception) {
            // Fallback if App not found, open in browser
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://instagram.com/direct/inbox"))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            "Opening Instagram in Browser."
        }
    }

    // --- 🟢 5. OPEN WHATSAPP & VOICE TYPING ---
    fun openWhatsAppVoice(): String {
         return try {
            val intent = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                "Opening WhatsApp. Tap the mic to speak."
            } else {
                "WhatsApp not found."
            }
        } catch (e: Exception) {
            "Error opening WhatsApp."
        }
    }

    // --- 🔍 HELPER: Search Contact ---
    @SuppressLint("Range")
    private fun getContactNumber(name: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val resolver = context.contentResolver
        val cursor = resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$name%"),
            null
        )
        var number: String? = null
        if (cursor != null && cursor.moveToFirst()) {
            number = cursor.getString(cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER))
            cursor.close()
        }
        return number
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}
