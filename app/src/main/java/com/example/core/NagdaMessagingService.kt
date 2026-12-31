package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

/**
 * Firebase Cloud Messaging service for Nagda Egypt.
 * - Keeps push notification content safe: never includes OTPs, sensitive PII, or financial secrets.
 * - Respects Android 13+ POST_NOTIFICATIONS runtime permission.
 * - Syncs device tokens into users/{uid}/devices/{deviceId} only when signed in.
 */
class NagdaMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        CoroutineScope(Dispatchers.IO).launch {
            syncTokenToFirestore(applicationContext, token)
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        ensureChannels(applicationContext)

        val data = remoteMessage.data
        val rawCategory = data["category"].orEmpty().uppercase()
        val rawCommandType = data["commandType"].orEmpty().uppercase()

        // Safe allowlisted command handling only — zero covert device surveillance
        if (rawCategory == "COMMAND" && rawCommandType.isNotEmpty()) {
            if (!isSafeDeviceCommand(rawCommandType)) {
                return
            }
            val safeTitle = sanitizePushText(data["title"] ?: "تحديث حالة النظام")
            val safeBody = sanitizePushText(data["body"] ?: safeCommandDescription(rawCommandType))
            showNotification(
                context = applicationContext,
                channelId = CHANNEL_ORDERS,
                title = safeTitle,
                body = safeBody,
                notificationId = (data["commandId"] ?: rawCommandType).hashCode(),
                ticketId = null
            )
            return
        }

        val channelId = when (rawCategory) {
            "SOS", "URGENT" -> CHANNEL_SOS_URGENT
            "ORDER", "PARTS" -> CHANNEL_ORDERS
            "WALLET", "FINANCE" -> CHANNEL_WALLET
            "CHAT", "SUPPORT" -> CHANNEL_CHAT
            else -> CHANNEL_ORDERS
        }

        // Security safeguard: sanitize notification text and strip any accidental 4-6 digit OTP patterns
        val title = sanitizePushText(
            remoteMessage.notification?.title ?: data["title"] ?: getString(R.string.app_name)
        )
        val body = sanitizePushText(
            remoteMessage.notification?.body ?: data["body"] ?: "لديك تحديث جديد في نجدة مصر"
        )

