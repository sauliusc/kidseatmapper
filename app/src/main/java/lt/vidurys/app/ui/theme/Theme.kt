package lt.vidurys.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Night = Color(0xFF0B0B12)
val Card = Color(0xFF181826)
val Lime = Color(0xFFC6FF00)
val HotPink = Color(0xFFFF2E93)
val Cyan = Color(0xFF00E5FF)
val Grape = Color(0xFF8B5CF6)
val Muted = Color(0xFF9A9AB0)

val HypeGradient = Brush.linearGradient(listOf(HotPink, Grape, Cyan))
val KidColors = listOf(HotPink, Cyan, Lime, Grape, Color(0xFFFFB020))

private val scheme = darkColorScheme(
    primary = Lime,
    onPrimary = Night,
    secondary = HotPink,
    tertiary = Cyan,
    background = Night,
    surface = Card,
    onBackground = Color.White,
    onSurface = Color.White,
)

private val typography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black, fontSize = 48.sp, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black, fontSize = 18.sp, letterSpacing = 1.sp),
)

@Composable
fun ViduryTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
