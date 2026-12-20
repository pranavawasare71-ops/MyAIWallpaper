package com.example.myaiwallpaper

import android.Manifest
import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.hardware.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.service.notification.*
import android.service.wallpaper.WallpaperService
import android.speech.*
import android.speech.tts.TextToSpeech
import android.text.*
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.*
import org.json.*
import java.net.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

data class CharItem(val id: Int, val name: String, val tier: String, val resName: String, val accent: String)

object AppState {
    val messages = mutableListOf<String>()
    var isTalking = false
    var isListening = false
    var isLocked = false
    var voiceLevel = 0f
    var tiltX = 0f
    var tiltY = 0f
    var statusBubble = "Double-tap karke baat karein Boss!"

    val catalog = listOf(
        CharItem(1, "🐭 Cyber Mouse (Sivaji)", "FREE", "builtin_mouse", "#00F5D4"),
        CharItem(2, "🔮 Astral AI Core", "FREE", "builtin_orb", "#00BBF9"),
        CharItem(3, "🐶 Puppy-Ear Boy", "AD_24H", "char_3", "#FF9F1C"),
        CharItem(4, "🦁 Lioness Warrior", "AD_24H", "char_4", "#F77F00"),
        CharItem(5, "🐉 Skull Dragon", "AD_24H", "char_5", "#E63946"),
        CharItem(6, "🐋 Cosmic Whale", "AD_24H", "char_6", "#4CC9F0"),
        CharItem(7, "🌹 Dark Rose Anime", "AD_24H", "char_7", "#FF0A54"),
        CharItem(8, "⏳ Chrono Mage Bot", "VIP", "char_8", "#FFD166"),
        CharItem(9, "❄️ Frost Ice Queen", "VIP", "char_9", "#90E0EF"),
        CharItem(10, "🔥 Red Cyber Assassin", "VIP", "char_10", "#FF4D6D")
    )
}

class NotificationReaderService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val allowed = mapOf("com.whatsapp" to "WhatsApp", "com.google.android.gm" to "Gmail", "com.google.android.youtube" to "YouTube")
        if (pkg in allowed) {
            val ex = sbn.notification.extras
            val title = ex.getString("android.title") ?: "Unknown"
            val text = ex.getCharSequence("android.text")?.toString() ?: ""
            if (text.isNotBlank()) {
                val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                AppState.messages.add("[$time - ${allowed[pkg]}] $title: $text")
                if (AppState.messages.size > 30) AppState.messages.removeAt(0)
            }
        }
    }
}

class MainActivity : AppCompatActivity() {
    private val models = arrayOf("gemini-3.5-flash-lite", "gemini-3-flash", "gemini-3.1-flash-lite", "gemini-4-hydrogen")
    private var showKey = false
    private lateinit var storeBox: LinearLayout

    private fun card(bg: String, st: String, r: Float = 30f) = GradientDrawable().apply {
        setColor(Color.parseColor(bg)); setStroke(3, Color.parseColor(st)); cornerRadius = r
    }

