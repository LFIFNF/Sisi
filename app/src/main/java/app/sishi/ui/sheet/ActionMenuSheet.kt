package app.sishi.ui.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.sishi.ui.theme.Spend

data class MenuAction(
    val label: String,
    val danger: Boolean = false,
    val onClick: () -> Unit
)

/** 长按动作菜单：在触发条目下方显示，空间不足时贴到条目上方。 */
@Composable
fun ActionMenuSheet(
    actions: List<MenuAction>,
    anchorBounds: IntRect = IntRect.Zero,
    onDismiss: () -> Unit
) {
    Popup(
        popupPositionProvider = ActionMenuPositionProvider(anchorBounds),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            modifier = Modifier.width(180.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                actions.forEachIndexed { index, action ->
                    TextButton(
                        onClick = action.onClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = action.label,
                            color = if (action.danger) Spend else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (index < actions.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            thickness = 0.5.dp
                        )
                    }
                }
            }
        }
    }
}

private class ActionMenuPositionProvider(
    private val requestedAnchor: IntRect
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val anchor = if (requestedAnchor == IntRect.Zero) anchorBounds else requestedAnchor
        val centered = anchor.left + (anchor.width - popupContentSize.width) / 2
        val x = centered.coerceIn(16, (windowSize.width - popupContentSize.width - 16).coerceAtLeast(16))
        val below = anchor.bottom
        val above = anchor.top - popupContentSize.height
        val y = if (below + popupContentSize.height <= windowSize.height) {
            below
        } else {
            above.coerceAtLeast(0)
        }
        return IntOffset(x, y)
    }
}
