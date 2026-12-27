package com.example.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.Vehicle
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

object CarStickerExporter {

    private const val STICKER_WIDTH = 1200
    private const val STICKER_HEIGHT = 1560

    /**
     * Renders a print-ready high-resolution windshield sticker matching the approved
     * Nagda Egypt matte-black + emergency-red identity with centered "ن" + red "+" logo.
     */
    fun renderHighResStickerBitmap(context: Context, vehicle: Vehicle): Bitmap {
        val memberCode = QrCodeUtils.buildPermanentMemberCode(vehicle)
        val payload = QrCodeUtils.buildVehicleStickerPayload(vehicle)

        val bitmap = Bitmap.createBitmap(STICKER_WIDTH, STICKER_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val cairoBase = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
        val cairoBold = loadCairoTypeface(context, 700, Typeface.BOLD, cairoBase)
        val cairoExtraBold = loadCairoTypeface(context, 800, Typeface.BOLD, cairoBase)
        val cairoMedium = loadCairoTypeface(context, 500, Typeface.NORMAL, cairoBase)

        val outerRect = RectF(28f, 28f, STICKER_WIDTH - 28f, STICKER_HEIGHT - 28f)
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111111")
            style = Paint.Style.FILL
        }
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0E0E0")
            style = Paint.Style.STROKE
            strokeWidth = 14f
        }
        canvas.drawRoundRect(outerRect, 84f, 84f, framePaint)
        canvas.drawRoundRect(outerRect, 84f, 84f, rimPaint)

        // Top Red Emergency Banner
        val bannerRect = RectF(86f, 90f, STICKER_WIDTH - 86f, 218f)
        val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E53935")
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(bannerRect, 34f, 34f, redPaint)

