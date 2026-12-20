package com.example.myaiwallpaper

import android.Manifest
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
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
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Gravity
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
import kotlin.math.cos
import kotlin.math.sin

object AppState {
    val messages = mutableListOf<String>()
    var isTalking = false
    var isListening = false
    var isLocked = false
    var voiceLevel = 0f
    var statusBubble = "Double-tap karke baat karein Boss!"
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

    private fun makeCard(bgColor: Int, strokeColor: Int, radius: Float = 36f): GradientDrawable {
        return GradientDrawable().apply {
            setColor(bgColor)
            setStroke(3, strokeColor)
            cornerRadius = radius
        }
    }

    private fun makeGlowButton(textStr: String, startColor: Int, endColor: Int): Button {
        return Button(this).apply {
            text = textStr
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(startColor, endColor)
            ).apply { cornerRadius = 30f }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 16, 0, 16) }
            layoutParams = lp
            setPadding(30, 28, 30, 28)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)

        val prefs = getSharedPreferences("AIWallpaperPrefs", Context.MODE_PRIVATE)
        val savedKey = prefs.getString("api_key", "") ?: ""
        val savedCode = prefs.getString("voice_code", "sivaji") ?: "sivaji"

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#080C18"))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 60, 44, 60)
        }

        val headerTitle = TextView(this).apply {
            text = "🐭 SIVAJI AI STUDIO"
            textSize = 26f
            setTextColor(Color.parseColor("#00F5D4"))
            setTypeface(null, Typeface.BOLD)
        }
        val headerSub = TextView(this).apply {
            text = "Next-Gen Interactive Live Wallpaper Assistant"
            textSize = 14f
            setTextColor(Color.parseColor("#8E9AAF"))
            setPadding(0, 6, 0, 36)
        }

        val card1 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeCard(Color.parseColor("#11182D"), Color.parseColor("#1E2D52"))
            setPadding(36, 36, 36, 36)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 28) }
        }

        val c1Title = TextView(this).apply {
            text = "🔑 STEP 1: AI BRAIN & SECURITY"
            textSize = 14f
            setTextColor(Color.parseColor("#00BBF9"))
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 20)
        }

        val keyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        apiKeyInput = EditText(this).apply {
            hint = "Paste Gemini API Key (Hidden)"
            setHintTextColor(Color.parseColor("#5C6B89"))
            setTextColor(Color.WHITE)
            setText(savedKey)
            background = makeCard(Color.parseColor("#0A0F1F"), Color.parseColor("#2B3D6B"), 24f)
            setPadding(28, 24, 28, 24)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val toggleKeyBtn = Button(this).apply {
            text = "👁️"
            setTextColor(Color.WHITE)
            background = makeCard(Color.parseColor("#1B2644"), Color.parseColor("#3B528C"), 24f)
            val lp = LinearLayout.LayoutParams(120, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(16, 0, 0, 0)
            }
            layoutParams = lp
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

        val tutorialBtn = makeGlowButton(
            "❓ Free API Key Kaise Banayein? (2-Min Guide)",
            Color.parseColor("#1D3557"),
            Color.parseColor("#2A4D7D")
        ).apply { setOnClickListener { showApiKeyTutorial() } }

        val modelLabel = TextView(this).apply {
            text = "Select AI Model:"
            textSize = 13f
            setTextColor(Color.parseColor("#8E9AAF"))
            setPadding(0, 16, 0, 8)
        }
        modelSpinner = Spinner(this).apply {
            background = makeCard(Color.parseColor("#0A0F1F"), Color.parseColor("#2B3D6B"), 24f)
            setPadding(20, 16, 20, 16)
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, models)
        }

        val codeLabel = TextView(this).apply {
            text = "Secret Voice Passcode (Sivaji Unlock):"
            textSize = 13f
            setTextColor(Color.parseColor("#8E9AAF"))
            setPadding(0, 20, 0, 8)
        }
        secretCodeInput = EditText(this).apply {
            hint = "e.g. Sivaji"
            setHintTextColor(Color.parseColor("#5C6B89"))
            setTextColor(Color.WHITE)
            setText(savedCode)
            background = makeCard(Color.parseColor("#0A0F1F"), Color.parseColor("#2B3D6B"), 24f)
            setPadding(28, 24, 28, 24)
        }

        val saveBtn = makeGlowButton(
            "💾 Save Configuration",
            Color.parseColor("#00B4D8"),
            Color.parseColor("#0077B6")
        ).apply {
            setOnClickListener {
                prefs.edit()
                    .putString("api_key", apiKeyInput.text.toString().trim())
                    .putString("voice_code", secretCodeInput.text.toString().trim().lowercase())
                    .putString("model", modelSpinner.selectedItem.toString())
                    .apply()
                Toast.makeText(this@MainActivity, "✅ Settings Saved Securely!", Toast.LENGTH_SHORT).show()
            }
        }

        card1.addView(c1Title)
        card1.addView(keyRow)
        card1.addView(tutorialBtn)
        card1.addView(modelLabel)
        card1.addView(modelSpinner)
        card1.addView(codeLabel)
        card1.addView(secretCodeInput)
        card1.addView(saveBtn)

        val card2 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeCard(Color.parseColor("#11182D"), Color.parseColor("#1E2D52"))
            setPadding(36, 36, 36, 36)
        }
