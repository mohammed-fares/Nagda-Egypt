package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class VehiclePrivacySettings(
    val allowParkingAlerts: Boolean = true,
    val allowAnonymousCalls: Boolean = true
)

data class StickerChatEntry(
    val id: String = UUID.randomUUID().toString().take(8),
    val sender: String, // "VISITOR", "OWNER", "SYSTEM"
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class StickerAlertThread(
    val id: String = "stk_${UUID.randomUUID().toString().take(8)}",
    val memberCode: String,
    val vehicleLabel: String,
    val vehicleColor: String,
    val alertType: String,
    val hasPhotoAttachment: Boolean = false,
    val messages: List<StickerChatEntry> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Manages per-vehicle sticker privacy toggles, anonymous call rate limiting
 * (max 2 attempts per 10 minutes), temporary call muting, and anonymous
 * sticker alert threads. Stored locally in SharedPreferences so existing
 * Firestore security rules remain strictly intact.
 */
class VehiclePrivacyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "nagda_vehicle_sticker_prefs",
        Context.MODE_PRIVATE
    )

    companion object {
        const val MAX_CALLS_PER_WINDOW = 2
        const val CALL_WINDOW_MILLIS = 10L * 60L * 1000L // 10 minutes
        const val TEMP_MUTE_MILLIS = 15L * 60L * 1000L // 15 minutes
        const val MAX_CALL_DURATION_SECONDS = 120 // 2 minutes max
        private const val KEY_ALERTS = "sticker_alert_threads"
        private const val KEY_MUTE_UNTIL = "sticker_calls_muted_until"
    }

    private val _threads = MutableStateFlow(loadThreads())
    val threads: StateFlow<List<StickerAlertThread>> = _threads.asStateFlow()

    fun getPrivacy(vehicleId: String): VehiclePrivacySettings {
        return VehiclePrivacySettings(
            allowParkingAlerts = prefs.getBoolean("alerts_$vehicleId", true),
            allowAnonymousCalls = prefs.getBoolean("calls_$vehicleId", true)
        )
    }

    fun setPrivacy(vehicleId: String, settings: VehiclePrivacySettings) {
        prefs.edit()
            .putBoolean("alerts_$vehicleId", settings.allowParkingAlerts)
            .putBoolean("calls_$vehicleId", settings.allowAnonymousCalls)
            .apply()
    }

    fun muteCallsTemporarily(durationMillis: Long = TEMP_MUTE_MILLIS) {
        prefs.edit().putLong(KEY_MUTE_UNTIL, System.currentTimeMillis() + durationMillis).apply()
    }

    fun isCallsTemporarilyMuted(): Boolean {
        return prefs.getLong(KEY_MUTE_UNTIL, 0L) > System.currentTimeMillis()
    }

    /**
     * Checks remaining cooldown (in seconds) if the caller exceeded
     * MAX_CALLS_PER_WINDOW inside the rolling 10-minute window.
     */
    fun getCallRateLimitRemainingSeconds(memberCode: String): Long {
        val now = System.currentTimeMillis()
        val recent = loadCallTimestamps(memberCode).filter { now - it < CALL_WINDOW_MILLIS }.sorted()
        if (recent.size < MAX_CALLS_PER_WINDOW) return 0L
        val oldestActive = recent.first()
        val unlockAt = oldestActive + CALL_WINDOW_MILLIS
        return ((unlockAt - now) / 1000L).coerceAtLeast(1L)
    }

    fun recordCallAttempt(memberCode: String) {
        val now = System.currentTimeMillis()
        val updated = loadCallTimestamps(memberCode).filter { now - it < CALL_WINDOW_MILLIS } + now
        val arr = JSONArray()
        updated.forEach { arr.put(it) }
        prefs.edit().putString("call_rate_$memberCode", arr.toString()).apply()
    }

    private fun loadCallTimestamps(memberCode: String): List<Long> {
        val raw = prefs.getString("call_rate_$memberCode", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getLong(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun createAlertThread(
        memberCode: String,
        vehicleLabel: String,
        vehicleColor: String,
        alertType: String,
        messageText: String,
        hasPhotoAttachment: Boolean
    ): StickerAlertThread {
        val safeText = messageText.trim().ifBlank { alertType }
        val thread = StickerAlertThread(
            memberCode = memberCode,
            vehicleLabel = vehicleLabel,
            vehicleColor = vehicleColor,
            alertType = alertType,
            hasPhotoAttachment = hasPhotoAttachment,
            messages = listOf(
                StickerChatEntry(
                    sender = "SYSTEM",
                    text = "تم فتح قناة تواصل مجهولة الهوية لحماية خصوصية مالك السيارة. لا تتم مشاركة أرقام الهواتف."
                ),
                StickerChatEntry(
                    sender = "VISITOR",
                    text = safeText
                )
            )
        )
        val next = listOf(thread) + _threads.value
        saveThreads(next)
        return thread
    }

    fun appendMessage(threadId: String, sender: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val next = _threads.value.map { thread ->
            if (thread.id == threadId) {
                thread.copy(messages = thread.messages + StickerChatEntry(sender = sender, text = clean))
            } else thread
        }
        saveThreads(next)
    }

    private fun saveThreads(items: List<StickerAlertThread>) {
        _threads.value = items
        val arr = JSONArray()
        items.take(25).forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("memberCode", t.memberCode)
                put("vehicleLabel", t.vehicleLabel)
                put("vehicleColor", t.vehicleColor)
                put("alertType", t.alertType)
                put("hasPhotoAttachment", t.hasPhotoAttachment)
                put("createdAtMillis", t.createdAtMillis)
                val msgArr = JSONArray()
                t.messages.forEach { m ->
                    msgArr.put(JSONObject().apply {
                        put("id", m.id)
                        put("sender", m.sender)
                        put("text", m.text)
                        put("timestampMillis", m.timestampMillis)
                    })
                }
                put("messages", msgArr)
            })
        }
        prefs.edit().putString(KEY_ALERTS, arr.toString()).apply()
    }

    private fun loadThreads(): List<StickerAlertThread> {
        val raw = prefs.getString(KEY_ALERTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                val msgArr = j.optJSONArray("messages") ?: JSONArray()
                val msgs = (0 until msgArr.length()).map { k ->
                    val mj = msgArr.getJSONObject(k)
                    StickerChatEntry(
                        id = mj.optString("id"),
                        sender = mj.optString("sender", "VISITOR"),
                        text = mj.optString("text"),
                        timestampMillis = mj.optLong("timestampMillis", System.currentTimeMillis())
                    )
                }
                StickerAlertThread(
                    id = j.optString("id"),
                    memberCode = j.optString("memberCode"),
                    vehicleLabel = j.optString("vehicleLabel"),
                    vehicleColor = j.optString("vehicleColor"),
                    alertType = j.optString("alertType"),
                    hasPhotoAttachment = j.optBoolean("hasPhotoAttachment", false),
                    messages = msgs,
                    createdAtMillis = j.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
