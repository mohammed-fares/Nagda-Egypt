package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

object StickerAlertNotifier {

    private const val CHANNEL_ID = "nagda_sticker_urgent_channel"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "تنبيهات استيكر السيارة العاجلة",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "إشعارات تنبيهات الركن والطوارئ والمكالمات المجهولة من استيكر QR"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 350, 180, 350)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun playAlertToneAndVibrate(context: Context, isCallRing: Boolean = false) {
        try {
            val toneType = if (isCallRing) ToneGenerator.TONE_SUP_RINGTONE else ToneGenerator.TONE_PROP_BEEP2
            val durationMs = if (isCallRing) 650 else 320
            val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            toneGen.startTone(toneType, durationMs)
        } catch (_: Exception) {
            // Audio unavailable on headless environment
        }

        try {
            val pattern = if (isCallRing) longArrayOf(0, 500, 250, 500) else longArrayOf(0, 240, 140, 240)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(pattern, -1)
                }
            }
        } catch (_: Exception) {
            // Vibrator unavailable
        }
    }

    fun postUrgentStickerNotification(context: Context, title: String, body: String) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % 10000).toInt(), notification)
        } catch (_: Exception) {
            // Ignore notification errors gracefully
        }
    }
}
