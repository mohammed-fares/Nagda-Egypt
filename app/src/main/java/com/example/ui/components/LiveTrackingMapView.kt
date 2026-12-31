package com.example.ui.components

import android.annotation.SuppressLint
import android.os.Build
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.RouteEmerald
import java.util.Locale

private const val TAG = "LiveTrackingMapView"

/**
 * Real interactive OpenStreetMap / CartoDB + Leaflet live tracking map rendered inside a hardened WebView.
 * - Requires ZERO paid Google Maps API key.
 * - Displays real streets (Greater Cairo by default), customer vehicle pin, live moving technician
 *   pin, and route polyline connecting technician -> customer.
 * - Uses native dark/light raster tiles instead of heavy GPU CSS filters to prevent Chromium
 *   renderer crashes on constrained devices/emulators.
 * - Gracefully handles renderer crashes (`onRenderProcessGone`) and network errors by falling
 *   back seamlessly to [CairoStreetMapCanvas] without crashing the app.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LiveTrackingMapView(
    customerLat: Double,
    customerLng: Double,
    technicianLat: Double,
    technicianLng: Double,
    statusBadgeText: String,
    isDelayed: Boolean,
    isArrived: Boolean,
    routeProgress: Float,
    onOpenExternalMaps: () -> Unit,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.45f,
    showRecenterAndExternal: Boolean = true,
    isRouteSimulated: Boolean = true
) {
    var mapFailed by remember { mutableStateOf(false) }
    var pageLoaded by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val startTechLat = remember(customerLat) { customerLat - 0.018 }
    val startTechLng = remember(customerLng) { customerLng - 0.022 }

    val htmlContent = remember(isDarkTheme) {
        buildLeafletTrackingHtml(
            customerLat = customerLat,
            customerLng = customerLng,
            techStartLat = startTechLat,
            techStartLng = startTechLng,
            techCurrentLat = technicianLat,
            techCurrentLng = technicianLng,
            isDark = isDarkTheme
        )
    }

    LaunchedEffect(pageLoaded, mapFailed, technicianLat, technicianLng, customerLat, customerLng, isArrived) {
        if (pageLoaded && !mapFailed) {
            val view = webViewRef ?: return@LaunchedEffect
            val js = String.format(
                Locale.US,
                "if(window.updateNagdaTracking){window.updateNagdaTracking(%.6f,%.6f,%.6f,%.6f,%s);}",
                customerLat,
                customerLng,
                technicianLat,
                technicianLng,
                if (isArrived) "true" else "false"
            )
            runCatching { view.evaluateJavascript(js, null) }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val v = webViewRef
            webViewRef = null
            if (v != null) {
                destroyWebViewSafely(v)
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .testTag("live_tracking_map_container")
    ) {
        if (mapFailed) {
            CairoStreetMapCanvas(
                modifier = Modifier.fillMaxSize(),
                showRoute = true,
                routeProgress = if (isArrived) 1f else routeProgress.coerceIn(0f, 1f),
                routeColor = if (isDelayed) EmergencyRed else RouteEmerald
            )
        } else {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("live_tracking_leaflet_webview"),
                factory = { ctx ->
                    try {
                        WebView(ctx).apply {
                            // Tag immediately so the initial `update` pass does NOT reload the URL twice
                            tag = isDarkTheme
                            // Prefer software compositing inside scrolling Compose LazyColumns to avoid
                            // Chromium renderer GPU crashes on emulators
                            setLayerType(View.LAYER_TYPE_SOFTWARE, null)

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
                            }

                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            @Suppress("DEPRECATION")
                            settings.allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            settings.allowUniversalAccessFromFileURLs = false
                            settings.setSupportZoom(true)
                            settings.builtInZoomControls = false
                            settings.displayZoomControls = false
                            settings.blockNetworkImage = false
                            settings.loadsImagesAutomatically = true
                            isVerticalScrollBarEnabled = false
                            isHorizontalScrollBarEnabled = false

                            // Prevent parent LazyColumn from swallowing pan/zoom gestures on the map
                            setOnTouchListener { v, event ->
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_DOWN,
                                    MotionEvent.ACTION_MOVE -> {
                                        v.parent?.requestDisallowInterceptTouchEvent(true)
                                    }
                                    MotionEvent.ACTION_UP,
                                    MotionEvent.ACTION_CANCEL -> {
                                        v.parent?.requestDisallowInterceptTouchEvent(false)
                                    }
                                }
                                false
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (!mapFailed) {
                                        pageLoaded = true
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        mapFailed = true
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?
                                ): Boolean {
                                    Log.w(
                                        TAG,
                                        "WebView renderer gone (didCrash=${detail?.didCrash()}); falling back to canvas map."
                                    )
                                    pageLoaded = false
                                    mapFailed = true
                                    if (view != null) {
                                        if (webViewRef === view) {
                                            webViewRef = null
                                        }
                                        destroyWebViewSafely(view)
                                    }
                                    // Return true so Chromium does NOT terminate the host app process
                                    return true
                                }
                            }

                            loadDataWithBaseURL(
                                "https://nagda-egypt.local/",
                                htmlContent,
                                "text/html",
                                "UTF-8",
                                null
                            )
                            webViewRef = this
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "Unable to create WebView; falling back to canvas map.", t)
                        mapFailed = true
                        View(ctx)
                    }
                },
                update = { view ->
                    if (view is WebView && !mapFailed && view.tag != isDarkTheme) {
                        view.tag = isDarkTheme
                        pageLoaded = false
                        runCatching {
                            view.loadDataWithBaseURL(
                                "https://nagda-egypt.local/",
                                htmlContent,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }.onFailure {
                            mapFailed = true
                        }
                    }
                },
                onRelease = { view ->
                    if (view is WebView) {
                        if (webViewRef === view) {
                            webViewRef = null
                        }
                        destroyWebViewSafely(view)
                    }
                }
            )
        }

        // Top Floating Status Pill
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shape = RoundedCornerShape(50.dp),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp, start = 12.dp, end = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(if (isDelayed) EmergencyRed else RouteEmerald)
                )
                Text(
                    text = statusBadgeText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Bottom-end honest indicator when GPS coordinates are interpolated from ETA
        if (isRouteSimulated && !isArrived) {
            Surface(
                color = MonoBlack.copy(alpha = 0.78f),
                shape = RoundedCornerShape(50.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = "مسار تقديري حسب الوقت المتبقي",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonoWhite,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        if (showRecenterAndExternal) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = CircleShape,
                    shadowElevation = 4.dp,
                    onClick = onOpenExternalMaps,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("active_open_map_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = "فتح خرائط Google",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (!mapFailed) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = CircleShape,
                        shadowElevation = 4.dp,
                        onClick = {
                            runCatching {
                                webViewRef?.evaluateJavascript(
                                    "if(window.recenterNagdaMap){window.recenterNagdaMap();}",
                                    null
                                )
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("recenter_live_map_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = "إعادة تمركز الخريطة",
                                tint = RouteEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun destroyWebViewSafely(webView: WebView) {
    runCatching {
        webView.stopLoading()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.clearHistory()
        webView.removeAllViews()
        webView.destroy()
    }
}

private fun buildLeafletTrackingHtml(
    customerLat: Double,
    customerLng: Double,
    techStartLat: Double,
    techStartLng: Double,
    techCurrentLat: Double,
    techCurrentLng: Double,
    isDark: Boolean
): String {
    val tileUrl = if (isDark) {
        "https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png"
    } else {
        "https://{s}.basemaps.cartocdn.com/light_all/{z}/{x}/{y}{r}.png"
    }
    val bg = if (isDark) "#111216" else "#EEF1F5"
    return String.format(
        Locale.US,
        """
        <!DOCTYPE html>
        <html lang="ar" dir="rtl">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" crossorigin="" />
          <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js" crossorigin=""></script>
          <style>
            html, body, #map { margin: 0; padding: 0; width: 100%%; height: 100%%; background: %s; overflow: hidden; }
            .leaflet-control-attribution { font-size: 9px !important; opacity: 0.7; }
            .pin-customer {
              width: 22px; height: 22px; border-radius: 50%%;
              background: #E52D27; border: 3px solid #FFFFFF;
              box-shadow: 0 0 0 4px rgba(229,45,39,0.28);
            }
            .pin-tech {
              width: 28px; height: 28px; border-radius: 50%%;
              background: #0E9F6E; border: 3px solid #FFFFFF;
              color: #FFFFFF; font-size: 14px; font-weight: 900;
              display: flex; align-items: center; justify-content: center;
              box-shadow: 0 0 0 4px rgba(14,159,110,0.26);
            }
          </style>
        </head>
        <body>
          <div id="map"></div>
          <script>
            (function() {
              if (typeof L === 'undefined') { return; }
              var cLat = %.6f, cLng = %.6f;
              var tLat = %.6f, tLng = %.6f;
              var map = L.map('map', {
                zoomControl: false,
                attributionControl: true,
                zoomAnimation: false,
                fadeAnimation: false,
                markerZoomAnimation: false,
                preferCanvas: true
              }).setView([(cLat+tLat)/2, (cLng+tLng)/2], 14);
              L.tileLayer('%s', {
                maxZoom: 19,
                subdomains: 'abcd',
                attribution: '&copy; OSM &copy; CARTO'
              }).addTo(map);

              var customerIcon = L.divIcon({ className: '', html: '<div class="pin-customer"></div>', iconSize: [22, 22], iconAnchor: [11, 11] });
              var techIcon = L.divIcon({ className: '', html: '<div class="pin-tech">ن</div>', iconSize: [28, 28], iconAnchor: [14, 14] });

              var customerMarker = L.marker([cLat, cLng], { icon: customerIcon }).addTo(map).bindTooltip('موقع سيارتك', { direction: 'top', offset: [0,-12] });
              var techMarker = L.marker([tLat, tLng], { icon: techIcon }).addTo(map).bindTooltip('الفني في الطريق', { direction: 'top', offset: [0,-14] });

              function buildCurvedRoute(lat1, lng1, lat2, lng2) {
                var mid1Lat = lat1 + (lat2 - lat1) * 0.35 + (lng2 - lng1) * 0.08;
                var mid1Lng = lng1 + (lng2 - lng1) * 0.32 - (lat2 - lat1) * 0.06;
                var mid2Lat = lat1 + (lat2 - lat1) * 0.68 - (lng2 - lng1) * 0.04;
                var mid2Lng = lng1 + (lng2 - lng1) * 0.72 + (lat2 - lat1) * 0.04;
                return [[lat1, lng1], [mid1Lat, mid1Lng], [mid2Lat, mid2Lng], [lat2, lng2]];
              }

              var fullPath = buildCurvedRoute(%.6f, %.6f, cLat, cLng);
              L.polyline(fullPath, { color: '#9CA3AF', weight: 4, opacity: 0.45, dashArray: '6, 8' }).addTo(map);
              var activeLine = L.polyline(buildCurvedRoute(tLat, tLng, cLat, cLng), { color: '#10B981', weight: 5, opacity: 0.95 }).addTo(map);

              var bounds = L.latLngBounds([[cLat, cLng], [tLat, tLng]]).pad(0.32);
              map.fitBounds(bounds, { animate: false });

              window.updateNagdaTracking = function(newCLat, newCLng, newTLat, newTLng, arrived) {
                customerMarker.setLatLng([newCLat, newCLng]);
                techMarker.setLatLng([newTLat, newTLng]);
                if (arrived) {
                  activeLine.setLatLngs([[newCLat, newCLng], [newCLat, newCLng]]);
                  techMarker.setTooltipContent('وصل الفني');
                } else {
                  activeLine.setLatLngs(buildCurvedRoute(newTLat, newTLng, newCLat, newCLng));
                }
              };

              window.recenterNagdaMap = function() {
                var b = L.latLngBounds([customerMarker.getLatLng(), techMarker.getLatLng()]).pad(0.32);
                map.fitBounds(b, { animate: false });
              };
            })();
          </script>
        </body>
        </html>
        """.trimIndent(),
        bg,
        customerLat,
        customerLng,
        techCurrentLat,
        techCurrentLng,
        tileUrl,
        techStartLat,
        techStartLng
    )
}
