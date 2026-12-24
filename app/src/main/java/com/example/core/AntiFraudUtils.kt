package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlin.random.Random

data class CairoDistrict(
    val nameAr: String,
    val lat: Double,
    val lng: Double,
    val baseDispatchFeeEgp: Int,
    val baseScooterFeeEgp: Int,
    val defaultSlaMinutes: Int,
    val radarX: Float,
    val radarY: Float
)

val CAIRO_DISTRICTS = listOf(
    CairoDistrict("مدينة نصر", 30.0511, 31.3656, 150, 45, 20, 0.72f, 0.34f),
    CairoDistrict("مصر الجديدة", 30.0911, 31.3284, 150, 45, 20, 0.66f, 0.22f),
    CairoDistrict("المهندسين", 30.0588, 31.2022, 160, 50, 22, 0.30f, 0.36f),
    CairoDistrict("الدقي", 30.0385, 31.2121, 155, 45, 20, 0.33f, 0.49f),
    CairoDistrict("المعادي", 29.9602, 31.2569, 175, 55, 25, 0.44f, 0.76f),
    CairoDistrict("التجمع الخامس", 30.0074, 31.4913, 210, 65, 25, 0.86f, 0.56f),
    CairoDistrict("محور 26 يوليو", 30.0444, 31.1350, 220, 70, 25, 0.16f, 0.32f),
    CairoDistrict("الطريق الدائري", 30.0150, 31.3900, 240, 75, 25, 0.78f, 0.66f)
)

object AntiFraudUtils {
    private val phoneRegex = Regex("(\\+?2?0?1[0125][\\s\\-.]?\\d{4}[\\s\\-.]?\\d{4})|(\\b\\d{8,14}\\b)")
    private val linkRegex = Regex("(https?://\\S+|www\\.\\S+|wa\\.me/\\S+|t\\.me/\\S+)", RegexOption.IGNORE_CASE)
    private val safeMapsLinkRegex = Regex("^https://maps\\.google\\.com/\\?q=-?\\d{1,2}\\.\\d{1,8},-?\\d{1,3}\\.\\d{1,8}$")
    private val mapsInTextRegex = Regex("https://maps\\.google\\.com/\\?q=-?\\d{1,2}\\.\\d{1,8},-?\\d{1,3}\\.\\d{1,8}")
    private val whatsappWords = listOf("واتس", "واتساب", "whatsapp", "تليفوني", "رقمي", "بره التطبيق", "خارج التطبيق")

    data class FilterResult(val sanitized: String, val flagged: Boolean)

    fun extractSafeMapsLink(text: String): String? = mapsInTextRegex.find(text)?.value

    fun previewHasBlockedContent(input: String): Boolean {
        val text = input.trim()
        if (text.isEmpty()) return false
        val withoutSafeMaps = mapsInTextRegex.replace(text, " ")
        if (phoneRegex.containsMatchIn(withoutSafeMaps)) return true
        if (linkRegex.containsMatchIn(withoutSafeMaps)) return true
        val lower = withoutSafeMaps.lowercase()
        return whatsappWords.any { lower.contains(it) }
    }

    fun filterChatMessage(input: String): FilterResult {
        var flagged = false
        var text = input.trim()

        // Temporarily preserve verified Nagda Google Maps location pins
        val preservedLinks = mutableListOf<String>()
        text = mapsInTextRegex.replace(text) { match ->
            val url = match.value
            if (safeMapsLinkRegex.matches(url)) {
                val token = "__NAGDA_MAP_${preservedLinks.size}__"
                preservedLinks.add(url)
                token
            } else {
                url
            }
        }

        if (phoneRegex.containsMatchIn(text)) {
            text = phoneRegex.replace(text, " [••• رقم محجوب للحماية •••] ")
            flagged = true
        }
        if (linkRegex.containsMatchIn(text)) {
            text = linkRegex.replace(text, " [••• رابط محجوب للحماية •••] ")
            flagged = true
        }
        val lower = text.lowercase()
        if (whatsappWords.any { lower.contains(it) }) {
            flagged = true
        }

        // Restore verified Google Maps pins
        preservedLinks.forEachIndexed { idx, url ->
            text = text.replace("__NAGDA_MAP_${idx}__", url)
        }
        return FilterResult(text.trim(), flagged)
    }

    fun generateArrivalOtp(): String {
        val code = Random.nextInt(1000, 9999)
        return code.toString()
    }

    fun maskPhone(phone: String?): String {
        val clean = phone?.filter { it.isDigit() }.orEmpty()
        return if (clean.length >= 4) {
            "010••••${clean.takeLast(4)}"
        } else {
            "010••••4821"
        }
    }
}

enum class ScooterProvider(val displayName: String) {
    UBER_SCOOTER("Uber Scooter"),
    FARE_SCOOTER("FareScooter"),
    DIDI_MOTO("DiDi Moto")
}

object ScooterDeepLinker {
    fun buildUri(
        provider: ScooterProvider,
        pickupLat: Double,
        pickupLng: Double,
        dropLat: Double,
        dropLng: Double,
        dropLabel: String
    ): Uri {
        val encodedLabel = Uri.encode("نجدة إيجيبت - $dropLabel")
        return when (provider) {
            ScooterProvider.UBER_SCOOTER -> Uri.parse(
                "https://m.uber.com/ul/?action=setPickup" +
                    "&pickup[latitude]=$pickupLat&pickup[longitude]=$pickupLng" +
                    "&dropoff[latitude]=$dropLat&dropoff[longitude]=$dropLng" +
                    "&dropoff[nickname]=$encodedLabel"
            )
            ScooterProvider.FARE_SCOOTER -> Uri.parse(
                "https://www.fares cooter.eg/ride?from=$pickupLat,$pickupLng&to=$dropLat,$dropLng&note=$encodedLabel"
                    .replace(" ", "")
            )
            ScooterProvider.DIDI_MOTO -> Uri.parse(
                "https://maps.google.com/maps?saddr=$pickupLat,$pickupLng&daddr=$dropLat,$dropLng&dirflg=w"
            )
        }
    }

    fun launchScooter(
        context: Context,
        provider: ScooterProvider,
        districtName: String,
        pickupLabel: String = "موقع الفني الحالي",
        isPartsRunner: Boolean = false
    ): String {
        val district = CAIRO_DISTRICTS.firstOrNull { it.nameAr == districtName } ?: CAIRO_DISTRICTS.first()
        val pickupLat = district.lat + 0.012
        val pickupLng = district.lng - 0.014
        val dropLabel = if (isPartsRunner) "توصيل قطعة غيار - $districtName" else districtName
        val uri = buildUri(provider, pickupLat, pickupLng, district.lat, district.lng, dropLabel)
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "تم فتح ${provider.displayName} مع تعبئة المسار تلقائياً من $pickupLabel إلى $dropLabel"
        } catch (_: Exception) {
            "تم تجهيز رابط ${provider.displayName} للمسار من $pickupLabel إلى $dropLabel"
        }
    }
}
