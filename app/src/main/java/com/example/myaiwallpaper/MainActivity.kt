package com.example.myaiwallpaper

import android.Manifest
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.service.wallpaper.WallpaperService
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.MotionEvent
import android.view.SurfaceHolder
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
import kotlin.math.sin

object AppState {
    val messages = mutableListOf<String>()
    var isTalking = false
    var isListening = false
    var isLocked = false
    var statusBubble = "Double-tap karke baat karein!"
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
                AppState.messages.add(entry)
                if (AppState.messages.size > 30) AppState.messages.removeAt(0)
            }
        }
    }
}

class MainActivity : AppCompatActivity() {
    private lateinit var apiKeyInput: EditText
    private lateinit var secretCodeInput: EditText
    private lateinit var modelSpinner: Spinner
    private var isKeyVisible = false

    private val models = arrayOf(
        "gemini-3.5-flash-lite",
        "gemini-3-flash",
        "gemini-3.1-flash-lite",
        "gemini-4-hydrogen"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)

        val prefs = getSharedPreferences("AIWallpaperPrefs", Context.MODE_PRIVATE)
        val savedKey = prefs.getString("api_key", "") ?: ""
        val savedCode = prefs.getString("voice_code", "sivaji") ?: "sivaji"

        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        val title = TextView(this).apply {
            text = "🐭 Sivaji AI Mouse Wallpaper"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 20)
        }

        val keyRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        apiKeyInput = EditText(this).apply {
            hint = "Gemini API Key (Hidden)"
            setText(savedKey)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val toggleKeyBtn = Button(this).apply {
            text = "👁️"
            setOnClickListener {
                isKeyVisible = !isKeyVisible
                apiKeyInput.inputType = if (isKeyVisible)
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                else
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                apiKeyInput.setSelection(apiKeyInput.text.length)
            }
        }
        keyRow.addView(apiKeyInput)
        keyRow.addView(toggleKeyBtn)

        val tutorialBtn = Button(this).apply {
            text = "❓ API Key Kaise Banayein? (2-Min Guide)"
            setOnClickListener { showApiKeyTutorial() }
        }

        modelSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, models)
        }

        secretCodeInput = EditText(this).apply {
            hint = "Secret Voice Unlock Code (e.g. Sivaji)"
            setText(savedCode)
        }

        val saveBtn = Button(this).apply {
            text = "💾 Settings Save Karein"
            setOnClickListener {
                prefs.edit()
                    .putString("api_key", apiKeyInput.text.toString().trim())
                    .putString("voice_code", secretCodeInput.text.toString().trim().lowercase())
                    .putString("model", modelSpinner.selectedItem.toString())
                    .apply()
                Toast.makeText(this@MainActivity, "Settings Safe & Saved!", Toast.LENGTH_SHORT).show()
            }
        }

        val permBtn = Button(this).apply {
            text = "1. Notification Permission On Karein"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }

        val wallpaperBtn = Button(this).apply {
            text = "2. Set as Live Wallpaper (Home Screen)"
            setOnClickListener {
                saveBtn.performClick()
                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                    putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        ComponentName(this@MainActivity, CyberMouseWallpaperService::class.java))
                }
                startActivity(intent)
            }
        }

        val lockTestBtn = Button(this).apply {
            text = "🔒 Sivaji Voice Lock Mode On/Off Karein"
            setOnClickListener {
                AppState.isLocked = !AppState.isLocked
                AppState.statusBubble = if (AppState.isLocked) "LOCKED! Code boliye..." else "Unlocked! Double-tap karein"
                Toast.makeText(this@MainActivity, if (AppState.isLocked) "Voice Lock ON!" else "Voice Lock OFF!", Toast.LENGTH_SHORT).show()
            }
        }

        val tipText = TextView(this).apply {
            text = "Vivo Tip: Battery -> Background power mein 'Don't restrict' par rakhein."
            textSize = 14f
            setPadding(0, 25, 0, 0)
        }

        layout.addView(title)
        layout.addView(keyRow)
        layout.addView(tutorialBtn)
        layout.addView(modelSpinner)
        layout.addView(secretCodeInput)
        layout.addView(saveBtn)
        layout.addView(permBtn)
        layout.addView(wallpaperBtn)
        layout.addView(lockTestBtn)
        layout.addView(tipText)
        scroll.addView(layout)
        setContentView(scroll)
    }

    private fun showApiKeyTutorial() {
        val steps = """
            Apni Free Gemini API Key 2 minute mein banayein:
            1. Neeche 'Open Google AI Studio' par tap karein.
            2. Gmail se Login karein aur 'Create API Key' dabayein.
            3. Key copy karke yahan app mein paste karein.
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("Free API Key Kaise Banayein?")
            .setMessage(steps)
            .setPositiveButton("Open Google AI Studio") { _, _ ->
                val host = "aistudio" + ".google.com"
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://$host")))
            }
            .setNegativeButton("Band Karein", null)
            .show()
    }
}

class VoiceSpeechActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finish()
    }
}
class CyberMouseWallpaperService : WallpaperService(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private var isTtsReady = false

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale("hi", "IN")
            isTtsReady = true
        }
    }

    override fun onDestroy() {
        tts.shutdown()
        super.onDestroy()
    }

    override fun onCreateEngine(): Engine = MouseEngine()

    inner class MouseEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var frame = 0f
        private var lastTapTime = 0L
        private var speechRecognizer: SpeechRecognizer? = null

        private val drawRunner = object : Runnable {
            override fun run() {
                draw()
                if (visible) {
                    val delay = if (AppState.isTalking || AppState.isListening) 33L else 50L
                    handler.postDelayed(this, delay)
                }
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) handler.post(drawRunner)
            else handler.removeCallbacks(drawRunner)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder?) {
            super.onSurfaceDestroyed(holder)
            visible = false
            handler.removeCallbacks(drawRunner)
            speechRecognizer?.destroy()
        }

        override fun onTouchEvent(event: MotionEvent?) {
            if (event?.action == MotionEvent.ACTION_DOWN) {
                val now = System.currentTimeMillis()
                if (now - lastTapTime < 400) {
                    startDirectListening()
                }
                lastTapTime = now
            }
        }

        private fun startDirectListening() {
            handler.post {
                try {
                    speechRecognizer?.destroy()
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this@CyberMouseWallpaperService)
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    }
                    speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            AppState.isListening = true
                            AppState.statusBubble = "Boliye Boss, sun raha hoon..."
                        }
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {
                            AppState.isListening = false
                            AppState.statusBubble = "Soch raha hoon..."
                        }
                        override fun onError(error: Int) {
                            AppState.isListening = false
                            AppState.statusBubble = "Dobara double-tap karke bolein"
                        }
                        override fun onResults(results: Bundle?) {
                            AppState.isListening = false
                            val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.get(0) ?: ""
                            if (spoken.isNotBlank()) handleSpokenText(spoken)
                        }
                        override fun onPartialResults(partialResults: Bundle?) {}
                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                    speechRecognizer?.startListening(intent)
                } catch (e: Exception) {
                    AppState.statusBubble = "Mic error: ${e.message}"
                }
            }
        }

        private fun handleSpokenText(spoken: String) {
            val prefs = getSharedPreferences("AIWallpaperPrefs", Context.MODE_PRIVATE)
            val secretCode = prefs.getString("voice_code", "sivaji") ?: "sivaji"

            if (AppState.isLocked) {
                if (spoken.lowercase().contains(secretCode)) {
                    AppState.isLocked = false
                    speakText("Welcome Boss! System unlocked.")
                } else {
                    speakText("Galat code! Dobara try karein.")
                }
                return
            }
            askGemini(spoken, prefs)
        }

        private fun askGemini(userQuery: String, prefs: android.content.SharedPreferences) {
            val apiKey = prefs.getString("api_key", "") ?: ""
            val model = prefs.getString("model", "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite"

            if (apiKey.isEmpty()) {
                speakText("Pehle app khol kar API key save karein Boss!")
                return
            }

            val notifs = if (AppState.messages.isEmpty()) "Abhi tak koi naya notification nahi aaya hai."
                         else AppState.messages.joinToString("\n")
            val prompt = "Tum Sivaji the Boss style ke smart AI Mouse assistant ho. User ke aaj ke notifications:\n$notifs\n\nUser ne poochha: '$userQuery'. Chhota aur smart jawab Hindi/Hinglish mein do."

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val scheme = "https" + "://"
                    val host = "generativelanguage" + ".googleapis.com"
                    val path = "/v1beta/models/$model:generateContent?key=$apiKey"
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
                        val errMsg = JSONObject(response).optJSONObject("error")?.optString("message") ?: "Code $code"
                        withContext(Dispatchers.Main) { AppState.statusBubble = "Err: ${errMsg.take(38)}" }
                        return@launch
                    }

                    val reply = JSONObject(response).getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")

                    withContext(Dispatchers.Main) { speakText(reply) }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) { AppState.statusBubble = "Net Err: ${e.message?.take(30)}" }
                }
            }
        }

        private fun speakText(text: String) {
            AppState.statusBubble = text.take(42) + if (text.length > 42) "..." else ""
            AppState.isTalking = true
            if (isTtsReady) {
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "utterance")
            }
            handler.postDelayed({
                AppState.isTalking = false
                AppState.statusBubble = if (AppState.isLocked) "LOCKED! Code boliye..." else "Double-tap karke baat karein!"
            }, (text.length * 75L).coerceIn(2500L, 12000L))
        }

        private fun draw() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    frame += 0.15f
                    val w = canvas.width.toFloat()
                    val h = canvas.height.toFloat()
                    val cx = w / 2f
                    val cy = h / 2f

                    canvas.drawColor(if (AppState.isLocked) Color.rgb(25, 10, 15) else Color.rgb(12, 18, 32))

                    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = when {
                            AppState.isLocked -> Color.argb(60, 255, 50, 80)
                            AppState.isTalking -> Color.argb(80, 0, 255, 180)
                            AppState.isListening -> Color.argb(80, 0, 180, 255)
                            else -> Color.argb(40, 100, 150, 255)
                        }
                    }
                    val breathe = sin(frame) * 12f
                    canvas.drawCircle(cx, cy, 240f + breathe, glowPaint)

                    val earPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(70, 80, 105) }
                    val innerEarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 130, 160) }
                    val earWiggle = sin(frame * 1.5f) * 6f
                    canvas.drawCircle(cx - 110f, cy - 110f + earWiggle, 65f, earPaint)
                    canvas.drawCircle(cx + 110f, cy - 110f - earWiggle, 65f, earPaint)
                    canvas.drawCircle(cx - 110f, cy - 110f + earWiggle, 38f, innerEarPaint)
                    canvas.drawCircle(cx + 110f, cy - 110f - earWiggle, 38f, innerEarPaint)
val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(95, 108, 138) }
canvas.drawCircle(cx, cy, 140f, headPaint)
val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
color = if (AppState.isLocked) Color.RED else Color.CYAN
}
val blink = (sin(frame * 0.4f) > 0.96f) || AppState.isLocked
if (blink) {
eyePaint.strokeWidth = 8f
canvas.drawLine(cx - 65f, cy - 20f, cx - 25f, cy - 20f, eyePaint)
canvas.drawLine(cx + 25f, cy - 20f, cx + 65f, cy - 20f, eyePaint)
} else {
canvas.drawCircle(cx - 45f, cy - 20f, 18f, eyePaint)
canvas.drawCircle(cx + 45f, cy - 20f, 18f, eyePaint)
}
val nosePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 100, 130) }
canvas.drawCircle(cx, cy + 25f, 14f, nosePaint)
val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
if (AppState.isTalking) {
val mouthOpen = (sin(frame * 4f) + 1f) * 14f + 4f
canvas.drawOval(RectF(cx - 25f, cy + 50f, cx + 25f, cy + 50f + mouthOpen), mouthPaint)
} else {
mouthPaint.style = Paint.Style.STROKE
mouthPaint.strokeWidth = 6f
canvas.drawArc(RectF(cx - 30f, cy + 40f, cx + 30f, cy + 75f), 0f, 180f, false, mouthPaint)
}
val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
color = Color.WHITE
textSize = 38f
textAlign = Paint.Align.CENTER
}
canvas.drawText(AppState.statusBubble, cx, cy + 240f, textPaint)
}
} finally {
if (canvas != null) holder.unlockCanvasAndPost(canvas)
}
}
}
}

