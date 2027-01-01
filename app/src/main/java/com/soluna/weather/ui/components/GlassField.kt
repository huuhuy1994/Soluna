package com.soluna.weather.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType

/** Ô nhập chữ nằm lọt trong tấm kính. [hint] hiện khi ô trống và cũng là tên ô cho trình đọc màn hình. */
@Composable
fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    maxLines: Int = 1,
    style: TextStyle = SolunaType.Row,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    onDone: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).liquidGlass(RoundedCornerShape(28.dp), depth = 0.10f).padding(start = 18.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, contentDescription = null, tint = SolunaColors.TextSoft, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(12.dp)) }
        BasicTextField(
            value, onValueChange,
            modifier = modifier.weight(1f).padding(vertical = 14.dp).semantics { contentDescription = hint },
            textStyle = style.copy(color = Color.White), singleLine = maxLines == 1, maxLines = maxLines,
            cursorBrush = SolidColor(SolunaColors.Sol), keyboardOptions = keyboard, keyboardActions = onDone,
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(hint, style = style, color = SolunaColors.TextFaint, maxLines = 1)
                    field()
                }
            }
        )
        if (trailing != null) { Spacer(Modifier.width(6.dp)); trailing() }
    }
}
