package com.example.core

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

data class ObdPairedDevice(
    val name: String,
    val address: String,
    val isLikelyObd: Boolean
)

data class ObdScanResult(
    val deviceName: String,
    val dtcCodes: List<String>,
    val coolantTempC: Int?,
    val rpm: Int?,
    val speedKmh: Int?,
    val rawSummary: String
)

object ObdBluetoothHelper {

    private val obdKeywords = listOf("obd", "elm", "vgate", "konnwei", "icar", "scan", "car", "auto", "btlink")

    @SuppressLint("MissingPermission")
    fun listPairedDevices(context: Context): Result<List<ObdPairedDevice>> {
        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter: BluetoothAdapter = manager?.adapter
                ?: return Result.failure(IllegalStateException("هذا الجهاز لا يدعم البلوتوث."))

            if (!adapter.isEnabled) {
                return Result.failure(IllegalStateException("البلوتوث مغلق حالياً. يرجى تفعيله من إعدادات الهاتف."))
            }

            val devices = adapter.bondedDevices
                ?.map { device: BluetoothDevice ->
                    val safeName = try {
                        device.name ?: "جهاز بلوتوث غير مسمى"
                    } catch (_: SecurityException) {
                        "جهاز بلوتوث مقترن"
                    }
                    val likely = obdKeywords.any { safeName.lowercase().contains(it) }
                    ObdPairedDevice(safeName, device.address, likely)
                }
                ?.sortedByDescending { it.isLikelyObd }
                .orEmpty()

            Result.success(devices)
        } catch (se: SecurityException) {
            Result.failure(IllegalStateException("يرجى منح صلاحية البلوتوث أولاً للبحث عن قطعة الفحص."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun readElm327Snapshot(context: Context, address: String): Result<ObdScanResult> =
        withContext(Dispatchers.IO) {
            var socket: android.bluetooth.BluetoothSocket? = null
            try {
                val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                val adapter = manager?.adapter
                    ?: return@withContext Result.failure(IllegalStateException("محول البلوتوث غير متاح."))
                val device = adapter.getRemoteDevice(address)
                val deviceName = try { device.name ?: address } catch (_: SecurityException) { address }

                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                adapter.cancelDiscovery()
                socket.connect()

                val input = socket.inputStream
                val output = socket.outputStream

                sendAtCommand(output, input, "ATZ")
                sendAtCommand(output, input, "ATE0")
                sendAtCommand(output, input, "ATSP0")

                val tempRaw = sendAtCommand(output, input, "0105")
                val rpmRaw = sendAtCommand(output, input, "010C")
                val speedRaw = sendAtCommand(output, input, "010D")
                val dtcRaw = sendAtCommand(output, input, "03")

                val tempC = parseCoolantTemp(tempRaw)
                val rpm = parseRpm(rpmRaw)
                val speed = parseSpeed(speedRaw)
                val dtcs = parseDtcs(dtcRaw)

                val summary = buildString {
                    append("قراءة OBD2 من $deviceName")
                    if (dtcs.isNotEmpty()) append(" • أكواد الأعطال: ${dtcs.joinToString(", ")}")
                    else append(" • لا توجد أكواد أعطال مخزنة")
                    tempC?.let { append(" • حرارة المحرك: ${it}°م") }
                    rpm?.let { append(" • RPM: $it") }
                    speed?.let { append(" • السرعة: $it كم/س") }
                }

                Result.success(
                    ObdScanResult(
                        deviceName = deviceName,
                        dtcCodes = dtcs,
                        coolantTempC = tempC,
                        rpm = rpm,
                        speedKmh = speed,
                        rawSummary = summary
                    )
                )
            } catch (e: SecurityException) {
                Result.failure(IllegalStateException("تم رفض صلاحية البلوتوث. يرجى السماح بالوصول لإتمام الفحص."))
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException("تعذر الاتصال بقطعة الفحص OBD2 عبر البلوتوث. تأكد من تشغيل الكونتاكت واقتراب القطعة.")
                )
            } finally {
                try { socket?.close() } catch (_: Exception) {}
            }
        }

    private fun sendAtCommand(output: OutputStream, input: InputStream, cmd: String): String {
        output.write("$cmd\r".toByteArray(Charsets.US_ASCII))
        output.flush()
        val sb = StringBuilder()
        val buffer = ByteArray(128)
        val deadline = System.currentTimeMillis() + 1800L
        while (System.currentTimeMillis() < deadline) {
            if (input.available() > 0) {
                val read = input.read(buffer)
                if (read > 0) {
                    val chunk = String(buffer, 0, read, Charsets.US_ASCII)
                    sb.append(chunk)
                    if (chunk.contains(">")) break
                }
            } else {
                Thread.sleep(60)
            }
        }
        return sb.toString().replace("\r", " ").replace("\n", " ").replace(">", "").trim()
    }

    private fun parseHexBytes(raw: String, prefix: String): List<Int> {
        val clean = raw.replace(" ", "").uppercase()
        val idx = clean.indexOf(prefix)
        if (idx < 0) return emptyList()
        val hexPart = clean.substring(idx + prefix.length)
        return hexPart.chunked(2).mapNotNull { it.toIntOrNull(16) }
    }

    private fun parseCoolantTemp(raw: String): Int? {
        val bytes = parseHexBytes(raw, "4105")
        return bytes.firstOrNull()?.minus(40)
    }

    private fun parseRpm(raw: String): Int? {
        val bytes = parseHexBytes(raw, "410C")
        return if (bytes.size >= 2) ((bytes[0] * 256) + bytes[1]) / 4 else null
    }

    private fun parseSpeed(raw: String): Int? {
        val bytes = parseHexBytes(raw, "410D")
        return bytes.firstOrNull()
    }

    private fun parseDtcs(raw: String): List<String> {
        val bytes = parseHexBytes(raw, "43")
        if (bytes.size < 2) return emptyList()
        val codes = mutableListOf<String>()
        val letters = arrayOf('P', 'C', 'B', 'U')
        for (i in 0 until bytes.size - 1 step 2) {
            val a = bytes[i]
            val b = bytes[i + 1]
            if (a == 0 && b == 0) continue
            val letter = letters[(a shr 6) and 0x03]
            val d1 = (a shr 4) and 0x03
            val d2 = a and 0x0F
            val d3 = (b shr 4) and 0x0F
            val d4 = b and 0x0F
            codes.add("$letter$d1${d2.toString(16).uppercase()}${d3.toString(16).uppercase()}${d4.toString(16).uppercase()}")
        }
        return codes.distinct()
    }

    val commonCairoObdCodes = listOf(
        "P0300" to "عدم انتظام احتراق عشوائي (Misfire)",
        "P0171" to "خليط الوقود فقير (System Too Lean)",
        "P0420" to "انخفاض كفاءة علبة البيئة (Catalyst)",
        "P0118" to "حساس حرارة المحرك (Coolant High)",
        "P0562" to "جهد البطارية/الدينامو منخفض",
        "P0335" to "حساس الكرنك (Crankshaft Sensor)"
    )
}
