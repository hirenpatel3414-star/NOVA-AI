package com.example.nova

import android.content.Context
import android.content.Intent
import android.os.CountDownTimer
import android.provider.MediaStore
import android.widget.Toast

class CameraHelper(private val context: Context) {

    fun openCamera(isFront: Boolean?, timerSeconds: Int = 0) {
        if (timerSeconds > 0) {
            Toast.makeText(context, "Opening in $timerSeconds seconds...", Toast.LENGTH_SHORT).show()
            object : CountDownTimer((timerSeconds * 1000).toLong(), 1000) {
                override fun onTick(millisUntilFinished: Long) {}
                override fun onFinish() { launchCameraIntent(isFront) }
            }.start()
        } else {
            launchCameraIntent(isFront)
        }
    }

    private fun launchCameraIntent(isFront: Boolean?) {
        try {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            if (isFront != null) {
                val facing = if (isFront) 1 else 0
                intent.putExtra("android.intent.extras.CAMERA_FACING", facing)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Error opening camera.", Toast.LENGTH_SHORT).show()
        }
    }
}
