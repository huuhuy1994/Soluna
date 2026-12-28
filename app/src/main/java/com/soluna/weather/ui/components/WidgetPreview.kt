package com.soluna.weather.ui.components

import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import com.soluna.weather.widget.WidgetCatalog
import com.soluna.weather.widget.WidgetKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Xem trước bằng chính widget sẽ nằm ngoài màn hình chính. Bản cũ vẽ lại một widget giả bằng Compose
 * với số liệu mẫu, nên những gì thấy trong Studio thường khác với ngoài Home.
 */
@Composable
fun WidgetPreview(
    kind: WidgetKind,
    snapshot: WeatherSnapshot?,
    settings: SolunaSettings,
    widthDp: Float,
    heightDp: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val views by produceState<Result<RemoteViews>?>(null, kind, snapshot, settings, widthDp, heightDp) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                WidgetCatalog.buildViews(
                    context, kind, snapshot, settings,
                    (widthDp * density).roundToInt() to (heightDp * density).roundToInt()
                )
            }
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { InertFrame(it) },
            update = { host ->
                val remote = views?.getOrNull() ?: return@AndroidView
                runCatching {
                    val child = remote.apply(host.context.applicationContext, host)
                    host.removeAllViews()
                    host.addView(child)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        if (views?.isFailure == true) {
            Text("Chưa dựng được bản xem trước", style = SolunaType.Label, color = SolunaColors.TextSoft)
        }
    }
}

/** Không nhận chạm: bấm vào đồng hồ trong bản xem trước không mở app Đồng hồ, và vuốt ở đây vẫn cuộn được trang. */
private class InertFrame(context: Context) : FrameLayout(context) {
    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean = false
}
