package com.soluna.weather.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType

val CardShape = RoundedCornerShape(28.dp)
val InnerShape = RoundedCornerShape(18.dp)
val PillShape = RoundedCornerShape(percent = 50)

/**
 * Mặt kính lỏng: lớp nền tối giữ độ tương phản cho chữ trắng, một vệt sáng xiên từ góc trên trái
 * và viền khúc xạ sáng ở hai góc đối nhau.
 */
fun Modifier.liquidGlass(shape: Shape, depth: Float = 0.38f): Modifier = this
    .clip(shape)
    .drawWithCache {
        val sheen = Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.17f),
            0.38f to Color.White.copy(alpha = 0.05f),
            1f to Color.White.copy(alpha = 0.02f),
            start = Offset.Zero,
            end = Offset(size.width * 0.75f, size.height)
        )
        onDrawBehind {
            drawRect(Color(0xFF081126).copy(alpha = depth))
            drawRect(sheen)
        }
    }
    .border(
        width = 0.8.dp,
        brush = Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.42f),
            0.35f to Color.White.copy(alpha = 0.10f),
            0.70f to Color.White.copy(alpha = 0.06f),
            1f to Color.White.copy(alpha = 0.24f)
        ),
        shape = shape
    )

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = modifier.liquidGlass(shape)
    Column(
        modifier = (if (onClick != null) base.clickable(onClick = onClick) else base).padding(contentPadding),
        verticalArrangement = verticalArrangement,
        content = content
    )
}

/** Tiêu đề thẻ, kèm ghi chú hoặc nút nhỏ ở bên phải. */
@Composable
fun CardHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = SolunaColors.TextSoft, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(title, style = SolunaType.Section, modifier = Modifier.weight(1f))
        trailing?.invoke(this)
    }
}

/** Lớp nền lõm bên trong thẻ kính, dùng cho từng dòng hoặc ô con. */
fun Modifier.insetGlass(shape: Shape = InnerShape, active: Boolean = false): Modifier = this
    .clip(shape)
    .background(Color.White.copy(alpha = if (active) 0.20f else 0.08f))

/** Cho hàng cuộn ngang tràn ra sát mép màn hình dù danh sách cha có lề hai bên. */
fun Modifier.bleed(horizontal: Dp): Modifier = layout { measurable, constraints ->
    val extra = horizontal.roundToPx()
    val width = constraints.maxWidth + extra * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

/** Nút tròn trên nền trời. Vùng chạm luôn đủ 48dp dù hình tròn chỉ 42dp. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 42.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "press")
    Box(
        modifier = modifier
            .defaultMinSize(48.dp, 48.dp)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .size(size)
                .liquidGlass(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon, contentDescription,
                tint = Color.White.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

enum class ButtonTone { PRIMARY, GLASS, DANGER }

@Composable
fun SolunaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ButtonTone = ButtonTone.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val container = when (tone) {
        ButtonTone.PRIMARY -> Color.White
        ButtonTone.GLASS -> Color.White.copy(alpha = 0.14f)
        ButtonTone.DANGER -> SolunaColors.Danger
    }
    val ink = if (tone == ButtonTone.GLASS) Color.White else SolunaColors.Ink
    Row(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .heightIn(min = 48.dp)
            .clip(PillShape)
            .background(container)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = SolunaType.BodyStrong, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Chọn một trong vài mục. Mục đang chọn là viên trắng đặc, nhìn thoáng là thấy. */
@Composable
fun <T> SegmentedPicker(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(PillShape)
            .background(Color(0x33081126))
            .border(0.8.dp, Color.White.copy(alpha = 0.10f), PillShape)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            val fill by animateColorAsState(if (active) Color.White else Color.Transparent, label = "segment")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(PillShape)
                    .background(fill)
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(value) })
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = SolunaType.Label,
                    color = if (active) SolunaColors.Ink else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Viên chọn đứng riêng, dùng trong hàng cuộn ngang. */
@Composable
fun ChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val ink = if (selected) SolunaColors.Ink else Color.White
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(PillShape)
            .background(if (selected) Color.White else Color(0x40081126))
            .border(0.8.dp, Color.White.copy(alpha = if (selected) 0f else 0.14f), PillShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = SolunaType.Label, color = ink, maxLines = 1)
    }
}

/** Dòng bật/tắt. Chạm vào bất cứ đâu trên dòng cũng được, không cần nhắm vào công tắc. */
@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            RowIcon(icon)
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = SolunaType.Body)
            if (subtitle != null) Text(subtitle, style = SolunaType.Label, color = SolunaColors.TextFaint)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SolunaColors.Ink,
                checkedTrackColor = Color.White,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f),
                uncheckedBorderColor = Color.White.copy(alpha = 0.35f)
            )
        )
    }
}

/** Dòng bấm được, có giá trị hoặc mũi tên ở cuối. */
@Composable
fun ActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    value: String? = null,
    iconTint: Color = Color.White
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(InnerShape)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            RowIcon(icon, iconTint)
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = SolunaType.Body)
            if (subtitle != null) Text(subtitle, style = SolunaType.Label, color = SolunaColors.TextFaint)
        }
        Spacer(Modifier.width(10.dp))
        if (value != null) {
            Text(value, style = SolunaType.BodyStrong, color = SolunaColors.Solar)
        } else {
            Icon(
                SolunaIcons.ChevronRight, contentDescription = null,
                tint = SolunaColors.TextFaint, modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun RowIcon(icon: ImageVector, tint: Color = Color.White) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.11f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
fun solunaTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    errorTextColor = Color.White,
    focusedBorderColor = Color.White,
    unfocusedBorderColor = Color.White.copy(alpha = 0.32f),
    focusedLabelColor = Color.White,
    unfocusedLabelColor = SolunaColors.TextFaint,
    cursorColor = Color.White,
    focusedTrailingIconColor = Color.White,
    unfocusedTrailingIconColor = SolunaColors.TextSoft,
    focusedLeadingIconColor = Color.White,
    unfocusedLeadingIconColor = SolunaColors.TextSoft
)
