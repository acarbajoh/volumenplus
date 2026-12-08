package com.antonio.volumenplus

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.os.IBinder

/**
 * Aplica un ajuste de ganancia a TODA la salida de audio (sesión 0):
 *  - valores negativos  -> atenúa por debajo del mínimo del sistema (DynamicsProcessing)
 *  - valores positivos  -> refuerza por encima del máximo (LoudnessEnhancer)
 * Corre en primer plano para que siga activo con la app cerrada.
 */
class BoostService : Service() {
    private var dp: DynamicsProcessing? = null
    private var enhancer: LoudnessEnhancer? = null
    private var eq: Equalizer? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val db = (intent?.getIntExtra(EXTRA_HALF_DB, 0) ?: 0) / 2f
        startAsForeground(db)
        val st = StringBuilder()
        if (db < 0) {
            enhancer?.enabled = false
            // Método 1: DynamicsProcessing (ganancia de entrada negativa)
            try {
                if (dp == null) {
                    val cfg = DynamicsProcessing.Config.Builder(
                        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                        2, false, 0, false, 0, false, 0, false
                    ).build()
                    dp = DynamicsProcessing(Int.MAX_VALUE, 0, cfg)
                }
                dp?.setInputGainAllChannelsTo(db)
                dp?.enabled = true
                st.append(if (dp?.enabled == true && dp?.hasControl() == true) "Método 1: OK" else "Método 1: sin control")
            } catch (e: Throwable) { st.append("Método 1: bloqueado (${e.javaClass.simpleName})") }
            // Método 2: ecualizador con todas las bandas al mínimo (solo por debajo de -15 dB)
            try {
                if (db <= -15f) {
                    if (eq == null) eq = Equalizer(Int.MAX_VALUE, 0)
                    val e = eq!!
                    val minLvl = e.bandLevelRange[0]
                    for (b in 0 until e.numberOfBands) e.setBandLevel(b.toShort(), minLvl)
                    e.enabled = true
                    st.append(" · Método 2: OK (${minLvl / 100} dB)")
                } else { eq?.enabled = false }
            } catch (e: Throwable) { st.append(" · Método 2: bloqueado") }
        } else {
            dp?.enabled = false; eq?.enabled = false
            try {
                if (enhancer == null) enhancer = LoudnessEnhancer(0)
                enhancer?.setTargetGain((db * 100).toInt())
                enhancer?.enabled = db > 0
                st.append(if (db > 0) "Refuerzo: OK" else "Normal")
            } catch (e: Throwable) { st.append("Refuerzo: bloqueado") }
        }
        getSharedPreferences("vp", MODE_PRIVATE).edit().putString("status", st.toString()).apply()
        return START_STICKY
    }

    private fun startAsForeground(db: Float) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Ajuste de volumen", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("Volumen+ activo")
            .setContentText("Ajuste: ${if (db > 0) "+" else ""}${"%.1f".format(db)} dB")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(1, n)
    }

    override fun onDestroy() {
        dp?.enabled = false; dp?.release(); dp = null
        eq?.enabled = false; eq?.release(); eq = null
        enhancer?.enabled = false; enhancer?.release(); enhancer = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_HALF_DB = "half_db"
        const val CHANNEL = "ajuste"
    }
}
