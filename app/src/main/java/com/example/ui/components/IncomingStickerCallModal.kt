package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.StickerAlertNotifier
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite

/**
 * Urgent modal presented to the car owner when a bystander initiates an anonymous
 * call via the car's windshield QR sticker. Zero caller personal data is displayed.
 */
@Composable
fun IncomingStickerCallModal(
    vehicleLabel: String,
    memberCode: String,
    onQuickReplyTwoMinutes: () -> Unit,
    onMuteTemporarily: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var answeredCall by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            answeredCall = true
        }
    }

    LaunchedEffect(Unit) {
        StickerAlertNotifier.playAlertToneAndVibrate(context, isCallRing = true)
    }

    BackHandler { onDismiss() }

    if (answeredCall) {
        AnonymousVoiceCallScreen(
            vehicleLabel = vehicleLabel,
            memberCode = memberCode,
            isIncomingOwnerView = true,
            onEndCall = onDismiss
        )
        return
    }

    Surface(
        color = MonoBlack,
        modifier = Modifier
            .fillMaxSize()
            .testTag("incoming_sticker_call_modal")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 36.dp)
            ) {
                Surface(
                    color = EmergencyRed,
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = "مكالمة عاجلة من استيكر السيارة",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(MonoWhite.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                        tint = MonoWhite,
                        modifier = Modifier.size(54.dp)
                    )
                }

                Text(
                    text = vehicleLabel,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MonoWhite,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "كود الاستيكر: $memberCode",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonoWhite.copy(alpha = 0.72f)
                )

                Surface(
                    color = MonoWhite.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MonoWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "متصل مجهول الهوية بجانب سيارتك — رقمك محمي بالكامل",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonoWhite,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Exact 3 Owner Response Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            answeredCall = true
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MonoWhite,
                        contentColor = MonoBlack
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("answer_sticker_call_button")
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("رد على المكالمة", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onQuickReplyTwoMinutes,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MonoWhite.copy(alpha = 0.16f),
                        contentColor = MonoWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("quick_reply_two_min_button")
                ) {
                    Icon(Icons.Rounded.Reply, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("رد سريع: أنا قادم خلال دقيقتين", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onMuteTemporarily,
                    border = BorderStroke(1.dp, MonoWhite.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("mute_sticker_alerts_button")
                ) {
                    Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تجاهل / كتم التنبيهات مؤقتاً", color = MonoWhite)
                }
            }
        }
    }
}