    private fun btn(t: String, c1: String, c2: String, txtCol: Int = Color.WHITE) = Button(this).apply {
        text = t; setTextColor(txtCol); textSize = 13.5f; setTypeface(null, Typeface.BOLD); isAllCaps = false
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor(c1), Color.parseColor(c2))).apply { cornerRadius = 26f }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 10, 0, 10) }
        setPadding(22, 20, 22, 20)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        val prefs = getSharedPreferences("AIWallpaperPrefs", Context.MODE_PRIVATE)

        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#080C18")) }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(38, 48, 38, 48) }

        root.addView(TextView(this).apply { text = "🐭 SIVAJI AI STUDIO PRO"; textSize = 23f; setTextColor(Color.parseColor("#00F5D4")); setTypeface(null, Typeface.BOLD) })
        root.addView(TextView(this).apply { text = "2.5D Voice Assistant & Character Store"; textSize = 13f; setTextColor(Color.parseColor("#8E9AAF")); setPadding(0, 4, 0, 24) })

        val c1 = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = card("#11182D", "#1E2D52"); setPadding(28, 28, 28, 28) }
        val keyRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val keyIn = EditText(this).apply {
            hint = "Gemini API Key (Hidden)"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE)
            setText(prefs.getString("api_key", "")); background = card("#0A0F1F", "#2B3D6B", 18f); setPadding(22, 18, 22, 18)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val eyeBtn = Button(this).apply {
            text = "👁️"; background = card("#1B2644", "#3B528C", 18f)
            layoutParams = LinearLayout.LayoutParams(105, -2).apply { setMargins(10, 0, 0, 0) }
            setOnClickListener {
                showKey = !showKey
                keyIn.inputType = if (showKey) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                keyIn.setSelection(keyIn.text.length)
            }
        }
        keyRow.addView(keyIn); keyRow.addView(eyeBtn); c1.addView(keyRow)

        c1.addView(btn("❓ Free API Key Kaise Banayein? (Guide)", "#1D3557", "#2A4D7D").apply {
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity).setTitle("2-Min API Key Guide")
                    .setMessage("1. 'Open AI Studio' dabayein.\n2. Gmail se Login karein.\n3. 'Create API Key' copy karke yahan paste karein.")
                    .setPositiveButton("Open AI Studio") { _, _ -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://" + "aistudio" + ".google.com"))) }
                    .setNegativeButton("Close", null).show()
            }
        })

        val spin = Spinner(this).apply {
            background = card("#0A0F1F", "#2B3D6B", 18f); setPadding(16, 12, 16, 12)
            adapter = object : ArrayAdapter<String>(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, models) {
                override fun getView(pos: Int, cv: View?, p: ViewGroup): View = (super.getView(pos, cv, p) as TextView).apply { setTextColor(Color.WHITE) }
                override fun getDropDownView(pos: Int, cv: View?, p: ViewGroup): View = (super.getDropDownView(pos, cv, p) as TextView).apply { setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#11182D")) }
            }
        }
        val codeIn = EditText(this).apply {
            hint = "Secret Voice Code (e.g. Sivaji)"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE)
            setText(prefs.getString("voice_code", "sivaji")); background = card("#0A0F1F", "#2B3D6B", 18f); setPadding(22, 18, 22, 18)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 12, 0, 12) }
        }
        val saveBtn = btn("💾 Save Configuration", "#00B4D8", "#0077B6").apply {
            setOnClickListener {
                prefs.edit().putString("api_key", keyIn.text.toString().trim()).putString("voice_code", codeIn.text.toString().trim().lowercase()).putString("model", spin.selectedItem.toString()).apply()
                Toast.makeText(this@MainActivity, "✅ Saved!", Toast.LENGTH_SHORT).show()
            }
        }
        c1.addView(spin); c1.addView(codeIn); c1.addView(saveBtn); root.addView(c1)

        val c2 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = card("#11182D", "#1E2D52"); setPadding(28, 28, 28, 28)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 20, 0, 20) }
        }
        c2.addView(btn("🔔 1. Enable Notification Reader", "#3A0CA3", "#4361EE").apply { setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } })
        c2.addView(btn("✨ 2. Apply Live Wallpaper", "#00F5D4", "#00BBF9", Color.parseColor("#080C18")).apply {
            setOnClickListener {
                saveBtn.performClick()
                startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply { putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this@MainActivity, CyberMouseWallpaperService::class.java)) })
            }
        })
        c2.addView(btn("🔒 Toggle Sivaji Voice Lock Mode", "#F72585", "#B5179E").apply {
            setOnClickListener {
                AppState.isLocked = !AppState.isLocked
                AppState.statusBubble = if (AppState.isLocked) "SYSTEM LOCKED! Secret code boliye..." else "Unlocked! Double-tap karke baat karein Boss!"
                Toast.makeText(this@MainActivity, if (AppState.isLocked) "🔒 Voice Lock ON" else "🔓 Voice Lock OFF", Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(c2)

        val c3 = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = card("#11182D", "#1E2D52"); setPadding(28, 28, 28, 28) }
        c3.addView(TextView(this).apply { text = "🎭 CHARACTER STORE (10 AVATARS)"; textSize = 15f; setTextColor(Color.parseColor("#FFD166")); setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, 12) })
        storeBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c3.addView(storeBox)
        c3.addView(btn("🖼️ Gallery Se Apni Photo Lagayein (VIP)", "#7209B7", "#560BAD").apply {
            setOnClickListener {
                if (!prefs.getBoolean("is_vip", false)) {
                    AlertDialog.Builder(this@MainActivity).setTitle("👑 VIP Feature")
                        .setMessage("Apni Gallery ki photo lagane ke liye VIP Pass chahiye (₹99 Lifetime).")
                        .setPositiveButton("Unlock VIP (Demo)") { _, _ -> prefs.edit().putBoolean("is_vip", true).apply(); renderStore(prefs) }
                        .setNegativeButton("Cancel", null).show()
                } else {
                    startActivityForResult(Intent(Intent.ACTION_PICK).apply { type = "image/*" }, 505)
                }
            }
        })
        root.addView(c3)
        renderStore(prefs)
        scroll.addView(root); setContentView(scroll)
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 505 && res == RESULT_OK && data?.data != null) {
            try { contentResolver.takePersistableUriPermission(data.data!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            getSharedPreferences("AIWallpaperPrefs", Context.MODE_PRIVATE).edit()
                .putString("custom_uri", data.data.toString()).putInt("selected_char", 99).apply()
            Toast.makeText(this, "✅ Custom Photo Wallpaper Set!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun renderStore(prefs: SharedPreferences) {
        storeBox.removeAllViews()
        val selId = prefs.getInt("selected_char", 1)
        val isVip = prefs.getBoolean("is_vip", false)
        val now = System.currentTimeMillis()

        for (item in AppState.catalog) {
            val exp = prefs.getLong("ad_exp_${item.id}", 0L)
            val perm = prefs.getBoolean("perm_${item.id}", false)
            val unlocked = item.tier == "FREE" || isVip || perm || (exp > now)

            val label = when {
                selId == item.id -> "✅ ${item.name} (ACTIVE)"
                unlocked -> "▶ ${item.name} (Select)"
                item.tier == "AD_24H" -> "🎬 ${item.name} [Watch Ad 24h / Buy]"
                else -> "👑 ${item.name} [VIP Only]"
            }
            val b = btn(label, if (selId == item.id) "#00B4D8" else "#1B2644", if (selId == item.id) "#0077B6" else "#233259")
            b.setOnClickListener {
                if (unlocked) {
                    prefs.edit().putInt("selected_char", item.id).putString("custom_uri", "").apply()
                    renderStore(prefs); Toast.makeText(this, "${item.name} Selected!", Toast.LENGTH_SHORT).show()
                } else if (item.tier == "AD_24H") {
                    AlertDialog.Builder(this).setTitle(item.name)
                        .setMessage("Is character ko 24 ghante ke liye Free unlock karne ke liye Ad dekhein, ya hamesha ke liye khareedein.")
                        .setPositiveButton("🎬 Watch Ad (24h Free)") { _, _ ->
                            prefs.edit().putLong("ad_exp_${item.id}", System.currentTimeMillis() + 86400000L).putInt("selected_char", item.id).apply()
                            renderStore(prefs); Toast.makeText(this, "🎉 24 Hours Ke Liye Unlock Ho Gaya!", Toast.LENGTH_SHORT).show()
                        }
                        .setNeutralButton("💎 Permanent Unlock") { _, _ ->
                            prefs.edit().putBoolean("perm_${item.id}", true).putInt("selected_char", item.id).apply()
                            renderStore(prefs); Toast.makeText(this, "💎 Permanently Unlocked!", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("Cancel", null).show()
                } else {
                    AlertDialog.Builder(this).setTitle("👑 VIP Premium Character")
                        .setMessage("Yeh character sirf VIP members ke liye hai. VIP Pass se saare 10 characters + Gallery upload unlock ho jayenge!")
                        .setPositiveButton("👑 Unlock VIP Pass") { _, _ ->
                            prefs.edit().putBoolean("is_vip", true).putInt("selected_char", item.id).apply()
                            renderStore(prefs); Toast.makeText(this, "👑 Welcome to VIP Club Boss!", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("Cancel", null).show()
                }
            }
            storeBox.addView(b)
        }
    }
}

class VoiceSpeechActivity : AppCompatActivity() { override fun onCreate(b: Bundle?) { super.onCreate(b); finish() } }

class CyberMouseWallpaperService : WallpaperService(), TextToSpeech.OnInitListener, SensorEventListener {
    private lateinit var tts: TextToSpeech
    private var ttsOk = false
    private var sensorMgr: SensorManager? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
        sensorMgr = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensorMgr?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensorMgr?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    override fun onSensorChanged(e: SensorEvent?) {
        if (e?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            AppState.tiltX = (AppState.tiltX * 0.8f) + (-e.values[0] * 3.5f * 0.2f)
            AppState.tiltY = (AppState.tiltY * 0.8f) + (e.values[1] * 2.5f * 0.2f)
        }
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    override fun onInit(s: Int) { if (s == TextToSpeech.SUCCESS) { tts.language = Locale("hi", "IN"); ttsOk = true } }
    override fun onDestroy() { sensorMgr?.unregisterListener(this); tts.shutdown(); super.onDestroy() }
    override fun onCreateEngine(): Engine = MouseEngine()

    inner class MouseEngine : Engine() {
        private val hnd = Handler(Looper.getMainLooper())
        private var vis = false; private var fr = 0f; private var tapT = 0L
        private var sr: SpeechRecognizer? = null
        private var cachedId = -1; private var cachedUri = ""; private var cachedBmp: Bitmap? = null

        private val loop = object : Runnable {
            override fun run() { draw(); if (vis) hnd.postDelayed(this, if (AppState.isTalking || AppState.isListening) 30L else 45L) }
        }
        override fun onVisibilityChanged(v: Boolean) {
            vis = v
            if (v) { checkGreeting(); hnd.post(loop) } else hnd.removeCallbacks(loop)
        }
        override fun onSurfaceDestroyed(h: SurfaceHolder?) { super.onSurfaceDestroyed(h); vis = false; hnd.removeCallbacks(loop); sr?.destroy() }

        private fun checkGreeting() {
            val prefs = getSharedPreferences("AIWallpaperPrefs", Context.MODE_PRIVATE)
            val today = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
            if (prefs.getString("last_greet", "") != today && ttsOk && !AppState.isLocked) {
                prefs.edit().putString("last_greet", today).apply()
                val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val g = when { hr < 12 -> "Good Morning Boss!"; hr < 17 -> "Good Afternoon Boss!"; else -> "Good Evening Boss!" }
                hnd.postDelayed({ speak("$g Double-tap karke bataiye main kya help karoon?") }, 1200L)
            }
        }

        override fun onTouchEvent(e: MotionEvent?) {
            if (e?.action == MotionEvent.ACTION_DOWN) {
                val now = System.currentTimeMillis()
                if (now - tapT < 400) listenNow()
                tapT = now
            }
        }

        private fun listenNow() = hnd.post {
            try {
                sr?.destroy()
                sr = SpeechRecognizer.createSpeechRecognizer(this@CyberMouseWallpaperService)
                val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN") }
                sr?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(p: Bundle?) { AppState.isListening = true; AppState.statusBubble = "🎙️ Boliye Boss, sun raha hoon..." }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(r: Float) { AppState.voiceLevel = r.coerceIn(0f, 12f) }
                    override fun onBufferReceived(b: ByteArray?) {}
                    override fun onEndOfSpeech() { AppState.isListening = false; AppState.voiceLevel = 0f; AppState.statusBubble = "⚡ Soch raha hoon..." }
                    override fun onError(e: Int) { AppState.isListening = false; AppState.voiceLevel = 0f; AppState.statusBubble = "Dobara double-tap karke bolein Boss" }
                    override fun onResults(r: Bundle?) {
                        AppState.isListening = false; AppState.voiceLevel = 0f
                        val txt = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.get(0) ?: ""
                        if (txt.isNotBlank()) processVoice(txt)
                    }
                    override fun onPartialResults(p: Bundle?) {}
                    override fun onEvent(e: Int, p: Bundle?) {}
                })
                sr?.startListening(i)
            } catch (e: Exception) { AppState.statusBubble = "Mic Err: ${e.message}" }
        }

        private fun processVoice(spoken: String) {
            val prefs = getSharedPreferences("AIWallpaperPrefs", Context.MODE_PRIVATE)
            val code = prefs.getString("voice_code", "sivaji") ?: "sivaji"
            if (AppState.isLocked) {
                if (spoken.lowercase().contains(code)) { AppState.isLocked = false; speak("Welcome Boss! System unlocked.") }
                else speak("Access Denied! Galat code Boss.")
                return
            }
            val key = prefs.getString("api_key", "") ?: ""
            val mod = prefs.getString("model", "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite"
            if (key.isEmpty()) { speak("Pehle app khol kar API key save karein Boss!"); return }

            val notifs = if (AppState.messages.isEmpty()) "Abhi tak koi naya notification nahi aaya." else AppState.messages.joinToString("\n")
            val prompt = "Tum Sivaji the Boss style ke smart AI assistant ho. Aaj ke notifications:\n$notifs\nUser ne poochha: '$spoken'. Chhota jawab bina kisi star ya markdown ke plain Hindi/Hinglish mein do."

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val scheme = "https" + "://"
                    val host = "generativelanguage" + ".googleapis.com"
                    val path = "/v1beta/models/$mod:generateContent?key=$key"
                    val url = URL(scheme + host + path)
                    val conn = (url.openConnection() as HttpURLConnection).apply { requestMethod = "POST"; setRequestProperty("Content-Type", "application/json"); doOutput = true }
                    val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                    conn.outputStream.write(body.toString().toByteArray())
                    val rc = conn.responseCode
                    val res = (if (rc in 200..299) conn.inputStream else conn.errorStream).bufferedReader().readText()
                    if (rc !in 200..299) {
                        val err = JSONObject(res).optJSONObject("error")?.optString("message") ?: "Code $rc"
                        withContext(Dispatchers.Main) { AppState.statusBubble = "Err: ${err.take(60)}" }
                        return@launch
                    }
                    val reply = JSONObject(res).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").replace("*", "").replace("#", "").trim()
                    withContext(Dispatchers.Main) { speak(reply) }
                } catch (e: Exception) { withContext(Dispatchers.Main) { AppState.statusBubble = "Net Err: ${e.message?.take(40)}" } }
            }
        }

        private fun speak(t: String) {
            AppState.statusBubble = t; AppState.isTalking = true
            if (ttsOk) tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u")
            hnd.postDelayed({
                AppState.isTalking = false
                AppState.statusBubble = if (AppState.isLocked) "SYSTEM LOCKED! Secret code boliye..." else "Double-tap karke baat karein Boss!"
            }, (t.length * 75L).coerceIn(2800L, 14000L))
        }

        private fun loadAvatar(id: Int, uriStr: String): Bitmap? {
            if (id == cachedId && uriStr == cachedUri) return cachedBmp
            cachedId = id; cachedUri = uriStr; cachedBmp = null
            try {
                if (uriStr.isNotEmpty()) {
                    contentResolver.openInputStream(Uri.parse(uriStr))?.use { cachedBmp = BitmapFactory.decodeStream(it) }
                } else {
                    val item = AppState.catalog.find { it.id == id }
                    if (item != null && !item.resName.startsWith("builtin")) {
                        val resId = resources.getIdentifier(item.resName, "drawable", packageName)
                        if (resId != 0) cachedBmp = BitmapFactory.decodeResource(resources, resId)
                    }
                }
            } catch (_: Exception) {}
            return cachedBmp
        }

        private fun draw() {
            var c: Canvas? = null
            try {
                c = surfaceHolder.lockCanvas() ?: return
                fr += 0.16f
                val prefs = getSharedPreferences("AIWallpaperPrefs", Context.MODE_PRIVATE)
                val selId = prefs.getInt("selected_char", 1)
                val uriStr = prefs.getString("custom_uri", "") ?: ""
                val item = AppState.catalog.find { it.id == selId } ?: AppState.catalog[0]

                val w = c.width.toFloat(); val h = c.height.toFloat()
                val breatheY = sin(fr * 0.9f) * 14f
                val cx = w / 2f + AppState.tiltX
                val cy = h * 0.43f + AppState.tiltY + breatheY

                c.drawRect(0f, 0f, w, h, Paint().apply {
                    shader = RadialGradient(cx, cy, h * 0.75f, if (AppState.isLocked) intArrayOf(Color.parseColor("#2B0915"), Color.parseColor("#070910")) else intArrayOf(Color.parseColor("#102042"), Color.parseColor("#060913")), null, Shader.TileMode.CLAMP)
                })

                val wc = when { AppState.isLocked -> Color.parseColor("#FF2A6D"); AppState.isTalking -> Color.parseColor("#00F5D4"); AppState.isListening -> Color.parseColor("#00BBF9"); else -> Color.parseColor(item.accent) }
                val wp = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f }
                val amp = when { AppState.isTalking -> (sin(fr * 3.5f) + 1.2f) * 28f; AppState.isListening -> AppState.voiceLevel * 5f + 12f; else -> sin(fr * 0.8f) * 8f }

                for (ring in 1..3) {
                    wp.color = Color.argb(145 - ring * 35, Color.red(wc), Color.green(wc), Color.blue(wc))
                    val p = Path(); val br = 185f + ring * 34f
                    for (deg in 0..360 step 6) {
                        val rad = Math.toRadians(deg.toDouble())
                        val r = br + sin(rad * (4 + ring) + fr * (1.2f + ring * 0.3f)).toFloat() * (amp / ring)
                        val x = cx + cos(rad).toFloat() * r; val y = cy + sin(rad).toFloat() * r
                        if (deg == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    p.close(); c.drawPath(p, wp)
                }

                val bmp = loadAvatar(selId, uriStr)
                if (bmp != null) {
                    val rad = 185f
                    val dest = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
                    val path = Path().apply { addCircle(cx, cy, rad, Path.Direction.CW) }
                    c.save(); c.clipPath(path)
                    c.drawBitmap(bmp, null, dest, Paint(Paint.ANTI_ALIAS_FLAG))
                    c.restore()
                    c.drawCircle(cx, cy, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = wc; style = Paint.Style.STROKE; strokeWidth = 6f })
                } else if (item.resName == "builtin_orb" || selId > 2) {
                    c.drawCircle(cx, cy, 145f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(cx, cy, 150f, intArrayOf(Color.WHITE, wc, Color.parseColor("#0A0F1F")), null, Shader.TileMode.CLAMP) })
                    c.drawCircle(cx, cy, 110f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = wc; style = Paint.Style.STROKE; strokeWidth = 8f })
                } else {
                    val ew = sin(fr * 1.4f) * 6f
                    val ep = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(cx - 110f, cy - 115f, 70f, intArrayOf(Color.parseColor("#4A5878"), Color.parseColor("#232B40")), null, Shader.TileMode.CLAMP) }
                    val iep = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF7597") }
                    c.drawCircle(cx - 110f, cy - 115f + ew, 66f, ep); c.drawCircle(cx + 110f, cy - 115f - ew, 66f, ep)
                    c.drawCircle(cx - 110f, cy - 115f + ew, 36f, iep); c.drawCircle(cx + 110f, cy - 115f - ew, 36f, iep)
                    c.drawCircle(cx, cy, 142f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(cx - 35f, cy - 40f, 160f, intArrayOf(Color.parseColor("#6C7FA8"), Color.parseColor("#2B354F")), null, Shader.TileMode.CLAMP) })
                    val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B0F19") }
                    val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = wc; style = Paint.Style.STROKE; strokeWidth = 4f }
                    c.drawRoundRect(RectF(cx - 105f, cy - 48f, cx - 12f, cy - 2f), 14f, 14f, gp); c.drawRoundRect(RectF(cx + 12f, cy - 48f, cx + 105f, cy - 2f), 14f, 14f, gp)
                    c.drawRoundRect(RectF(cx - 105f, cy - 48f, cx - 12f, cy - 2f), 14f, 14f, rp); c.drawRoundRect(RectF(cx + 12f, cy - 48f, cx + 105f, cy - 2f), 14f, 14f, rp)
                    val eyp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = wc }
                    if ((sin(fr * 0.45f) > 0.96f) || AppState.isLocked) { eyp.strokeWidth = 6f; c.drawLine(cx - 75f, cy - 25f, cx - 40f, cy - 25f, eyp); c.drawLine(cx + 40f, cy - 25f, cx + 75f, cy - 25f, eyp) }
                    else { c.drawCircle(cx - 58f, cy - 25f, 12f, eyp); c.drawCircle(cx + 58f, cy - 25f, 12f, eyp) }
                    c.drawCircle(cx, cy + 26f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF4D6D") })
                    val mp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                    if (AppState.isTalking) c.drawOval(RectF(cx - 26f, cy + 52f, cx + 26f, cy + 52f + (sin(fr * 4f) + 1f) * 15f + 5f), mp)
                    else { mp.style = Paint.Style.STROKE; mp.strokeWidth = 5f; c.drawArc(RectF(cx - 28f, cy + 42f, cx + 28f, cy + 74f), 0f, 180f, false, mp) }
                }

                val bw = (w * 0.84f).toInt(); val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 35f }
                val ds = AppState.statusBubble.take(140)
                val sl = StaticLayout.Builder.obtain(ds, 0, ds.length, tp, bw - 60).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
                val bt = h * 0.43f + 265f; val bb = bt + sl.height + 44f; val br = RectF(w / 2f - bw / 2f, bt, w / 2f + bw / 2f, bb)
                c.drawRoundRect(br, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 15, 23, 42) })
                c.drawRoundRect(br, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = wc; style = Paint.Style.STROKE; strokeWidth = 3f })
c.save(); c.translate(w / 2f - (bw - 60) / 2f, bt + 22f); sl.draw(c); c.restore()
} finally { if (c != null) surfaceHolder.unlockCanvasAndPost(c) }
}
}
}
