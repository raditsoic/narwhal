package xyz.narwhal.shell.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.narwhal.shell.data.model.ThemeConfig

@Immutable
data class NarwhalSemanticColors(
    val success: Color = Color(0xFF34D399),
    val warning: Color = Color(0xFFFBBF24),
    val alert: Color = Color(0xFFF87171),
    val onLightTagInk: Color = Color(0xFF0F1B2D),
)

@Immutable
data class NarwhalColors(
    val id: String,
    val name: String,
    val isLight: Boolean,
    val bg: Color,
    val surface: Color,
    val divider: Color,
    val ctrl: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val accentText: Color,
    val tusk: Color,
    val tuskText: Color,
    val radiusCard: Dp = 4.dp,
    val radiusControl: Dp = 4.dp,
    val semantic: NarwhalSemanticColors = NarwhalSemanticColors(),
) {
    /**
     * Contrast rule from DESIGN.md:
     * - Dark themes (Polar Night, Deep Sea): semantic tokens render as text over translucent dark fills.
     * - Light theme (Iceberg): semantic tokens render as solid tag fills with #0F1B2D Ink Navy text.
     */
    fun badgeColors(tone: String): Pair<Color, Color> {
        val base = when (tone) {
            "success" -> semantic.success
            "warning" -> semantic.warning
            "alert" -> semantic.alert
            "accent" -> accent
            "tusk" -> tusk
            "muted" -> muted
            else -> ink
        }
        return if (isLight && (tone == "success" || tone == "warning" || tone == "alert")) {
            base to semantic.onLightTagInk
        } else if (isLight) {
            val text = when (tone) {
                "accent" -> accentText
                "tusk" -> tuskText
                else -> base
            }
            base.copy(alpha = 0.10f) to text
        } else {
            base.copy(alpha = 0.14f) to base
        }
    }

    fun toneInk(tone: String): Color = when (tone) {
        "muted" -> muted
        "accent" -> accentText
        "tusk" -> tuskText
        "success" -> if (isLight) semantic.onLightTagInk else semantic.success
        "warning" -> if (isLight) semantic.onLightTagInk else semantic.warning
        "alert" -> if (isLight) semantic.onLightTagInk else semantic.alert
        else -> ink
    }
}

@Immutable
data class NarwhalTypography(
    val mono: FontFamily = FontFamily.Monospace,
    val sans: FontFamily = FontFamily.SansSerif,
) {
    val wordmark: TextStyle
        get() = TextStyle(
            fontFamily = mono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            letterSpacing = 0.5.sp,
        )

    val sectionHeader: TextStyle
        get() = TextStyle(
            fontFamily = mono,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 0.8.sp,
        )

    val metricValue: TextStyle
        get() = TextStyle(
            fontFamily = mono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 26.sp,
            lineHeight = 30.sp,
        )

    val body: TextStyle
        get() = TextStyle(
            fontFamily = sans,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        )

    val monoMeta: TextStyle
        get() = TextStyle(
            fontFamily = mono,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )

    val chip: TextStyle
        get() = TextStyle(
            fontFamily = mono,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 0.2.sp,
        )

    val ascii: TextStyle
        get() = TextStyle(
            fontFamily = mono,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            lineHeight = 13.sp,
        )
}

object NarwhalThemePresets {
    val PolarNight = NarwhalColors(
        id = "polar-night",
        name = "Polar Night",
        isLight = false,
        bg = Color(0xFF000000),
        surface = Color(0xFF0D1117),
        divider = Color(0xFF21262D),
        ctrl = Color(0xFF5E6773),
        ink = Color(0xFFF0F6FC),
        muted = Color(0xFF8B949E),
        accent = Color(0xFF5EEAD4),
        accentText = Color(0xFF5EEAD4),
        tusk = Color(0xFFE2C799),
        tuskText = Color(0xFFE2C799),
    )

    val DeepSea = NarwhalColors(
        id = "deep-sea",
        name = "Deep Sea",
        isLight = false,
        bg = Color(0xFF0B1220),
        surface = Color(0xFF131E32),
        divider = Color(0xFF1F304D),
        ctrl = Color(0xFF5B7294),
        ink = Color(0xFFE6EDF5),
        muted = Color(0xFF8B9EB7),
        accent = Color(0xFF38BDF8),
        accentText = Color(0xFF38BDF8),
        tusk = Color(0xFFF5C77E),
        tuskText = Color(0xFFF5C77E),
    )

    val Iceberg = NarwhalColors(
        id = "iceberg",
        name = "Iceberg",
        isLight = true,
        bg = Color(0xFFF3F6FA),
        surface = Color(0xFFFFFFFF),
        divider = Color(0xFFDCE4EE),
        ctrl = Color(0xFF5C6F89),
        ink = Color(0xFF0F1B2D),
        muted = Color(0xFF5C6F89),
        accent = Color(0xFF0284C7),
        accentText = Color(0xFF0369A1),
        tusk = Color(0xFFD97706),
        tuskText = Color(0xFF92400E),
    )

    val All = listOf(PolarNight, DeepSea, Iceberg)

    fun byId(id: String): NarwhalColors = All.firstOrNull { it.id == id } ?: PolarNight
}

fun ThemeConfig.toNarwhalColors(): NarwhalColors = NarwhalColors(
    id = id,
    name = name,
    isLight = mode == "light",
    bg = parseHexColor(tokens.bg, NarwhalThemePresets.PolarNight.bg),
    surface = parseHexColor(tokens.surface, NarwhalThemePresets.PolarNight.surface),
    divider = parseHexColor(tokens.divider, NarwhalThemePresets.PolarNight.divider),
    ctrl = parseHexColor(tokens.ctrl, NarwhalThemePresets.PolarNight.ctrl),
    ink = parseHexColor(tokens.ink, NarwhalThemePresets.PolarNight.ink),
    muted = parseHexColor(tokens.muted, NarwhalThemePresets.PolarNight.muted),
    accent = parseHexColor(tokens.accent, NarwhalThemePresets.PolarNight.accent),
    accentText = parseHexColor(tokens.accentText, NarwhalThemePresets.PolarNight.accentText),
    tusk = parseHexColor(tokens.tusk, NarwhalThemePresets.PolarNight.tusk),
    tuskText = parseHexColor(tokens.tuskText, NarwhalThemePresets.PolarNight.tuskText),
    radiusCard = tokens.radiusCardDp.dp,
    radiusControl = tokens.radiusControlDp.dp,
    semantic = NarwhalSemanticColors(
        success = parseHexColor(semantic.success, Color(0xFF34D399)),
        warning = parseHexColor(semantic.warning, Color(0xFFFBBF24)),
        alert = parseHexColor(semantic.alert, Color(0xFFF87171)),
        onLightTagInk = parseHexColor(semantic.onLightTagInk, Color(0xFF0F1B2D)),
    ),
)

private fun parseHexColor(hex: String, fallback: Color): Color {
    val clean = hex.removePrefix("#")
    if (clean.length != 6) return fallback
    return runCatching {
        Color(clean.toLong(16) or 0xFF000000L)
    }.getOrElse { fallback }
}

val LocalNarwhalColors = staticCompositionLocalOf { NarwhalThemePresets.PolarNight }
val LocalNarwhalTypography = staticCompositionLocalOf { NarwhalTypography() }

@Composable
fun NarwhalTheme(
    colors: NarwhalColors = NarwhalThemePresets.PolarNight,
    typography: NarwhalTypography = NarwhalTypography(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalNarwhalColors provides colors,
        LocalNarwhalTypography provides typography,
        content = content,
    )
}