        val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 58f
            typeface = cairoExtraBold
            textAlign = Paint.Align.CENTER
        }
        val bannerBounds = Rect()
        val bannerTitle = "نجدة مصر  |  EMERGENCY"
        bannerTextPaint.getTextBounds(bannerTitle, 0, bannerTitle.length, bannerBounds)
        canvas.drawText(
            bannerTitle,
            STICKER_WIDTH / 2f,
            bannerRect.centerY() + bannerBounds.height() / 2f - 4f,
            bannerTextPaint
        )

        // Center Pure White QR Container
        val whiteCardRect = RectF(86f, 256f, STICKER_WIDTH - 86f, 1264f)
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(whiteCardRect, 54f, 54f, whiteCardRectPaint(whitePaint))

        // Real ZXing High Error-Correction QR Code
        val qrSize = 860
        val qrBitmap = QrCodeUtils.generateQrBitmap(
            content = payload,
            sizePx = qrSize,
            errorCorrection = ErrorCorrectionLevel.H
        )
        val qrLeft = (STICKER_WIDTH - qrSize) / 2f
        val qrTop = 294f
        if (qrBitmap != null) {
            canvas.drawBitmap(qrBitmap, qrLeft, qrTop, Paint(Paint.FILTER_BITMAP_FLAG))
        }

        // Centered Matte Black Square Logo ("ن" + small red "+")
        val logoSize = 186f
        val logoLeft = (STICKER_WIDTH - logoSize) / 2f
        val logoTop = qrTop + (qrSize - logoSize) / 2f
        val logoHalo = RectF(logoLeft - 18f, logoTop - 18f, logoLeft + logoSize + 18f, logoTop + logoSize + 18f)
        canvas.drawRoundRect(logoHalo, 44f, 44f, whitePaint)

        val logoRect = RectF(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize)
        canvas.drawRoundRect(logoRect, 38f, 38f, framePaint)

        val noonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 128f
            typeface = cairoExtraBold
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("ن", logoRect.centerX(), logoRect.centerY() + 44f, noonPaint)

        val plusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E53935")
            textSize = 62f
            typeface = cairoExtraBold
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("+", logoRect.centerX(), logoRect.top + 64f, plusPaint)

        // Permanent Membership Code under QR inside White Card
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111111")
            textSize = 54f
            typeface = cairoBold
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.06f
        }
        canvas.drawText(memberCode, STICKER_WIDTH / 2f, 1222f, codePaint)

        // Footer Arabic & English Callout
        val footerArPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = cairoBold
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "امسح الكود لتأكيد الوصول أو التواصل مع المالك",
            STICKER_WIDTH / 2f,
            1374f,
            footerArPaint
        )

        val footerEnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6D6D6")
            textSize = 31f
            typeface = cairoMedium
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText(
            "SCAN FOR ROADSIDE ASSISTANCE",
            STICKER_WIDTH / 2f,
            1444f,
            footerEnPaint
        )

        return bitmap
    }

    private fun whiteCardRectPaint(paint: Paint): Paint = paint

    fun savePngToGallery(context: Context, vehicle: Vehicle): Result<String> {
        return try {
            val bitmap = renderHighResStickerBitmap(context, vehicle)
            val fileName = "nagda_sticker_${QrCodeUtils.buildPermanentMemberCode(vehicle)}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NagdaEgypt")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("تعذر إنشاء ملف الصورة"))
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success("تم حفظ الاستيكر عالي الجودة (PNG) في المعرض بنجاح")
            } else {
                val cacheFile = writeCachePng(context, bitmap, fileName)
                shareFile(context, cacheFile, "image/png", "حفظ ومشاركة استيكر نجدة مصر PNG")
                Result.success("تم تجهيز الاستيكر (PNG) للمشاركة أو الحفظ")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun savePdfForPrint(context: Context, vehicle: Vehicle): Result<String> {
        return try {
            val bitmap = renderHighResStickerBitmap(context, vehicle)
            val memberCode = QrCodeUtils.buildPermanentMemberCode(vehicle)
            val fileName = "nagda_sticker_$memberCode.pdf"

            val document = PdfDocument()
            // Print-ready A5-proportioned sticker page (420x595 pt)
            val pageInfo = PdfDocument.PageInfo.Builder(420, 595, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val dstRect = RectF(32f, 36f, 388f, 498f)
            canvas.drawBitmap(bitmap, null, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))

            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#444444")
                textSize = 11f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Print on UV-resistant matte vinyl (9x12 cm) • Apply on rear windshield", 210f, 536f, notePaint)
            canvas.drawText("Permanent Vehicle Code: $memberCode", 210f, 558f, notePaint)
            document.finishPage(page)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NagdaEgypt")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: run {
                        document.close()
                        return Result.failure(IllegalStateException("تعذر إنشاء ملف PDF"))
                    }
                resolver.openOutputStream(uri)?.use { out ->
                    document.writeTo(out)
                }
                document.close()
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success("تم حفظ ملف الطباعة (PDF) في التنزيلات بنجاح")
            } else {
                val folder = File(context.cacheDir, "stickers").apply { mkdirs() }
                val file = File(folder, fileName)
                FileOutputStream(file).use { out -> document.writeTo(out) }
                document.close()
                shareFile(context, file, "application/pdf", "مشاركة استيكر نجدة مصر PDF")
                Result.success("تم تجهيز ملف الطباعة (PDF) للمشاركة")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareStickerPng(context: Context, vehicle: Vehicle): Result<Unit> {
        return try {
            val bitmap = renderHighResStickerBitmap(context, vehicle)
            val fileName = "nagda_sticker_${QrCodeUtils.buildPermanentMemberCode(vehicle)}.png"
            val file = writeCachePng(context, bitmap, fileName)
            shareFile(context, file, "image/png", "مشاركة استيكر نجدة مصر للطباعة")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeCachePng(context: Context, bitmap: Bitmap, fileName: String): File {
        val folder = File(context.cacheDir, "stickers").apply { mkdirs() }
        val file = File(folder, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun loadCairoTypeface(
        context: Context,
        axisWeight: Int,
        fallbackStyle: Int,
        fallbackBase: Typeface
    ): Typeface {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val font = android.graphics.fonts.Font.Builder(context.resources, R.font.cairo)
                    .setWeight(axisWeight)
                    .setFontVariationSettings("'wght' $axisWeight")
                    .build()
                val family = android.graphics.fonts.FontFamily.Builder(font).build()
                Typeface.CustomFallbackBuilder(family)
                    .setStyle(android.graphics.fonts.FontStyle(axisWeight, android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT))
                    .build()
            } else {
                Typeface.create(fallbackBase, fallbackStyle)
            }
        } catch (_: Exception) {
            Typeface.create(fallbackBase, fallbackStyle)
        }
    }
}
