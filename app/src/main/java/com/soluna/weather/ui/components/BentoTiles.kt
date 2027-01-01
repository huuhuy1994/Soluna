package com.soluna.weather.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType

/** Một ô trên lưới Cài đặt. Đóng thì chiếm nửa hàng, mở ra thì giãn hết hàng và hiện [content]. */
class TileSpec(val id: String, val title: String, val icon: ImageVector, val tint: Color, val summary: String, val content: @Composable () -> Unit)

/** Hòn bi kính mang biểu tượng, cùng ánh sáng với dock. */
@Composable
fun GlassOrb(icon: ImageVector, tint: Color, size: Dp = 46.dp) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.34f), tint.copy(alpha = 0.16f))))
            .border(0.9.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.30f))), CircleShape),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.48f)) }
}

@Composable
fun BentoTiles(tiles: List<TileSpec>, opened: Set<String>, onToggle: (String) -> Unit, modifier: Modifier = Modifier) {
    val rows = buildList {
        var i = 0
        while (i < tiles.size) {
            val a = tiles[i]; val b = tiles.getOrNull(i + 1)
            if (a.id !in opened && b != null && b.id !in opened) { add(listOf(a, b)); i += 2 } else { add(listOf(a)); i++ }
        }
    }
    Column(modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.86f, stiffness = 420f)), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (row in rows) key(row.joinToString { it.id }) {
            if (row.size == 2) Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (t in row) ClosedTile(t, Modifier.weight(1f).fillMaxHeight()) { onToggle(t.id) }
            } else if (row[0].id in opened) OpenTile(row[0]) { onToggle(row[0].id) }
            else ClosedTile(row[0], Modifier.fillMaxWidth()) { onToggle(row[0].id) }
        }
    }
}

@Composable
private fun ClosedTile(t: TileSpec, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier = modifier.heightIn(min = 142.dp), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.SpaceBetween, onClick = onClick) {
        GlassOrb(t.icon, t.tint)
        Column(Modifier.padding(top = 14.dp)) {
            Text(t.title, style = SolunaType.Section, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(t.summary, style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun OpenTile(t: TileSpec, onClose: () -> Unit) {
    val turn by animateFloatAsState(180f, label = "chevron")
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 18.dp)) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClose).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassOrb(t.icon, t.tint)
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, style = SolunaType.Section)
                Text(t.summary, style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 2)
            }
            Icon(SolunaIcons.ExpandMore, contentDescription = "Thu lại", modifier = Modifier.size(22.dp).rotate(turn))
        }
        CompositionLocalProvider(LocalInsideTile provides true) { t.content() }
    }
}

/** Dải bốn hòn bi số liệu ngay dưới vòm trời: nhìn một lần là đủ cho buổi sáng. */
@Composable
fun QuickOrbs(items: List<Triple<String, String, Color>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for ((label, value, tint) in items) Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(68.dp).clip(CircleShape).liquidGlass(CircleShape, depth = 0.18f)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, tint.copy(alpha = 0.42f)))),
                contentAlignment = Alignment.Center
            ) { Text(value, style = SolunaType.Section, maxLines = 1) }
            Text(label, style = SolunaType.Label, color = SolunaColors.TextSoft, modifier = Modifier.padding(top = 6.dp))
        }
    }
}
