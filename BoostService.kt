package com.antonio.volumenplus

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.audiofx.DynamicsProcessing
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

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val db = (intent?.getIntExtra(EXTRA_HALF_DB, 0) ?: 0) / 2f
        startAsForeground(db)
        try {
            if (db < 0) {
                enhancer?.enabled = false
                if (dp == null) {
                    val cfg = DynamicsProcessing.Config.Builder(
                        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                        2, false, 0, false, 0, false, 0, false
                    ).build()
                    dp = DynamicsProcessing(0, 0, cfg)
                }
                dp?.setInputGainAllChannelsTo(db)
                dp?.enabled = true
            } else {
                dp?.enabled = false
                if (enhancer == null) enhancer = LoudnessEnhancer(0)
                enhancer?.setTargetGain((db * 100).toInt())
                enhancer?.enabled = db > 0
            }
        } catch (e: Exception) {
            // Algunos fabricantes bloquean efectos globales
        }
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
        enhancer?.enabled = false; enhancer?.release(); enhancer = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_HALF_DB = "half_db"
        const val CHANNEL = "ajuste"
    }
}
