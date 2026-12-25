package com.example.auth

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorderLight
import com.example.ui.theme.MonoNeutralGray
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.MonoSoftGray
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft

/**
 * Screen 3 — PermissionsScreen (تفعيل صلاحيات التطبيق)
 * Requests real Android runtime permissions via native launchers paired with Switch toggles.
 */
@Composable
fun PermissionsScreen(
    onBack: () -> Unit,
    onFinishOnboarding: () -> Unit
) {
    val context = LocalContext.current

    fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    var gpsGranted by remember {
        mutableStateOf(
            isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
                isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }
    var notificationsGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                isGranted(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                true
            }
        )
    }
    var cameraGranted by remember { mutableStateOf(isGranted(Manifest.permission.CAMERA)) }

    val gpsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        gpsGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    val notificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
    }

    BackHandler(onBack = onBack)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MonoOffWhite)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .widthIn(max = 480.dp)
                    .align(Alignment.Center)
            ) {
                // Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("permissions_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "رجوع",
                                tint = MonoBlack
                            )
                        }
                        Text(
                            text = "تفعيل صلاحيات التطبيق",
                            style = MaterialTheme.typography.titleLarge,
                            color = MonoBlack,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "لضمان أسرع استجابة وأفضل أداء للمنظومة",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MonoNeutralGray,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 3 Permission Cards
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PermissionToggleCard(
                        title = "تحديد الموقع الجغرافي (GPS)",
                        description = "للوصول لموقعك بدقة على الطريق في القاهرة الكبرى",
                        icon = Icons.Rounded.LocationOn,
                        checked = gpsGranted,
                        testTag = "switch_permission_gps",
                        onToggle = { wantEnable ->
                            if (wantEnable) {
                                gpsLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            } else {
                                gpsGranted = false
                            }
                        }
                    )

                    PermissionToggleCard(
                        title = "الإشعارات الفورية",
                        description = "لمتابعة حالة الطلب واستقبال تنبيهات الطوارئ",
                        icon = Icons.Rounded.Notifications,
                        checked = notificationsGranted,
                        testTag = "switch_permission_notifications",
                        onToggle = { wantEnable ->
                            if (wantEnable) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    notificationsGranted = true
                                }
                            } else {
                                notificationsGranted = false
                            }
                        }
                    )

                    PermissionToggleCard(
                        title = "الكاميرا والملفات",
                        description = "لتصوير الأعطال والتشخيص بالذكاء الاصطناعي",
                        icon = Icons.Rounded.CameraAlt,
                        checked = cameraGranted,
                        testTag = "switch_permission_camera",
                        onToggle = { wantEnable ->
                            if (wantEnable) {
                                cameraLauncher.launch(Manifest.permission.CAMERA)
                            } else {
                                cameraGranted = false
                            }
                        }
                    )
                }

                // Bottom Wide Matte-Black CTA
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    Button(
                        onClick = onFinishOnboarding,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MonoBlack,
                            contentColor = MonoWhite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("start_using_app_button")
                    ) {
                        Text(
                            text = "ابدأ الاستخدام الآن",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionToggleCard(
    title: String,
    description: String,
    icon: ImageVector,
    checked: Boolean,
    testTag: String,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        color = MonoWhite,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (checked) 1.4.dp else 1.dp, if (checked) RouteEmerald else MonoBorderLight),
        shadowElevation = if (checked) 2.dp else 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        color = if (checked) RouteEmeraldSoft else MonoSoftGray,
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) RouteEmeraldDark else MonoBlack,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MonoBlack,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MonoNeutralGray
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MonoWhite,
                    checkedTrackColor = RouteEmerald,
                    uncheckedThumbColor = MonoWhite,
                    uncheckedTrackColor = MonoSoftGray,
                    uncheckedBorderColor = MonoNeutralGray.copy(alpha = 0.6f)
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
