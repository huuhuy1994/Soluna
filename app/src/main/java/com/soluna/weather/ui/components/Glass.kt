package com.soluna.weather.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
 * Mặt kính lỏng, cùng quy tắc ánh sáng với dock: lớp nền tối giữ độ tương phản cho chữ trắng, viền sáng ở góc
 * trên trái và dưới phải, tối ở hai góc còn lại, kèm quầng mỏng chạy sát mép trong.
 */
fun Modifier.liquidGlass(shape: Shape, depth: Float = 0.34f): Modifier = this
    .clip(shape)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val reach = minOf(size.width, size.height * 2.4f)
        val rim = Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.50f),
            0.42f to Color.White.copy(alpha = 0.09f),
            0.70f to Color.White.copy(alpha = 0.07f),
            1f to Color.White.copy(alpha = 0.30f),
            start = Offset.Zero,
            end = Offset(reach, size.height),
            tileMode = TileMode.Mirror
        )
        val body = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.055f))
        )
        val line = 0.85.dp.toPx()
        onDrawBehind {
            drawRect(Color(0xFF081126).copy(alpha = depth))
            drawRect(body)
            // Nét vẽ nằm giữa đường biên nên phần ngoài bị cắt, chỉ còn nửa trong
            for (i in 1..3) drawOutline(outline, Color.White.copy(alpha = 0.022f), style = Stroke(line * 3.6f * i))
            drawOutline(outline, rim, style = Stroke(line * 2))
        }
    }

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
            .then(
                if (tone == ButtonTone.GLASS) Modifier.liquidGlass(PillShape, depth = 0.10f)
                else Modifier.clip(PillShape).background(container).liquidRim(PillShape)
            )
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
    val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val slide by animateFloatAsState(index.toFloat(), spring(dampingRatio = 0.78f, stiffness = 420f), label = "segment")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(PillShape, depth = 0.20f)
            .padding(4.dp)
            .drawBehind {
                // Viên trắng trượt và giãn nhẹ theo hướng đi, như giọt kính trên dock
                val gap = 4.dp.toPx()
                val w = (size.width - gap * (options.size - 1)) / options.size
                val stretch = (kotlin.math.abs(slide - index)).coerceAtMost(1f) * w * 0.14f
                val left = (w + gap) * slide - stretch / 2
                drawRoundRect(
                    Color.White, topLeft = Offset(left.coerceIn(0f, size.width - w), 0f),
                    size = Size((w + stretch).coerceAtMost(size.width), size.height), cornerRadius = CornerRadius(size.height / 2)
                )
            }
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            val ink by animateColorAsState(if (active) SolunaColors.Ink else Color.White, label = "segmentInk")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(PillShape)
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(value) })
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = SolunaType.Label, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Viền bắt sáng chéo cho nút đặc màu. */
fun Modifier.liquidRim(shape: Shape): Modifier = border(
    width = 0.85.dp,
    brush = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.85f), 0.45f to Color.White.copy(alpha = 0.12f), 1f to Color.White.copy(alpha = 0.50f)
    ),
    shape = shape
)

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
            .then(
                if (selected) Modifier.clip(PillShape).background(Color.White).liquidRim(PillShape)
                else Modifier.liquidGlass(PillShape, depth = 0.24f)
            )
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
        LiquidSwitch(checked)
    }
}

/** Công tắc kính lỏng. Núm dạng viên thuốc, trong lúc trượt thì giãn ra và trong dần như giọt kính trên dock. */
@Composable
fun LiquidSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val pos by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.74f, stiffness = 320f), label = "switch")
    Canvas(modifier.size(54.dp, 28.dp)) {
        val p = pos.coerceIn(0f, 1f)
        val moving = (4f * p * (1f - p)).coerceIn(0f, 1f)
        val round = CornerRadius(size.height / 2)
        drawRoundRect(lerp(Color.White.copy(alpha = 0.16f), SolunaColors.Sol, p), cornerRadius = round)
        val line = 0.85.dp.toPx()
        val rim = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.32f)),
            Offset.Zero, Offset(size.width, size.height)
        )
        drawRoundRect(rim, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), round, style = Stroke(line))
        val w = 25.dp.toPx() + 7.dp.toPx() * moving
        val h = 22.dp.toPx() + 4.5.dp.toPx() * moving
        val pad = 3.dp.toPx()
        val start = pad + 12.5.dp.toPx()
        val cx = (start + (size.width - 2 * start) * pos).coerceIn(w / 2, size.width - w / 2)
        val at = Offset(cx - w / 2, (size.height - h) / 2)
        drawRoundRect(Color.Black.copy(alpha = 0.16f * (1f - moving)), at + Offset(0f, 1.dp.toPx()), Size(w, h), CornerRadius(h / 2))
        drawRoundRect(Color.White.copy(alpha = 1f - 0.55f * moving), at, Size(w, h), CornerRadius(h / 2))
        drawRoundRect(rim, at, Size(w, h), CornerRadius(h / 2), style = Stroke(line), alpha = moving)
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
