package com.soluna.weather.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class DockItem(val label: String, val icon: ImageVector)

@Composable
fun FloatingGlassDock(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    skyBottomColor: Color = Color(0xFF1A2F5A),
    modifier: Modifier = Modifier
) {
    val items = remember {
        listOf(
            DockItem("Thời tiết", Icons.Rounded.Cloud),
            DockItem("Lịch Âm", Icons.Rounded.CalendarMonth),
            DockItem("Studio", Icons.Rounded.Widgets),
            DockItem("Cài đặt", Icons.Rounded.Settings)
        )
    }

    val pillShape = RoundedCornerShape(99.dp)
    val dockTopFill = lerp(skyBottomColor, Color.White, 0.16f).copy(alpha = 0.96f)
    val dockBotFill = lerp(skyBottomColor, Color.Black, 0.24f).copy(alpha = 0.98f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.38f to skyBottomColor.copy(alpha = 0.86f),
                    1.0f to skyBottomColor.copy(alpha = 0.98f)
                )
            )
            .navigationBarsPadding()
            .padding(top = 14.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .shadow(14.dp, pillShape, ambientColor = Color(0x66000000), spotColor = Color(0x88000000))
                .clip(pillShape)
                .background(Brush.verticalGradient(listOf(dockTopFill, dockBotFill)))
                .border(
                    width = 0.75.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.08f))
                    ),
                    shape = pillShape
                )
                .padding(6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val selected = idx == selectedIndex
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) Color.White.copy(alpha = 0.24f) else Color.Transparent,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dockBg"
                    )
                    val horizPad by animateDpAsState(
                        targetValue = if (selected) 16.dp else 12.dp,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                        label = "dockPad"
                    )

                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(pillShape)
                            .background(bgColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(idx) }
                            .padding(horizontal = horizPad),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) Color.White else Color.White.copy(alpha = 0.70f),
                            modifier = Modifier.size(21.dp)
                        )
                        if (selected) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = item.label,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