        showNotification(
            context = applicationContext,
            channelId = channelId,
            title = title,
            body = body,
            notificationId = (data["eventId"] ?: System.currentTimeMillis().toString()).hashCode(),
            ticketId = data["ticketId"]
        )
    }

    companion object {
        const val CHANNEL_SOS_URGENT = "nagda_sos_urgent"
        const val CHANNEL_ORDERS = "nagda_orders"
        const val CHANNEL_WALLET = "nagda_wallet"
        const val CHANNEL_CHAT = "nagda_chat"

        val SAFE_DEVICE_COMMANDS = setOf(
            "SYNC_DATA",
            "REFRESH_CONFIG",
            "SHOW_MAINTENANCE",
            "PING_STATUS"
        )

        private val OTP_PATTERN = Regex("\\b\\d{4,6}\\b")

        fun isSafeDeviceCommand(commandType: String): Boolean {
            return commandType.trim().uppercase() in SAFE_DEVICE_COMMANDS
        }

        fun safeCommandDescription(commandType: String): String = when (commandType.trim().uppercase()) {
            "SYNC_DATA" -> "تم طلب مزامنة البيانات غير الحساسة للتطبيق."
            "REFRESH_CONFIG" -> "تم تحديث إعدادات التطبيق عن بُعد."
            "SHOW_MAINTENANCE" -> "سيبدأ تحديث صيانة مجدول قريباً."
            "PING_STATUS" -> "فحص جاهزية الاتصال والإشعارات."
            else -> "تحديث تشغيلي غير حساس."
        }

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_SOS_URGENT,
                    "بلاغات الطوارئ والاستغاثة (SOS)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "تنبيهات فورية لطلبات الاستغاثة ووصول الفنيين"
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_ORDERS,
                    "الطلبات وقطع الغيار",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "تحديثات حالة طلبات الصيانة وعروض أسعار التجار"
                },
                NotificationChannel(
                    CHANNEL_WALLET,
                    "المحفظة والإشعارات المالية",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "تنبيهات عامة لحالة العمليات المالية دون عرض بيانات حساسة"
                },
                NotificationChannel(
                    CHANNEL_CHAT,
                    "المحادثات والدعم الفني",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "رسائل المحادثة المحمية وتنبيهات الدعم الفني"
                }
            )
            channels.forEach { manager.createNotificationChannel(it) }
        }

        fun sanitizePushText(raw: String): String {
            return raw.replace(OTP_PATTERN, "••••").trim().take(180)
        }

        fun canPostNotifications(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun showNotification(
            context: Context,
            channelId: String,
            title: String,
            body: String,
            notificationId: Int,
            ticketId: String? = null
        ) {
            if (!canPostNotifications(context)) return
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (!ticketId.isNullOrBlank()) {
                    putExtra("extra_sos_ticket_id", ticketId)
                }
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(
                    if (channelId == CHANNEL_SOS_URGENT || channelId == CHANNEL_CHAT) {
                        NotificationCompat.PRIORITY_HIGH
                    } else {
                        NotificationCompat.PRIORITY_DEFAULT
                    }
                )
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(notificationId, notification)
            } catch (_: SecurityException) {
                // Gracefully ignore if notification permission was revoked
            }
        }

        fun computeDeviceId(context: Context): String {
            val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                ?: "android_device"
            val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            return "dev_" + digest.take(12).joinToString("") { "%02x".format(it) }
        }

        private const val FCM_PREFS = "nagda_fcm_sync_prefs"
        private const val KEY_LAST_SYNC_MS = "last_sync_ms"
        private const val KEY_LAST_UID = "last_uid"
        private const val KEY_LAST_ROLE = "last_role"
        private const val KEY_BACKOFF_UNTIL_MS = "backoff_until_ms"
        private const val SYNC_COOLDOWN_MS = 6L * 60L * 60L * 1000L // 6 hours
        private const val HARD_FAIL_BACKOFF_MS = 24L * 60L * 60L * 1000L // 24 hours

        private fun isEmulatorDevice(): Boolean {
            val fingerprint = Build.FINGERPRINT.orEmpty().lowercase()
            val model = Build.MODEL.orEmpty().lowercase()
            val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
            val brand = Build.BRAND.orEmpty().lowercase()
            val device = Build.DEVICE.orEmpty().lowercase()
            val product = Build.PRODUCT.orEmpty().lowercase()
            val hardware = Build.HARDWARE.orEmpty().lowercase()
            val board = Build.BOARD.orEmpty().lowercase()

            return (fingerprint.startsWith("generic")
                || fingerprint.startsWith("unknown")
                || fingerprint.contains("test-keys") && (hardware.contains("cutf") || product.contains("cf_"))
                || model.contains("google_sdk")
                || model.contains("emulator")
                || model.contains("android sdk built for")
                || model.contains("cuttlefish")
                || model.contains("gphone")
                || manufacturer.contains("genymotion")
                || manufacturer.contains("unknown")
                || (brand.startsWith("generic") && device.startsWith("generic"))
                || product.contains("sdk_gphone")
                || product.contains("aosp_cf")
                || product.contains("cf_x86")
                || product.contains("vbox")
                || product == "google_sdk"
                || hardware.contains("goldfish")
                || hardware.contains("ranchu")
                || hardware.contains("cutf")
                || hardware.contains("vsoc")
                || board.contains("goldfish")
                || board.contains("cutf"))
        }

        private fun isTooManyRegistrations(throwable: Throwable): Boolean {
            var cur: Throwable? = throwable
            while (cur != null) {
                if (cur.message.orEmpty().contains("TOO_MANY_REGISTRATIONS", ignoreCase = true)) {
                    return true
                }
                cur = cur.cause
            }
            return false
        }

        suspend fun syncCurrentFcmToken(context: Context, role: String = "CUSTOMER") {
            // Shared cloud emulators (including Cuttlefish/gphone) hit Google Play Services'
            // TOO_MANY_REGISTRATIONS quota. Never touch FirebaseMessaging.getInstance() on debug
            // emulators; keep full real FCM registration enabled on physical devices & release builds.
            if (BuildConfig.DEBUG && isEmulatorDevice()) return
            val user = Firebase.auth.currentUser ?: return
            if (!canPostNotifications(context)) return

            val prefs = context.applicationContext.getSharedPreferences(FCM_PREFS, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val backoffUntil = prefs.getLong(KEY_BACKOFF_UNTIL_MS, 0L)
            if (now < backoffUntil) return

            val normalizedRole = role.uppercase()
            val lastUid = prefs.getString(KEY_LAST_UID, null)
            val lastRole = prefs.getString(KEY_LAST_ROLE, null)
            val lastSyncMs = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
            if (lastUid == user.uid && lastRole == normalizedRole && (now - lastSyncMs) < SYNC_COOLDOWN_MS) {
                return
            }

            try {
                val token = FirebaseMessaging.getInstance().token.await()
                syncTokenToFirestore(context, token, normalizedRole)
                prefs.edit()
                    .putString(KEY_LAST_UID, user.uid)
                    .putString(KEY_LAST_ROLE, normalizedRole)
                    .putLong(KEY_LAST_SYNC_MS, now)
                    .apply()
            } catch (e: Exception) {
                if (isTooManyRegistrations(e)) {
                    prefs.edit().putLong(KEY_BACKOFF_UNTIL_MS, now + HARD_FAIL_BACKOFF_MS).apply()
                }
            }
        }

        suspend fun syncTokenToFirestore(
            context: Context,
            token: String,
            role: String = "CUSTOMER"
        ) {
            if (token.length < 16) return
            val user = Firebase.auth.currentUser ?: return
            val allowedRole = role.uppercase().takeIf {
                it in setOf(
                    "CUSTOMER", "TECHNICIAN", "MERCHANT", "SUPPORT",
                    "OPERATIONS", "FINANCE", "REVIEWER", "ADMIN",
                    "SUPER_ADMIN", "OWNER", "EXECUTIVE_MANAGER",
                    "DEPARTMENT_MANAGER", "EMPLOYEE", "AUDITOR"
                )
            } ?: "CUSTOMER"

            try {
                val db = FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
                val deviceId = computeDeviceId(context)
                val safeModel = "${Build.MANUFACTURER.orEmpty()} ${Build.MODEL.orEmpty()}"
                    .trim()
                    .ifBlank { "Android Device" }
                    .take(80)
                val payload = hashMapOf<String, Any>(
                    "token" to token,
                    "platform" to "ANDROID",
                    "role" to allowedRole,
                    "appVersion" to "1.0",
                    "androidVersion" to (Build.VERSION.RELEASE ?: "unknown").take(24),
                    "deviceModel" to safeModel,
                    "fcmEnabled" to canPostNotifications(context),
                    "syncStatus" to "SYNCED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("users")
                    .document(user.uid)
                    .collection("devices")
                    .document(deviceId)
                    .set(payload)
                    .await()
            } catch (_: Exception) {
                // Best-effort sync; will retry on next launch/token refresh
            }
        }
    }
}
