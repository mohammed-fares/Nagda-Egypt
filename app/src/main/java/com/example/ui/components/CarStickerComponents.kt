package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CarStickerExporter
import com.example.core.QrCodeUtils
import com.example.data.Vehicle
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorderLight
import com.example.ui.theme.MonoWhite
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Exact windshield QR sticker card matching the approved matte-black + emergency-red
 * Nagda Egypt identity with centered "ن" + red "+" logo inside a real high-EC QR code.
 */
@Composable
fun NagdaCarStickerPreview(
    vehicle: Vehicle,
    width: Dp = 264.dp,
    modifier: Modifier = Modifier
) {
    val memberCode = remember(vehicle) { QrCodeUtils.buildPermanentMemberCode(vehicle) }
    val payload = remember(vehicle) { QrCodeUtils.buildVehicleStickerPayload(vehicle) }
    val qrBitmap = remember(payload) {
        QrCodeUtils.generateQrBitmap(
            content = payload,
            sizePx = 640,
            errorCorrection = ErrorCorrectionLevel.H
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(
            color = MonoBlack,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(3.dp, MonoBorderLight),
            shadowElevation = 6.dp,
            modifier = modifier
                .width(width)
                .testTag("nagda_car_sticker_preview")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Red Banner
                Surface(
                    color = EmergencyRed,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "نجدة مصر  |  EMERGENCY",
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = MonoWhite,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 6.dp)
                    )
                }

                // Pure White Center QR Container
                Surface(
                    color = MonoWhite,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width - 76.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "استيكر QR الدائم للسيارة $memberCode",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = "رمز QR للسيارة",
                                    tint = MonoBlack,
                                    modifier = Modifier.size(96.dp)
                                )
                            }

                            // Centered Matte-Black Logo ("ن" + red "+") inside white halo
                            Surface(
                                color = MonoWhite,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(MonoBlack),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "ن",
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 24.sp,
                                        color = MonoWhite,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Text(
                                        text = "+",
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        color = EmergencyRed,
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(top = 0.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = memberCode,
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            letterSpacing = 0.8.sp,
                            color = MonoBlack,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("sticker_member_code")
                        )
                    }
                }

                // Bottom Arabic + English Instructions
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    Text(
                        text = "امسح الكود لتأكيد الوصول أو التواصل مع المالك",
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MonoWhite,
                        textAlign = TextAlign.Center,
                        lineHeight = 15.sp
                    )
                    Text(
                        text = "SCAN FOR ROADSIDE ASSISTANCE",
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 9.sp,
                        color = Color(0xFFD6D6D6),
                        letterSpacing = 0.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun CarStickerGeneratorDialog(
    vehicle: Vehicle,
    onPreviewPublicPortal: (Vehicle) -> Unit,
    onTestIncomingCall: (Vehicle) -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("car_sticker_generator_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "استيكر QR الدائم للسيارة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${vehicle.fullLabel} • ثابت ولا يتغير بتغير الطلب",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    NagdaCarStickerPreview(vehicle = vehicle, width = 258.dp)

                    // Download PNG / PDF for high-res printing
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                CarStickerExporter.savePngToGallery(context, vehicle)
                                    .onSuccess(onNotify)
                                    .onFailure { onNotify("تعذر حفظ الصورة: ${it.localizedMessage}") }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("download_sticker_png_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تحميل PNG", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                CarStickerExporter.savePdfForPrint(context, vehicle)
                                    .onSuccess(onNotify)
                                    .onFailure { onNotify("تعذر إنشاء ملف PDF: ${it.localizedMessage}") }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("download_sticker_pdf_button")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تحميل PDF")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            CarStickerExporter.shareStickerPng(context, vehicle)
                                .onFailure { onNotify("تعذر مشاركة الاستيكر: ${it.localizedMessage}") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("share_sticker_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("مشاركة للطباعة أو واتساب")
                    }

                    // Printing & Vinyl Installation Instructions
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "إرشادات الطباعة والتركيب",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "• يُطبع بمقاس 9 × 12 سم على خامة فينيل مطفي مقاوم للماء وأشعة الشمس (UV-Protected).\n• نظّف الزجاج الخلفي جيداً وجففه قبل اللصق في الزاوية السفلية اليمنى أو اليسرى.\n• يظل نفس الكود ثابتاً لسيارتك لتأكيد وصول الفني أو تواصل الآخرين معك دون كشف رقم هاتفك.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 19.sp
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Live Preview & Test Triggers
                    Text(
                        text = "معاينة وتجربة سريعة للميزات الذكية:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onPreviewPublicPortal(vehicle) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("preview_public_contact_button")
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("معاينة بوابة التواصل الخارجي للمالك")
                    }
                    OutlinedButton(
                        onClick = { onTestIncomingCall(vehicle) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_incoming_sticker_call_button")
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("معاينة شاشة استقبال مكالمة مجهولة")
                    }
                }
            }
        }
    }
}
