package app.silo.notes.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class SiloThemeMode {
    OBSIDIAN_DARK,
    WARM_PAPER_LIGHT,
    MIDNIGHT_SLATE;

    val isDark: Boolean
        get() = this != WARM_PAPER_LIGHT
}

@Immutable
data class SiloColorTokens(
    val background: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val selectionFill: Color,
    val highlightFill: Color,
    val codeBackground: Color,
    val quoteBar: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val scrim: Color
)

val ObsidianDarkColors = SiloColorTokens(
    background = Color(0xFF111214),
    surface1 = Color(0xFF181A1E),
    surface2 = Color(0xFF202329),
    surface3 = Color(0xFF282C34),
    borderSubtle = Color(0xFF282C34),
    borderStrong = Color(0xFF383E49),
    textPrimary = Color(0xFFECEEF2),
    textSecondary = Color(0xFFA2A8B4),
    textMuted = Color(0xFF6B7280),
    accent = Color(0xFF8FB996),
    onAccent = Color(0xFF0F2114),
    accentContainer = Color(0xFF1E2D22),
    onAccentContainer = Color(0xFFC4E2C9),
    selectionFill = Color(0x338FB996),
    highlightFill = Color(0x40D9B76C),
    codeBackground = Color(0xFF1D2026),
    quoteBar = Color(0xFF6A8D73),
    danger = Color(0xFFE07A74),
    onDanger = Color(0xFF2A100F),
    dangerContainer = Color(0xFF341C1B),
    scrim = Color(0x9908090B)
)

val WarmPaperLightColors = SiloColorTokens(
    background = Color(0xFFF7F4EE),
    surface1 = Color(0xFFEFEBE2),
    surface2 = Color(0xFFE5DFD3),
    surface3 = Color(0xFFFDFBF7),
    borderSubtle = Color(0xFFDDD6C8),
    borderStrong = Color(0xFFC7BEAC),
    textPrimary = Color(0xFF1E1D1A),
    textSecondary = Color(0xFF5D5951),
    textMuted = Color(0xFF8B8579),
    accent = Color(0xFF3B5A43),
    onAccent = Color(0xFFF7F4EE),
    accentContainer = Color(0xFFDCE7DE),
    onAccentContainer = Color(0xFF1D3323),
    selectionFill = Color(0x263B5A43),
    highlightFill = Color(0x55E7C66A),
    codeBackground = Color(0xFFEBE5D9),
    quoteBar = Color(0xFF6C8772),
    danger = Color(0xFFB8453E),
    onDanger = Color(0xFFFDFBF7),
    dangerContainer = Color(0xFFF3DDD9),
    scrim = Color(0x661E1D1A)
)

val MidnightSlateColors = SiloColorTokens(
    background = Color(0xFF0E1621),
    surface1 = Color(0xFF15202E),
    surface2 = Color(0xFF1D2B3D),
    surface3 = Color(0xFF25364B),
    borderSubtle = Color(0xFF243549),
    borderStrong = Color(0xFF344B66),
    textPrimary = Color(0xFFE7EDF6),
    textSecondary = Color(0xFF96A7BC),
    textMuted = Color(0xFF64778F),
    accent = Color(0xFF7CB8D9),
    onAccent = Color(0xFF0B1E2A),
    accentContainer = Color(0xFF183244),
    onAccentContainer = Color(0xFFC3E3F5),
    selectionFill = Color(0x337CB8D9),
    highlightFill = Color(0x40D8B86A),
    codeBackground = Color(0xFF182535),
    quoteBar = Color(0xFF5D92B1),
    danger = Color(0xFFE3827E),
    onDanger = Color(0xFF2A1110),
    dangerContainer = Color(0xFF381F22),
    scrim = Color(0x99070C12)
)

@Immutable
data class SiloTypographyTokens(
    val brandWordmark: TextStyle,
    val screenTitle: TextStyle,
    val noteTitle: TextStyle,
    val heading1: TextStyle,
    val heading2: TextStyle,
    val heading3: TextStyle,
    val bodyLarge: TextStyle,
    val bodyMedium: TextStyle,
    val caption: TextStyle,
    val quote: TextStyle,
    val inlineCode: TextStyle,
    val labelMedium: TextStyle,
    val labelSmall: TextStyle
)

