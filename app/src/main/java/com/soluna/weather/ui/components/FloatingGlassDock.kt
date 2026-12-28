package com.soluna.weather.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SkyState
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType

private class DockItem(val label: String, val icon: ImageVector)

private val ItemWidth = 78.dp

/** Thanh điều hướng nổi. Viên kính sáng trượt theo mục đang chọn. */
@Composable
fun FloatingGlassDock(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    sky: SkyState,
    modifier: Modifier = Modifier
) {
    val items = remember {
        listOf(
            DockItem("Thời tiết", SolunaIcons.Sunny),
            DockItem("Lịch", SolunaIcons.Calendar),
            DockItem("Widget", SolunaIcons.Widgets),
            DockItem("Cài đặt", SolunaIcons.Settings)
        )
    }
    val haptic = LocalHapticFeedback.current
    val dockFill = lerp(sky.bottom, Color(0xFF081126), 0.55f)
    val indicator by animateDpAsState(
        ItemWidth * selectedIndex,
        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "dockIndicator"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, sky.bottom.copy(alpha = 0.92f))))
            .navigationBarsPadding()
            .padding(top = 28.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .shadow(18.dp, PillShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(PillShape)
                .background(dockFill.copy(alpha = 0.94f))
                .liquidGlass(PillShape, depth = 0f)
                .padding(5.dp)
        ) {
            Box(
                Modifier
                    .offset(x = indicator)
                    .width(ItemWidth)
                    .height(54.dp)
                    .liquidGlass(PillShape, depth = 0f)
                    .background(Color.White.copy(alpha = 0.10f))
            )
            Row(modifier = Modifier.selectableGroup()) {
                items.forEachIndexed { index, item ->
                    val active = index == selectedIndex
                    val ink = if (active) Color.White else SolunaColors.TextFaint
                    Column(
                        modifier = Modifier
                            .width(ItemWidth)
                            .height(54.dp)
                            .clip(PillShape)
                            .selectable(
                                selected = active,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab
                            ) {
                                if (!active) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(index)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(item.icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
                        Text(item.label, style = SolunaType.Caption, color = ink, maxLines = 1)
                    }
                }
            }
        }
    }
}
