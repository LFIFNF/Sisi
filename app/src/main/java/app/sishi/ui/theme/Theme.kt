package app.sishi.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// 纸色主题色板（文档 7.1）
val Bg = Color(0xFFEBE4D6)
val Paper = Color(0xFFF7F1E6)
val Fg = Color(0xFF1C1814)
val Muted = Color(0xFF7A7268)
val Faint = Color(0xFFB4AAA0)
val Line = Color(0xFFE4D9C8)
val Accent = Color(0xFF2C4A3C)
val AccentFg = Color(0xFFF7F1E6)
val Spend = Color(0xFF8A3B32)
val TodaySoft = Color(0xFFDFE8E2)
val DarkOrange = Color(0xFFB26A00)

val Serif = FontFamily.Serif

/** 优先高亮颜色：GREEN → Accent（默认），ORANGE → DarkOrange。 */
fun priorityAccent(value: String): Color = if (value == "ORANGE") DarkOrange else Accent

/** 数字用 tabular：分数、余额对齐。 */
val TabularNumbers = TextStyle(fontFeatureSettings = "tnum")

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = AccentFg,
    primaryContainer = Accent,
    onPrimaryContainer = AccentFg,
    secondary = Accent,
    onSecondary = AccentFg,
    background = Bg,
    onBackground = Fg,
    surface = Paper,
    onSurface = Fg,
    surfaceVariant = Paper,
    onSurfaceVariant = Muted,
    outline = Line,
    outlineVariant = Line,
    error = Spend,
    onError = AccentFg,
    errorContainer = Spend,
    onErrorContainer = AccentFg
)

private val AppTypography = Typography(
    // 品牌 / 大数字：宋体
    headlineMedium = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 34.sp),
    titleLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelMedium = TextStyle(fontSize = 12.sp),
    labelSmall = TextStyle(fontSize = 11.sp)
)

/** 小部件也固定纸色浅色主题，不跟系统夜模式反色（文档 8.6）。 */
@Composable
fun SishiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content
    )
}
