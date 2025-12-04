package com.example.nova

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import java.util.Locale

class AppManager(private val context: Context) {

    fun launchApp(appName: String): String {
        val pm = context.packageManager
        // Get a list of all installed apps
        val packages = pm.getInstalledPackages(0)

        var bestMatch: String? = null
        var bestPackage: String? = null

        // Loop through all apps to find a match
        for (packageInfo in packages) {
            // Get the app name (Label)
            val label = pm.getApplicationLabel(packageInfo.applicationInfo).toString()
            val labelLower = label.toLowerCase(Locale.ROOT)
            val searchLower = appName.trim().toLowerCase(Locale.ROOT)

            // Check for exact match or close match
            if (labelLower == searchLower || labelLower.contains(searchLower)) {
                // If we find a match, check if it can actually be opened (has a launch intent)
                if (pm.getLaunchIntentForPackage(packageInfo.packageName) != null) {
                    bestMatch = label
                    bestPackage = packageInfo.packageName
                    break // Stop searching if we found a good match
                }
            }
        }

        return if (bestPackage != null) {
            try {
                val launchIntent = pm.getLaunchIntentForPackage(bestPackage)
                launchIntent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                "Opening $bestMatch."
            } catch (e: Exception) {
                "I found $bestMatch but couldn't open it."
            }
        } else {
            "I couldn't find an app named $appName."
        }
    }
}
