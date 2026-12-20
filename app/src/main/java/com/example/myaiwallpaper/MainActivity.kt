package com.example.myaiwallpaper

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*

object NotificationStore {
    val messages = mutableListOf<String>()
}

class NotificationReaderService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val allowed = mapOf(
            "com.whatsapp" to "WhatsApp",
            "com.google.android.gm" to "Gmail",
            "com.google.android.youtube" to "YouTube"
        )
        if (pkg in allowed) {
            val extras = sbn.notification.extras
            val title = extras.getString("android.title") ?: "Unknown"
            val text = extras.getCharSequence("android.text")?.toString() ?: ""
            if (text.isNotBlank()) {
                val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                val entry = "[$time - ${allowed[pkg]}] $title: $text"
                NotificationStore.messages.add(entry)
                if (NotificationStore.messages.size > 30) NotificationStore.messages.removeAt(0)
            }
        }
    }
}

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private lateinit var apiKeyInput: EditText
    private lateinit var modelSpinner: Spinner
    private lateinit var statusText: TextView

    private val models = arrayOf(
        "gemini-3.5-flash-lite",
        "gemini-3-flash",
        "gemini-3.1-flash-lite",
        "gemini-4-hydrogen"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        tts = TextToSpeech(this, this)

        val prefs = getSharedPreferences("AIWallpaperPrefs", Context.MODE_PRIVATE)
        val savedKey = prefs.getString("api_key", "") ?: ""

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        apiKeyInput = EditText(this).apply {
            hint = "Yahan apni Gemini API Key paste karein"
            setText(savedKey)
        }

        modelSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, models)
        }

        val permBtn = Button(this).apply {
            text = "1. Notification Permission On Karein"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        val talkBtn = Button(this).apply {
            text = "2. Mic Dabayein aur Poochein (Aaj kya message aaya?)"
            setOnClickListener {
                prefs.edit().putString("api_key", apiKeyInput.text.toString().trim()).apply()
                startVoiceInput()
            }
        }
        statusText = TextView(this).apply {
            text = "Taiyar! Model chunein aur Mic dabakar poochein."
            textSize = 16f
            setPadding(0, 30, 0, 0)
        }

        layout.addView(apiKeyInput)
        layout.addView(modelSpinner)
        layout.addView(permBtn)
        layout.addView(talkBtn)
        layout.addView(statusText)
        setContentView(layout)
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        }
        startActivityForResult(intent, 100)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.get(0) ?: return
            statusText.text = "Aapne poochha: $spoken\nSoch raha hoon..."
            askGemini(spoken)
        }
    }

    private fun askGemini(userQuery: String) {
        val apiKey = apiKeyInput.text.toString().trim()
        val selectedModel = modelSpinner.selectedItem.toString()

        if (apiKey.isEmpty()) {
            statusText.text = "Pehle upar Gemini API Key daalein!"
            return
        }
        val notifs = if (NotificationStore.messages.isEmpty()) "Abhi tak koi naya notification nahi aaya hai."
                     else NotificationStore.messages.joinToString("\n")

        val prompt = "Tum ek friendly AI assistant ho. User ke aaj ke notifications yeh hain:\n$notifs\n\nUser ka sawaal: '$userQuery'. Chhota aur natural jawab Hindi/Hinglish mein do."

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val scheme = "https" + "://"
                val host = "generativelanguage" + ".googleapis.com"
                val path = "/v1beta/models/$selectedModel:generateContent?key=$apiKey"
                val url = URL(scheme + host + path)

                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                }
                val body = JSONObject().put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                ))
                conn.outputStream.write(body.toString().toByteArray())

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = stream.bufferedReader().readText()

                if (code !in 200..299) {
                    val errMsg = JSONObject(response).optJSONObject("error")?.optString("message") ?: response
                    withContext(Dispatchers.Main) { statusText.text = "API Error ($code): $errMsg" }
                    return@launch
                }

                val reply = JSONObject(response).getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")

                withContext(Dispatchers.Main) {
                    statusText.text = reply
                    tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, null)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { statusText.text = "Error: ${e.message}" }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts.language = Locale("hi", "IN")
    }
}
