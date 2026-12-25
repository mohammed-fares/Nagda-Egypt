package com.example.core

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.SosRequest
import com.example.data.Vehicle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.math.abs

data class ParsedArrivalQr(
    val ticketId: String?,
    val otp: String
)

/**
 * Public-safe vehicle metadata decoded from a permanent windshield QR sticker.
 * Deliberately excludes owner name, phone number, and license plate for privacy.
 */
data class ParsedVehicleSticker(
    val memberCode: String,
    val brandModel: String,
    val color: String,
    val year: Int
)

object QrCodeUtils {

    private const val SOS_PREFIX = "NAGDA-SOS:"
    private const val VEHICLE_PREFIX = "NAGDA-CAR:"

    fun buildPermanentMemberCode(vehicle: Vehicle): String {
        val seed = "${vehicle.id}|${vehicle.plateNumber}|${vehicle.brand}|${vehicle.model}|${vehicle.year}"
        val suffix = (abs(seed.hashCode()) % 9000) + 1000
        return "NGD-EG-2026-$suffix"
    }

    fun buildArrivalQrPayload(ticket: SosRequest): String {
        return "$SOS_PREFIX${ticket.id}:${ticket.arrivalOtp}"
    }

    /**
     * Permanent QR payload tied to the car rather than an individual SOS request.
     * Contains only non-sensitive vehicle descriptors plus the permanent member code.
     */
    fun buildVehicleStickerPayload(vehicle: Vehicle): String {
        val memberCode = buildPermanentMemberCode(vehicle)
        val safeBrandModel = "${vehicle.brand.trim()} ${vehicle.model.trim()}"
            .replace(":", " ")
            .replace("|", " ")
            .trim()
        val safeColor = (vehicle.color?.trim().takeUnless { it.isNullOrEmpty() } ?: "لون غير محدد")
            .replace(":", " ")
            .replace("|", " ")
        return "$VEHICLE_PREFIX$memberCode|$safeBrandModel|$safeColor|${vehicle.year}"
    }

    fun parseVehicleStickerPayload(rawValue: String): ParsedVehicleSticker? {
        val clean = rawValue.trim()
        if (!clean.startsWith(VEHICLE_PREFIX)) return null
        val body = clean.removePrefix(VEHICLE_PREFIX)
        val pipeParts = body.split("|")
        if (pipeParts.size >= 4) {
            return ParsedVehicleSticker(
                memberCode = pipeParts[0].trim().ifBlank { "NGD-EG-2026" },
                brandModel = pipeParts[1].trim().ifBlank { "سيارة مسجلة" },
                color = pipeParts[2].trim().ifBlank { "غير محدد" },
                year = pipeParts[3].trim().toIntOrNull() ?: 2022
            )
        }
        // Backward compatibility with older colon-delimited stickers
        val colonParts = body.split(":")
        if (colonParts.size >= 3) {
            return ParsedVehicleSticker(
                memberCode = "NGD-EG-2026",
                brandModel = "${colonParts.getOrNull(1).orEmpty()} ${colonParts.getOrNull(2).orEmpty()}".trim()
                    .ifBlank { "سيارة مسجلة" },
                color = "غير محدد",
                year = 2022
            )
        }
        return null
    }

    fun parseArrivalQrPayload(rawValue: String): ParsedArrivalQr? {
        val clean = rawValue.trim()
        if (clean.startsWith(SOS_PREFIX)) {
            val parts = clean.removePrefix(SOS_PREFIX).split(":")
            if (parts.size >= 2) {
                val id = parts[0].trim().takeIf { it.isNotEmpty() }
                val otp = parts[1].trim().filter(Char::isDigit).take(4)
                if (otp.length == 4) {
                    return ParsedArrivalQr(ticketId = id, otp = otp)
                }
            }
        }
        val bareDigits = clean.filter(Char::isDigit)
        return if (clean.length == 4 && bareDigits.length == 4) {
            ParsedArrivalQr(ticketId = null, otp = bareDigits)
        } else {
            null
        }
    }

    fun generateQrBitmap(
        content: String,
        sizePx: Int = 512,
        errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.H
    ): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to errorCorrection,
                EncodeHintType.MARGIN to 1
            )
            val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        } catch (_: Exception) {
            null
        }
    }
}
