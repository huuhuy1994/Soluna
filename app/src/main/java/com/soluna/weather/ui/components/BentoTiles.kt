package com.soluna.weather.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType

/** Lề trong của tấm kính chứa các dòng. */
val RowPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 3.dp, bottom = 3.dp)

/** Một dòng gập mở. [switch] hiện công tắc ngay trên dòng; [value] hiện việc cần làm, ví dụ "Cấp nốt". */
class TileSpec(
    val id: String, val title: String, val icon: ImageVector, val tint: Color, val summary: String,
    val switch: Pair<Boolean, (Boolean) -> Unit>? = null, val value: String? = null,
    val content: (@Composable () -> Unit)? = null
)

/** Nhiều dòng chung một tấm kính; chạm một dòng thì phần chi tiết mở ngay bên dưới. */
@Composable
fun GlassTiles(tiles: List<TileSpec>, opened: Set<String>, onToggle: (String) -> Unit, modifier: Modifier = Modifier) {
    GlassCard(modifier.fillMaxWidth(), contentPadding = RowPadding, verticalArrangement = Arrangement.spacedBy(0.dp)) {
        tiles.forEachIndexed { i, t ->
            val open = t.id in opened && t.content != null
            if (i > 0) Hairline()
            GlassRow(
                t.title, subtitle = t.summary, icon = t.icon, tint = t.tint, expanded = if (t.content != null && t.switch == null && t.value == null) open else null,
                onClickLabel = if (open) "Thu lại" else "Mở", onClick = if (t.content != null) ({ onToggle(t.id) }) else null,
                trailing = when {
                    t.switch != null -> ({
                        Box(Modifier.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Switch) { t.switch.second(!t.switch.first) }
                            .semantics { contentDescription = t.title + if (t.switch.first) ", đang bật" else ", đang tắt" }
                            .padding(vertical = 10.dp)) { LiquidSwitch(t.switch.first) }
                    })
                    t.value != null -> ({ Text(t.value, style = SolunaType.Row, color = SolunaColors.Lunar) })
                    else -> null
                }
            )
            AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Box(Modifier.padding(start = 2.dp, end = 2.dp, bottom = 16.dp)) { CompositionLocalProvider(LocalInsideTile provides true) { t.content?.invoke() } }
            }
        }
    }
}

/** Dải bốn con số ngay dưới vòm trời: nhìn một lần là đủ cho buổi sáng. */
@Composable
fun QuickStats(items: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    GlassCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 15.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { i, (label, value) ->
                if (i > 0) Box(Modifier.width(0.8.dp).fillMaxHeight().padding(vertical = 4.dp).background(Color.White.copy(alpha = 0.16f)))
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(value, style = SolunaType.Number, maxLines = 1)
                    Text(label, style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 1)
                }
            }
        }
    }
}
