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
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.drawWithContent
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
import androidx.compose.ui.graphics.toArgb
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

/** Mặt kính lỏng: bẻ cong dải sáng của nền trời ở mép, phủ xanh đen rất nhẹ cho chữ trắng rõ. [depth] lớn thì đậm hơn. */
fun Modifier.liquidGlass(shape: Shape, depth: Float = 0.34f): Modifier = glass(shape, GlassTone.card(depth))

/** Giọt kính đánh dấu mục đang chọn. */
fun Modifier.liquidLens(shape: Shape = PillShape): Modifier = glass(shape, GlassTone.Lens)

/** Giọt kính màu nắng cho việc chính của màn hình. */
fun Modifier.solGlass(shape: Shape = PillShape): Modifier = glass(shape, GlassTone.Sol)

/** Đúng khi thẻ nằm trong một ô lưới đã mở: ô lo phần kính và tiêu đề, thẻ chỉ còn nội dung. */
val LocalInsideTile = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (LocalInsideTile.current) {
        Column(modifier = modifier, verticalArrangement = verticalArrangement, content = content)
        return
    }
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
    if (LocalInsideTile.current) return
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

/** Mờ dần ở mép trên, để nội dung đang cuộn không bị cắt ngang dưới thanh trạng thái. */
fun Modifier.fadeTop(depth: Dp = 12.dp): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = depth.toPx()),
            size = Size(size.width, depth.toPx()), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
        )
    }

/** Cho hàng cuộn ngang tràn ra sát mép màn hình dù danh sách cha có lề hai bên. */
fun Modifier.bleed(horizontal: Dp): Modifier = layout { measurable, constraints ->
    val extra = horizontal.roundToPx()
    val width = constraints.maxWidth + extra * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

/** Nút tròn trên nền trời. Vùng chạm luôn đủ 48dp. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 46.dp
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
    val ink = if (tone == ButtonTone.GLASS) Color.White else SolunaColors.Ink
    Row(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .heightIn(min = 48.dp)
            .then(
                when (tone) {
                    ButtonTone.PRIMARY -> Modifier.solGlass()
                    ButtonTone.GLASS -> Modifier.liquidGlass(PillShape, depth = 0.06f)
                    ButtonTone.DANGER -> Modifier.glass(PillShape, GlassTone.Danger)
                }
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

/** Chọn một trong vài mục bằng giọt kính. */
@Composable
fun <T> SegmentedPicker(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val latest = androidx.compose.runtime.rememberUpdatedState(options to onSelect)
    val labels = options.map { it.second }
    // Cùng giọt kính với dock: chạm để chọn, hoặc giữ rồi kéo
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier.fillMaxWidth().height(48.dp),
        factory = { context ->
            LiquidDockView(context).apply {
                compact = true
                iconSizePx = 0f
                labelSizePx = 13.5f * resources.displayMetrics.scaledDensity.coerceAtMost(resources.displayMetrics.density * 1.2f)
                androidx.core.content.res.ResourcesCompat.getFont(context, com.soluna.weather.R.font.be_vietnam_pro_medium)?.let { labelTypeface = it }
                setStyle(LiquidStyle.of(dark = true, accent = SolunaColors.Sol.toArgb(), content = Color.White.toArgb()).inline())
                tag = labels
                setTabs(labels.map { LiquidDockView.Tab(it, null) }, index)
                this.onSelect = { k -> latest.value.first.getOrNull(k)?.let { latest.value.second(it.first) } }
            }
        },
        update = { bar ->
            if (bar.tag != labels) { bar.tag = labels; bar.setTabs(labels.map { LiquidDockView.Tab(it, null) }, index) }
            bar.select(index)
        }
    )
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
    val ink = if (selected) SolunaColors.Lunar else Color.White
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .then(
                if (selected) Modifier.liquidLens()
                else Modifier.liquidGlass(PillShape, depth = 0.16f)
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
fun RowIcon(icon: ImageVector, tint: Color = SolunaColors.Lunar) {
    Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.17f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Vạch mảnh ngăn hai dòng trong cùng một tấm kính. */
@Composable
fun Hairline(modifier: Modifier = Modifier, start: Dp = 54.dp) {
    Box(modifier.fillMaxWidth().padding(start = start).height(0.8.dp).background(Color.White.copy(alpha = 0.15f)))
}

/** Một dòng trong tấm kính: biểu tượng tròn, tiêu đề, chú thích, và phần ở cuối. Có [onClick] mà không có [trailing] thì hiện mũi tên. */
@Composable
fun GlassRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    tint: Color = SolunaColors.Lunar,
    leading: (@Composable () -> Unit)? = null,
    expanded: Boolean? = null,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val turn by animateFloatAsState(if (expanded == true) 90f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "chevron")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(14.dp)) }
        else if (icon != null) { RowIcon(icon, tint); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = SolunaType.Row, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = SolunaType.Note, color = SolunaColors.TextSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) { Spacer(Modifier.width(10.dp)); trailing() }
        if (onClick != null && (trailing == null || expanded != null)) {
            Spacer(Modifier.width(6.dp))
            Icon(
                SolunaIcons.ChevronRight, contentDescription = null, tint = SolunaColors.TextSoft,
                modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = turn }
            )
        }
    }
}

/** Tên một nhóm, đặt ngoài tấm kính. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = SolunaType.Label, color = SolunaColors.TextSoft, modifier = modifier.padding(start = 16.dp, top = 4.dp))
}

/** Thanh việc ở đáy bảng: nút đóng, việc phụ nếu có, và việc chính. */
@Composable
fun SheetActions(
    label: String,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    extra: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier.fillMaxWidth().height(64.dp).liquidGlass(PillShape, depth = 0.10f).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose), contentAlignment = Alignment.Center) {
            Icon(SolunaIcons.Close, contentDescription = "Đóng", modifier = Modifier.size(24.dp))
        }
        extra?.invoke(this)
        SolunaButton(
            label, onClick, Modifier.weight(1f).height(52.dp), icon = icon, enabled = enabled,
            tone = if (danger) ButtonTone.DANGER else ButtonTone.PRIMARY
        )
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