val DefaultSiloTypography = SiloTypographyTokens(
    brandWordmark = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp
    ),
    screenTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.4).sp
    ),
    noteTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    heading1 = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    heading2 = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    heading3 = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 25.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    caption = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    quote = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 26.sp
    ),
    inlineCode = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    )
)

@Immutable
data class SiloSpacingTokens(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 28.dp,
    val xxxl: Dp = 40.dp
)

@Immutable
data class SiloRadiusTokens(
    val xs: RoundedCornerShape = RoundedCornerShape(6.dp),
    val sm: RoundedCornerShape = RoundedCornerShape(10.dp),
    val md: RoundedCornerShape = RoundedCornerShape(14.dp),
    val lg: RoundedCornerShape = RoundedCornerShape(18.dp),
    val xl: RoundedCornerShape = RoundedCornerShape(24.dp),
    val pill: RoundedCornerShape = RoundedCornerShape(50)
)

@Immutable
data class SiloElevationTokens(
    val flat: Dp = 0.dp,
    val subtle: Dp = 1.dp,
    val raised: Dp = 4.dp,
    val modal: Dp = 10.dp
)

@Immutable
data class SiloMotionTokens(
    val fastMillis: Int = 140,
    val mediumMillis: Int = 220,
    val slowMillis: Int = 320,
    val standardEasing: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f),
    val emphasizedEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
)

@Immutable
data class SiloIconSizeTokens(
    val xs: Dp = 14.dp,
    val sm: Dp = 18.dp,
    val md: Dp = 20.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 36.dp
)

/**
 * Curated desaturated architectural accents for folders and tags, tuned to read clearly across
 * Obsidian Dark, Warm Paper Light, and Midnight Slate without jarring neon tones.
 */
enum class AccentSwatch(val key: String, val darkColor: Color, val lightColor: Color) {
    SAGE("sage", Color(0xFF8FB996), Color(0xFF3B6644)),
    SLATE("slate", Color(0xFF7CB8D9), Color(0xFF2E6382)),
    OCHRE("ochre", Color(0xFFD5B26E), Color(0xFF8C6822)),
    CLAY("clay", Color(0xFFD1937B), Color(0xFF8B4C35)),
    PLUM("plum", Color(0xFFB398C8), Color(0xFF66497D)),
    CEDAR("cedar", Color(0xFFC29B84), Color(0xFF734F3A)),
    TEAL("teal", Color(0xFF7DB8B2), Color(0xFF2B6B65)),
    PEWTER("pewter", Color(0xFFA5AEBC), Color(0xFF525B68));

    fun resolve(isDark: Boolean): Color = if (isDark) darkColor else lightColor

    companion object {
        fun fromKey(key: String?): AccentSwatch =
            entries.firstOrNull { it.key == key } ?: SAGE
    }
}

enum class FolderIconKey(val key: String) {
    FOLDER("folder"),
    ARCHIVE_BOX("archive_box"),
    BOOKMARK("bookmark"),
    BRIEFCASE("briefcase"),
    CODE("code"),
    COMPASS("compass"),
    JOURNAL("journal"),
    LEAF("leaf");

    companion object {
        fun fromKey(key: String?): FolderIconKey =
            entries.firstOrNull { it.key == key } ?: FOLDER
    }
}

val LocalSiloColors = staticCompositionLocalOf { ObsidianDarkColors }
val LocalSiloTypography = staticCompositionLocalOf { DefaultSiloTypography }
val LocalSiloSpacing = staticCompositionLocalOf { SiloSpacingTokens() }
val LocalSiloRadius = staticCompositionLocalOf { SiloRadiusTokens() }
val LocalSiloElevation = staticCompositionLocalOf { SiloElevationTokens() }
val LocalSiloMotion = staticCompositionLocalOf { SiloMotionTokens() }
val LocalSiloIconSizes = staticCompositionLocalOf { SiloIconSizeTokens() }
val LocalSiloThemeMode = staticCompositionLocalOf { SiloThemeMode.OBSIDIAN_DARK }
val LocalSiloHapticsEnabled = staticCompositionLocalOf { true }
val LocalSiloReducedMotion = staticCompositionLocalOf { false }
