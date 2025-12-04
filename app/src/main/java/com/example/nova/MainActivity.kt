package com.example.nova

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import ai.picovoice.porcupine.PorcupineManager
import ai.picovoice.porcupine.PorcupineException
import java.util.Locale

class MainActivity : AppCompatActivity(), RecognitionListener, TextToSpeech.OnInitListener {

    private var porcupineManager: PorcupineManager? = null
    private lateinit var speechRecognizer: SpeechRecognizer
    private lateinit var tts: TextToSpeech
    private lateinit var statusText: TextView
    private lateinit var commandProcessor: CommandProcessor

    // TODO: PASTE YOUR ACCESS KEY HERE
    private val accessKey = "u2ZBkyWqiD/tdovGkH20/oMwlu02YnQZJQO5/pqIB8CZh835IpbKTg=="
    private val assetKeywordFilename = "HELLO-NOVA_en_android_v3_0_0.ppn"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.text_view_id)

        // 1. Initialize Brain
        commandProcessor = CommandProcessor(this)

        // 2. Initialize TTS
        tts = TextToSpeech(this, this)

        // 3. Initialize Speech Recognizer
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer.setRecognitionListener(this)

        // 4. Initialize Wake Word
        initPorcupine()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.e("TTS", "Language not supported")
            } else {
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        runOnUiThread { startWakeWordListening() }
                    }
                    override fun onError(utteranceId: String?) {}
                })
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        porcupineManager?.delete()
        speechRecognizer.destroy()
        tts.stop()
        tts.shutdown()
    }

    private fun initPorcupine() {
        try {
            val keywordPath = copyAssetToInternalStorage(assetKeywordFilename)
            porcupineManager = PorcupineManager.Builder()
                .setAccessKey(accessKey)
                .setKeywordPath(keywordPath)
                .setSensitivity(0.7f)
                .build(applicationContext) { keywordIndex ->
                    runOnUiThread {
                        statusText.text = "Detected 'Nova'!"
                        Toast.makeText(this, "Listening...", Toast.LENGTH_SHORT).show()
                        stopWakeWordListening()
                        startCommandListening()
                    }
                }
            checkPermissionsAndStart()
        } catch (e: PorcupineException) {
            statusText.text = "Error: ${e.message}"
        }
    }

    private fun startWakeWordListening() {
        try { porcupineManager?.start(); statusText.text = "Waiting for 'Nova'..." } catch (e: Exception) {}
    }

    private fun stopWakeWordListening() {
        try { porcupineManager?.stop() } catch (e: Exception) {}
    }

    private fun copyAssetToInternalStorage(assetFilename: String): String {
        val targetFile = getFileStreamPath(assetFilename)
        if (!targetFile.exists()) {
            try {
                assets.open(assetFilename).use { inputStream ->
                    openFileOutput(assetFilename, MODE_PRIVATE).use { outputStream -> inputStream.copyTo(outputStream) }
                }
            } catch (e: Exception) { statusText.text = "Error copying asset file" }
        }
        return targetFile.absolutePath
    }

    private fun startCommandListening() {
        statusText.text = "Listening..."
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        speechRecognizer.startListening(intent)
    }

    override fun onResults(results: Bundle) {
        val matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        if (!matches.isNullOrEmpty()) {
            val userCommand = matches[0]
            statusText.text = "Processing: $userCommand"
            val responseText = commandProcessor.execute(userCommand)
            statusText.text = responseText
            speak(responseText)
        } else {
            speak("I didn't catch that.")
        }
    }

    override fun onError(error: Int) {
        statusText.text = "Error code: $error"
        startWakeWordListening()
    }

    // Unused
    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}

    private fun speak(text: String) {
        val params = Bundle()
        params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "NovaSpeakId")
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "NovaSpeakId")
    }

    private fun checkPermissionsAndStart() {
        val requiredPermissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.CAMERA,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS
        )
        val missingPermissions = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missingPermissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missingPermissions.toTypedArray(), 1234)
        } else {
            startWakeWordListening()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1234) startWakeWordListening()
    }
}
