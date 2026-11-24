package com.soluna.weather.ui.components

import android.annotation.SuppressLint
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RainRadarCard(
    latitude: Double,
    longitude: Double,
    locationName: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val latStr = String.format(Locale.US, "%.4f", latitude)
    val lonStr = String.format(Locale.US, "%.4f", longitude)
    val tileTheme = if (isDark) "dark_all" else "rastertiles/voyager"

    val html = """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
            <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
            <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
            <style>
                html, body, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: #10203a; }
                #hud {
                    position: absolute; bottom: 8px; left: 8px; z-index: 999;
                    background: rgba(15, 28, 52, 0.72); color: #fff;
                    padding: 5px 10px; border-radius: 14px; font-family: sans-serif; font-size: 11px;
                    border: 1px solid rgba(255,255,255,0.28);
                }
            </style>
        </head>
        <body>
            <div id="map"></div>
            <div id="hud">Đang tải Radar RainViewer...</div>
            <script>
                const map = L.map('map', { zoomControl: false, attributionControl: false }).setView([$latStr, $lonStr], 8);
                L.tileLayer('https://{s}.basemaps.cartocdn.com/$tileTheme/{z}/{x}/{y}{r}.png', { maxZoom: 16 }).addTo(map);
                L.circleMarker([$latStr, $lonStr], { radius: 6, color: '#fff', fillColor: '#53CCF8', fillOpacity: 1, weight: 2 }).addTo(map);

                let frames = [];
                let layers = [];
                let idx = 0;

                fetch('https://api.rainviewer.com/public/weather-maps.json')
                    .then(r => r.json())
                    .then(data => {
                        const host = data.host;
                        frames = [...data.radar.past, ...(data.radar.nowcast || [])];
                        layers = frames.map(f => L.tileLayer(host + f.path + '/256/{z}/{x}/{y}/2/1_1.png', { opacity: 0 }));
                        layers.forEach(l => l.addTo(map));
                        if (layers.length > 0) {
                            setInterval(() => {
                                layers.forEach((l, i) => l.setOpacity(i === idx ? 0.68 : 0));
                                const d = new Date(frames[idx].time * 1000);
                                const hh = String(d.getHours()).padStart(2, '0');
                                const mm = String(d.getMinutes()).padStart(2, '0');
                                document.getElementById('hud').innerText = 'Radar mưa trực tiếp • ' + hh + ':' + mm;
                                idx = (idx + 1) % layers.length;
                            }, 900);
                        }
                    })
                    .catch(() => {
                        document.getElementById('hud').innerText = 'Không thể tải dữ liệu radar';
                    });
            </script>
        </body>
        </html>
    """.trimIndent()

    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Radar mưa trực tiếp",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$locationName • RainViewer",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(10.dp))
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        loadDataWithBaseURL("https://soluna.local/", html, "text/html", "UTF-8", null)
                    }
                },
                update = { webView ->
                    if (webView.tag != "$latStr,$lonStr,$isDark") {
                        webView.tag = "$latStr,$lonStr,$isDark"
                        webView.loadDataWithBaseURL("https://soluna.local/", html, "text/html", "UTF-8", null)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
        }
    }
}