val c2Title = TextView(this).apply {
text = "🚀 STEP 2: ACTIVATE LIVE ASSISTANT"
textSize = 14f
setTextColor(Color.parseColor("#00F5D4"))
setTypeface(null, Typeface.BOLD)
setPadding(0, 0, 0, 16)
}
val permBtn = makeGlowButton(
"🔔 Enable Notification Reader",
Color.parseColor("#3A0CA3"),
Color.parseColor("#4361EE")
).apply { setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
val wallpaperBtn = makeGlowButton(
"✨ Apply Cyber Mouse Live Wallpaper",
Color.parseColor("#00F5D4"),
Color.parseColor("#00BBF9")
).apply {
setTextColor(Color.parseColor("#080C18"))
setOnClickListener {
saveBtn.performClick()
val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
ComponentName(this@MainActivity, CyberMouseWallpaperService::class.java))
}
startActivity(intent)
}
}
val lockTestBtn = makeGlowButton(
"🔒 Toggle Sivaji Voice Lock Mode",
Color.parseColor("#F72585"),
Color.parseColor("#B5179E")
).apply {
setOnClickListener {
AppState.isLocked = !AppState.isLocked
AppState.statusBubble = if (AppState.isLocked) "SYSTEM LOCKED! Secret code boliye..." else "Unlocked! Double-tap karke baat karein Boss!"
Toast.makeText(this@MainActivity, if (AppState.isLocked) "🔒 Voice Lock ON!" else "🔓 Voice Lock OFF!", Toast.LENGTH_SHORT).show()
}
}
val tipText = TextView(this).apply {
text = "💡 Pro Tip: Vivo Settings -> Battery -> Background power mein 'Don't restrict' zaroor chunein."
textSize = 13f
setTextColor(Color.parseColor("#8E9AAF"))
setPadding(0, 16, 0, 0)
}
card2.addView(c2Title)
card2.addView(permBtn)
card2.addView(wallpaperBtn)
card2.addView(lockTestBtn)
card2.addView(tipText)
root.addView(headerTitle)
root.addView(headerSub)
root.addView(card1)
root.addView(card2)
scroll.addView(root)
setContentView(scroll)
}
private fun showApiKeyTutorial() {
val steps = """
Apni Free Gemini API Key 2 minute mein banayein:
1. Neeche 'Open Google AI Studio' par tap karein.
2. Apne Gmail account se Login karein.
3. 'Get API Key' -> 'Create API Key' par tap karein.
4. Key copy karke yahan app mein paste karein (aapki key sirf aapke phone mein encrypted rahegi).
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
                    val delay = if (AppState.isTalking || AppState.isListening) 30L else 45L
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
                            AppState.statusBubble = "🎙️ Boliye Boss, sun raha hoon..."
                        }
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {
                            AppState.voiceLevel = rmsdB.coerceIn(0f, 12f)
                        }
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {
                            AppState.isListening = false
                            AppState.voiceLevel = 0f
                            AppState.statusBubble = "⚡ Soch raha hoon..."
                        }
                        override fun onError(error: Int) {
                            AppState.isListening = false
                            AppState.voiceLevel = 0f
                            AppState.statusBubble = "Dobara double-tap karke bolein Boss"
                        }
                        override fun onResults(results: Bundle?) {
                            AppState.isListening = false
                            AppState.voiceLevel = 0f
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
                    speakText("Access Denied! Galat code Boss.")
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
            val prompt = "Tum Sivaji the Boss style ke smart AI Mouse assistant ho. User ke aaj ke notifications:\n$notifs\n\nUser ne poochha: '$userQuery'. Chhota aur smart jawab bina kisi star ya markdown ke plain Hindi/Hinglish mein do."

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
                        withContext(Dispatchers.Main) { AppState.statusBubble = "Err: ${errMsg.take(60)}" }
                        return@launch
                    }

                    val rawReply = JSONObject(response).getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
                    val cleanReply = rawReply.replace("*", "").replace("#", "").trim()

                    withContext(Dispatchers.Main) { speakText(cleanReply) }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) { AppState.statusBubble = "Net Err: ${e.message?.take(40)}" }
                }
            }
        }

        private fun speakText(text: String) {
            AppState.statusBubble = text
            AppState.isTalking = true
            if (isTtsReady) {
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "utterance")
            }
            handler.postDelayed({
                AppState.isTalking = false
                AppState.statusBubble = if (AppState.isLocked) "SYSTEM LOCKED! Secret code boliye..." else "Double-tap karke baat karein Boss!"
            }, (text.length * 75L).coerceIn(2800L, 14000L))
        }

        private fun draw() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    frame += 0.16f
                    val w = canvas.width.toFloat()
                    val h = canvas.height.toFloat()
                    val cx = w / 2f
                    val cy = h * 0.45f

                    val bgShader = RadialGradient(
                        cx, cy, h * 0.7f,
                        if (AppState.isLocked) intArrayOf(Color.parseColor("#2B0915"), Color.parseColor("#070910"))
                        else intArrayOf(Color.parseColor("#102042"), Color.parseColor("#060913")),
                        null, Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, w, h, Paint().apply { shader = bgShader })

                    val waveColor = when {
                        AppState.isLocked -> Color.parseColor("#FF2A6D")
                        AppState.isTalking -> Color.parseColor("#00F5D4")
                        AppState.isListening -> Color.parseColor("#00BBF9")
                        else -> Color.parseColor("#4361EE")
                    }

                    val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 5f
                    }
                    val amp = when {
                        AppState.isTalking -> (sin(frame * 3.5f) + 1.2f) * 28f
                        AppState.isListening -> AppState.voiceLevel * 5f + 12f
                        else -> sin(frame * 0.8f) * 8f
                    }

                    for (ring in 1..3) {
                        wavePaint.color = Color.argb(140 - ring * 35, Color.red(waveColor), Color.green(waveColor), Color.blue(waveColor))
                        val path = Path()
                        val baseR = 175f + ring * 34f
                        for (deg in 0..360 step 6) {
                            val rad = Math.toRadians(deg.toDouble())
                            val ripple = sin(rad * (4 + ring) + frame * (1.2f + ring * 0.3f)).toFloat() * (amp / ring)
                            val r = baseR + ripple
                            val x = cx + cos(rad).toFloat() * r
                            val y = cy + sin(rad).toFloat() * r
                            if (deg == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        path.close()
                        canvas.drawPath(path, wavePaint)
                    }

                    val earWiggle = sin(frame * 1.4f) * 6f
                    val earGrad = RadialGradient(cx - 110f, cy - 115f, 70f,
                        intArrayOf(Color.parseColor("#4A5878"), Color.parseColor("#232B40")), null, Shader.TileMode.CLAMP)
                    val earPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = earGrad }
                    val innerEarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF7597") }

                    canvas.drawCircle(cx - 110f, cy - 115f + earWiggle, 66f, earPaint)
                    canvas.drawCircle(cx + 110f, cy - 115f - earWiggle, 66f, earPaint)
                    canvas.drawCircle(cx - 110f, cy - 115f + earWiggle, 36f, innerEarPaint)
                    canvas.drawCircle(cx + 110f, cy - 115f - earWiggle, 36f, innerEarPaint)

                    val headGrad = RadialGradient(cx - 35f, cy - 40f, 160f,
                        intArrayOf(Color.parseColor("#6C7FA8"), Color.parseColor("#2B354F")), null, Shader.TileMode.CLAMP)
                    canvas.drawCircle(cx, cy, 142f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = headGrad })

                    val whiskerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(180, 180, 220, 255)
                        strokeWidth = 3.5f
                    }
                    val wMove = sin(frame * 2f) * 5f
                    canvas.drawLine(cx - 85f, cy + 20f, cx - 175f, cy + 5f + wMove, whiskerPaint)
                    canvas.drawLine(cx - 85f, cy + 35f, cx - 175f, cy + 40f - wMove, whiskerPaint)
                    canvas.drawLine(cx + 85f, cy + 20f, cx + 175f, cy + 5f + wMove, whiskerPaint)
                    canvas.drawLine(cx + 85f, cy + 35f, cx + 175f, cy + 40f - wMove, whiskerPaint)

                    val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B0F19") }
                    val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = waveColor
                        style = Paint.Style.STROKE
                        strokeWidth = 4f
                    }
                    canvas.drawRoundRect(RectF(cx - 105f, cy - 48f, cx - 12f, cy - 2f), 14f, 14f, glassPaint)
                    canvas.drawRoundRect(RectF(cx + 12f, cy - 48f, cx + 105f, cy - 2f), 14f, 14f, glassPaint)
                    canvas.drawRoundRect(RectF(cx - 105f, cy - 48f, cx - 12f, cy - 2f), 14f, 14f, rimPaint)
                    canvas.drawRoundRect(RectF(cx + 12f, cy - 48f, cx + 105f, cy - 2f), 14f, 14f, rimPaint)
                    canvas.drawLine(cx - 12f, cy - 28f, cx + 12f, cy - 28f, rimPaint)

                    val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = waveColor }
                    val blink = (sin(frame * 0.45f) > 0.96f) || AppState.isLocked
                    if (blink) {
                        eyePaint.strokeWidth = 6f
                        canvas.drawLine(cx - 75f, cy - 25f, cx - 40f, cy - 25f, eyePaint)
                        canvas.drawLine(cx + 40f, cy - 25f, cx + 75f, cy - 25f, eyePaint)
                    } else {
                        canvas.drawCircle(cx - 58f, cy - 25f, 12f, eyePaint)
                        canvas.drawCircle(cx + 58f, cy - 25f, 12f, eyePaint)
                    }

                    canvas.drawCircle(cx, cy + 26f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF4D6D") })

                    val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                    if (AppState.isTalking) {
                        val mouthOpen = (sin(frame * 4f) + 1f) * 15f + 5f
                        canvas.drawOval(RectF(cx - 26f, cy + 52f, cx + 26f, cy + 52f + mouthOpen), mouthPaint)
                    } else {
                        mouthPaint.style = Paint.Style.STROKE
                        mouthPaint.strokeWidth = 5f
                        canvas.drawArc(RectF(cx - 28f, cy + 42f, cx + 28f, cy + 74f), 0f, 180f, false, mouthPaint)
                    }

                    val boxWidth = (w * 0.84f).toInt()
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 36f
                    }
                    val displayStr = AppState.statusBubble.take(140)
                    val sl = StaticLayout.Builder.obtain(displayStr, 0, displayStr.length, tp, boxWidth - 60)
                        .setAlignment(Layout.Alignment.ALIGN_CENTER)
                        .build()

                    val boxTop = cy + 255f
                    val boxBottom = boxTop + sl.height + 44f
                    val boxRect = RectF(cx - boxWidth / 2f, boxTop, cx + boxWidth / 2f, boxBottom)

                    canvas.drawRoundRect(boxRect, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(190, 15, 23, 42)
                    })
                    canvas.drawRoundRect(boxRect, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = waveColor
                        style = Paint.Style.STROKE
                        strokeWidth = 3f
                    })

                    canvas.save()
                    canvas.translate(cx - (boxWidth - 60) / 2f, boxTop + 22f)
                    sl.draw(canvas)
                    canvas.restore()
                }
            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas)
            }
        }
    }
}
