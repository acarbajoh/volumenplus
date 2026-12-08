package com.antonio.volumenplus

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private lateinit var audio: AudioManager
    private val prefs by lazy { getSharedPreferences("vp", Context.MODE_PRIVATE) }
    private val maxBoostDb = 15 // límite para no dañar el altavoz

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audio = getSystemService(AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
            setBackgroundColor(Color.parseColor("#111418"))
        }
        fun label(t: String, size: Float = 18f) = TextView(this).apply {
            text = t; textSize = size; setTextColor(Color.WHITE); setPadding(0, 32, 0, 8)
        }

        root.addView(label("Volumen+", 28f).apply { gravity = Gravity.CENTER })

        // 1) Volumen multimedia del sistema
        val maxSys = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val sysText = label("")
        val sysBar = SeekBar(this).apply { max = maxSys; progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC) }
        fun updSys() { sysText.text = "Volumen del sistema: ${sysBar.progress} / $maxSys" }
        updSys()
        sysBar.setOnSeekBarChangeListener(simple { p ->
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0); updSys()
        })
        root.addView(sysText); root.addView(sysBar)

        // 2) Ajuste fino: de -90 dB (mucho más bajo que el mínimo) a +15 dB, pasos de 0,5 dB
        val minHalf = -180; val maxHalf = maxBoostDb * 2
        val adjText = label("")
        val adjBar = SeekBar(this).apply { max = maxHalf - minHalf; progress = prefs.getInt("half", 0) - minHalf }
        fun half() = adjBar.progress + minHalf
        fun updAdj() {
            val db = half() / 2.0
            adjText.text = "Ajuste fino: ${if (db > 0) "+" else ""}${"%.1f".format(db)} dB" +
                (if (db < 0) "  (más bajo que el mínimo)" else if (db > 0) "  (refuerzo)" else "  (normal)")
            adjText.setTextColor(if (db > 10) Color.parseColor("#FF8A65") else Color.WHITE)
        }
        updAdj()
        adjBar.setOnSeekBarChangeListener(simple { _ ->
            prefs.edit().putInt("half", half()).apply(); updAdj(); applyGain(half())
        })
        root.addView(adjText); root.addView(adjBar)
        val statusText = label("", 14f).apply { setTextColor(Color.parseColor("#80CBC4")) }
        root.addView(statusText)
        val h = android.os.Handler(mainLooper)
        val poll = object : Runnable { override fun run() {
            statusText.text = "Estado: " + (prefs.getString("status", null) ?: "sin ajuste aplicado")
            h.postDelayed(this, 700) } }
        h.post(poll)

        // Botones rápidos
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 32, 0, 0) }
        listOf("Mín -90" to -180, "-70" to -140, "-50" to -100, "Normal" to 0).forEach { (t, v) ->
            row.addView(Button(this).apply {
                text = t
                setOnClickListener { adjBar.progress = v - minHalf }
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
        }
        root.addView(row)

        root.addView(Button(this).apply {
            text = "Apagar refuerzo y cerrar"
            setOnClickListener {
                adjBar.progress = -minHalf
                stopService(Intent(this@MainActivity, BoostService::class.java))
                finish()
            }
        })

        root.addView(label(
            "Truco: pon el volumen del sistema en 1-2 y baja el ajuste fino hasta que suene bien. Por encima de +10 dB el sonido puede distorsionar.", 13f).apply { setTextColor(Color.LTGRAY) })

        setContentView(ScrollView(this).apply { addView(root) })
        if (half() != 0) applyGain(half())
    }

    private fun applyGain(halfDb: Int) {
        val i = Intent(this, BoostService::class.java).putExtra(BoostService.EXTRA_HALF_DB, halfDb)
        if (halfDb == 0) { stopService(i); return }
        startForegroundService(i)
    }

    private fun simple(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) onChange(p) }
        override fun onStartTrackingTouch(s: SeekBar?) {}
        override fun onStopTrackingTouch(s: SeekBar?) {}
    }
}
