package com.samur005.rwxadmin.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.samur005.rwxadmin.R

/**
 * Palette taken from the Remnawave X panel (samur005/frontend-X, src/shared/constants/theme/theme.ts):
 * Mantine dark scale (GitHub-like), primaryColor = cyan, primaryShade = 8, logo accent #3CC9DB on #151A23,
 * accent aligned with the app icon mint (#03D7B3), fonts Montserrat (headings weight 600) and Fira Mono, default radius "md" (8px), dark color scheme by default.
 */
object Mantine {
    val dark0 = Color(0xFFC9D1D9); val dark1 = Color(0xFFB1BAC4); val dark2 = Color(0xFF8B949E); val dark3 = Color(0xFF6E7681)
    val dark4 = Color(0xFF484F58); val dark5 = Color(0xFF30363D); val dark6 = Color(0xFF21262D); val dark7 = Color(0xFF161B22)
    val dark8 = Color(0xFF0D1117); val dark9 = Color(0xFF010409)
    val cyan0 = Color(0xFFE3FAFC); val cyan2 = Color(0xFF99E9F2); val cyan3 = Color(0xFF66D9E8); val cyan4 = Color(0xFF3BC9DB)
    val cyan6 = Color(0xFF15AABF); val cyan8 = Color(0xFF0C8599); val cyan9 = Color(0xFF0B7285)
    val logoBg = Color(0xFF151A23); val logoCyan = Color(0xFF3CC9DB)
    val indigo = Color(0xFF6366F1)
    // App icon (mint ribbon X on navy), sampled from the user-provided icon
    val mint = Color(0xFF03D7B3); val mintLight = Color(0xFF33FACF); val mintDark = Color(0xFF057778); val navy = Color(0xFF020516)
    val black = Color(0xFF24292F)
    val green = Color(0xFF40C057); val yellow = Color(0xFFFAB005); val orange = Color(0xFFFD7E14); val red = Color(0xFFFA5252); val gray = Color(0xFF868E96)
}

private val DarkScheme = darkColorScheme(
    primary = Mantine.mint, onPrimary = Mantine.navy,
    primaryContainer = Mantine.mintDark, onPrimaryContainer = Color(0xFFC3FFF0),
    secondary = Mantine.cyan4, onSecondary = Mantine.dark8,
    secondaryContainer = Color(0xFF123A44), onSecondaryContainer = Mantine.cyan2,
    tertiary = Color(0xFF8B8DF8), onTertiary = Mantine.dark8,
    tertiaryContainer = Color(0xFF2B2D6B), onTertiaryContainer = Color(0xFFDCDDFF),
    background = Mantine.dark7, onBackground = Mantine.dark0,
    surface = Mantine.dark7, onSurface = Mantine.dark0,
    surfaceVariant = Mantine.dark6, onSurfaceVariant = Mantine.dark2,
    surfaceContainerLowest = Mantine.dark8, surfaceContainerLow = Color(0xFF1A1F26),
    surfaceContainer = Mantine.dark6, surfaceContainerHigh = Color(0xFF262C34), surfaceContainerHighest = Mantine.dark5,
    surfaceBright = Mantine.dark5, surfaceDim = Mantine.dark8,
    outline = Mantine.dark4, outlineVariant = Mantine.dark5,
    error = Color(0xFFFF6B6B), onError = Mantine.dark8, errorContainer = Color(0xFF5C1A1A), onErrorContainer = Color(0xFFFFC9C9),
    inverseSurface = Mantine.dark0, inverseOnSurface = Mantine.dark7, inversePrimary = Mantine.cyan8,
    scrim = Mantine.dark9,
)

private val LightScheme = lightColorScheme(
    primary = Mantine.mintDark, onPrimary = Color.White,
    primaryContainer = Color(0xFFC3FFF0), onPrimaryContainer = Color(0xFF00382F),
    secondary = Mantine.cyan9, tertiary = Mantine.indigo,
    background = Color.White, onBackground = Mantine.black,
    surface = Color.White, onSurface = Mantine.black,
    surfaceVariant = Color(0xFFF1F3F5), onSurfaceVariant = Color(0xFF57606A),
    surfaceContainer = Color(0xFFF6F8FA), surfaceContainerHigh = Color(0xFFEFF2F5), surfaceContainerHighest = Color(0xFFE8ECF0),
    outline = Color(0xFFD0D7DE), outlineVariant = Color(0xFFE5E8EB),
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Montserrat = FontFamily(
    listOf(300, 400, 500, 600, 700).map { w ->
        Font(R.font.montserrat, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)
val FiraMono = FontFamily(Font(R.font.fira_mono, FontWeight.Normal), Font(R.font.fira_mono_medium, FontWeight.Medium))

private fun typography(): Typography {
    val b = Typography()
    fun TextStyle.m(w: FontWeight? = null) = copy(fontFamily = Montserrat, fontWeight = w ?: fontWeight)
    return Typography(
        displayLarge = b.displayLarge.m(FontWeight.SemiBold), displayMedium = b.displayMedium.m(FontWeight.SemiBold), displaySmall = b.displaySmall.m(FontWeight.SemiBold),
        headlineLarge = b.headlineLarge.m(FontWeight.SemiBold), headlineMedium = b.headlineMedium.m(FontWeight.SemiBold), headlineSmall = b.headlineSmall.m(FontWeight.SemiBold),
        titleLarge = b.titleLarge.m(FontWeight.SemiBold), titleMedium = b.titleMedium.m(FontWeight.SemiBold), titleSmall = b.titleSmall.m(FontWeight.SemiBold),
        bodyLarge = b.bodyLarge.m(), bodyMedium = b.bodyMedium.m(), bodySmall = b.bodySmall.m(),
        labelLarge = b.labelLarge.m(FontWeight.Medium), labelMedium = b.labelMedium.m(FontWeight.Medium), labelSmall = b.labelSmall.m(FontWeight.Medium),
    )
}

private val PanelShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp), extraLarge = RoundedCornerShape(16.dp),
)

@Composable
fun RwxTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val ctx = LocalContext.current
    val scheme = when {
        mode == "dynamic" && Build.VERSION.SDK_INT >= 31 -> if (isSystemInDarkTheme()) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> DarkScheme
        else -> LightScheme
    }
    MaterialTheme(colorScheme = scheme, typography = typography(), shapes = PanelShapes, content = content)
}
