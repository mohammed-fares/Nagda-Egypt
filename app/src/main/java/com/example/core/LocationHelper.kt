package com.example.core

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import kotlin.math.abs

data class DetectedLocation(
    val latitude: Double,
    val longitude: Double,
    val nearestDistrict: String,
    val mapsUrl: String,
    val accuracyMeters: Float? = null
)

object LocationHelper {

    fun buildGoogleMapsUrl(lat: Double, lng: Double): String =
        "https://maps.google.com/?q=$lat,$lng"

    fun nearestCairoDistrict(lat: Double, lng: Double): String {
        val closest = CAIRO_DISTRICTS.minByOrNull { district ->
            val dLat = district.lat - lat
            val dLng = district.lng - lng
            dLat * dLat + dLng * dLng
        }
        return closest?.nameAr ?: CAIRO_DISTRICTS.first().nameAr
    }

    @SuppressLint("MissingPermission")
    fun getBestLastKnownLocation(context: Context): DetectedLocation? {
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            var best: Location? = null
            for (provider in providers) {
                if (lm.isProviderEnabled(provider)) {
                    val candidate = try {
                        lm.getLastKnownLocation(provider)
                    } catch (_: SecurityException) {
                        null
                    }
                    if (candidate != null && (best == null || candidate.accuracy < best.accuracy)) {
                        best = candidate
                    }
                }
            }
            best?.let { loc ->
                val isNearEgypt = abs(loc.latitude - 30.04) < 8.0 && abs(loc.longitude - 31.23) < 8.0
                val district = if (isNearEgypt) {
                    nearestCairoDistrict(loc.latitude, loc.longitude)
                } else {
                    CAIRO_DISTRICTS.first().nameAr
                }
                DetectedLocation(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    nearestDistrict = district,
                    mapsUrl = buildGoogleMapsUrl(loc.latitude, loc.longitude),
                    accuracyMeters = loc.accuracy
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun openInGoogleMaps(context: Context, lat: Double, lng: Double, label: String): Boolean {
        return try {
            val encoded = Uri.encode(label)
            val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encoded)")
            val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(buildGoogleMapsUrl(lat, lng))).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun openUrl(context: Context, url: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareLocation(context: Context, lat: Double, lng: Double, district: String, landmark: String): Boolean {
        return try {
            val url = buildGoogleMapsUrl(lat, lng)
            val body = "موقع سيارتي في نجدة إيجيبت ($district${if (landmark.isNotBlank()) " - $landmark" else ""}):\n$url"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(intent, "مشاركة موقع السيارة").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
