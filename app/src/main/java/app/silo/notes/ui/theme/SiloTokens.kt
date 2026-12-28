package app.silo.notes.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class SiloThemeMode {
    OBSIDIAN_DARK,
    OLED_BLACK,
    WARM_PAPER_LIGHT,
    NORDIC_MIST_LIGHT,
    MIDNIGHT_SLATE,
    SEPIA_PARCHMENT;

    val isDark: Boolean
        get() = this == OBSIDIAN_DARK || this == OLED_BLACK || this == MIDNIGHT_SLATE
}

/**
 * Curated accent presets that harmonize across every light and dark theme without neon clash.
 * Signature Silo 2.0 default is EMBER (warm editorial terracotta).
 */
enum class SiloAccentPreset(
    val key: String,
    val darkAccent: Color,
    val lightAccent: Color,
    val onDarkAccent: Color = Color(0xFF14110F),
    val onLightAccent: Color = Color(0xFFFAF8F5)
) {
    EMBER("ember", Color(0xFFE08363), Color(0xFFB84D2C)),
    SAGE("sage", Color(0xFF83BC92), Color(0xFF2E6640)),
    COBALT("cobalt", Color(0xFF72AEE8), Color(0xFF1D5CA8)),
    AMBER("amber", Color(0xFFE2B45C), Color(0xFF9A6A10)),
    PLUM("plum", Color(0xFFBC99DB), Color(0xFF6B4494)),
    TEAL("teal", Color(0xFF62C2B8), Color(0xFF19756C)),
    ROSE("rose", Color(0xFFE18B97), Color(0xFFA63D4E)),
    MONOCHROME(
        key = "mono",
        darkAccent = Color(0xFFE8E6E1),
        lightAccent = Color(0xFF22211E),
        onDarkAccent = Color(0xFF111214),
        onLightAccent = Color(0xFFF8F6F1)
    );

    fun resolveAccent(isDark: Boolean): Color = if (isDark) darkAccent else lightAccent
    fun resolveOnAccent(isDark: Boolean): Color = if (isDark) onDarkAccent else onLightAccent

    companion object {
        fun fromKey(key: String?): SiloAccentPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true) }
                ?: EMBER
    }
}

enum class SiloFontStyle {
    EDITORIAL,
    MODERN_SANS,
    CLASSIC_SERIF,
    STUDIO_MONO
}

enum class SiloFontScale(val multiplier: Float) {
    SMALL(0.90f),
    DEFAULT(1.00f),
    LARGE(1.12f),
    EXTRA_LARGE(1.24f)
}

enum class SiloLineSpacing(val multiplier: Float) {
    COMPACT(1.32f),
    COMFORTABLE(1.56f),
    RELAXED(1.78f)
}

enum class SiloParagraphSpacing(val blockGap: Dp) {
    TIGHT(4.dp),
    BALANCED(9.dp),
    GENEROUS(15.dp)
}

enum class SiloCardStyle {
    ELEVATED,
    OUTLINED,
    MINIMAL
}

enum class SiloLayoutDensity {
    COMPACT,
    COMFORTABLE,
    SPACIOUS
}

enum class SiloNavBarStyle {
    FLOATING_PILL,
    DOCKED,
    COMPACT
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
    val calloutBackground: Color,
    val codeBackground: Color,
    val quoteBar: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val scrim: Color
)

val ObsidianDarkColors = SiloColorTokens(
    background = Color(0xFF0F1012),
    surface1 = Color(0xFF16181C),
    surface2 = Color(0xFF1E2127),
    surface3 = Color(0xFF262A32),
    borderSubtle = Color(0xFF252931),
    borderStrong = Color(0xFF363C47),
    textPrimary = Color(0xFFF3F1EC),
    textSecondary = Color(0xFFA6AAB6),
    textMuted = Color(0xFF6E7482),
    accent = Color(0xFFE08363),
    onAccent = Color(0xFF18100C),
    accentContainer = Color(0xFF2D1E19),
    onAccentContainer = Color(0xFFF5C9B9),
    selectionFill = Color(0x38E08363),
    highlightFill = Color(0x4ADBB75C),
    calloutBackground = Color(0xFF1A1D23),
    codeBackground = Color(0xFF1A1D24),
    quoteBar = Color(0xFFC06E52),
    danger = Color(0xFFE37872),
    onDanger = Color(0xFF2A100F),
    dangerContainer = Color(0xFF361C1B),
    scrim = Color(0xA607080A)
)

val OledBlackColors = SiloColorTokens(
    background = Color(0xFF000000),
    surface1 = Color(0xFF0C0D0F),
    surface2 = Color(0xFF15171B),
    surface3 = Color(0xFF1E2127),
    borderSubtle = Color(0xFF1B1E24),
    borderStrong = Color(0xFF2E333D),
    textPrimary = Color(0xFFF5F4F0),
    textSecondary = Color(0xFFA0A5B1),
    textMuted = Color(0xFF646A78),
    accent = Color(0xFFE08363),
    onAccent = Color(0xFF160E0A),
    accentContainer = Color(0xFF261813),
    onAccentContainer = Color(0xFFF4C8B8),
    selectionFill = Color(0x3BE08363),
    highlightFill = Color(0x4ADBB75C),
    calloutBackground = Color(0xFF111317),
    codeBackground = Color(0xFF111318),
    quoteBar = Color(0xFFC26E52),
    danger = Color(0xFFE57B75),
    onDanger = Color(0xFF2A0F0E),
    dangerContainer = Color(0xFF331817),
    scrim = Color(0xBF000000)
)

val WarmPaperLightColors = SiloColorTokens(
    background = Color(0xFFF7F4ED),
    surface1 = Color(0xFFFFFDFA),
    surface2 = Color(0xFFEDE7DC),
    surface3 = Color(0xFFFFFFFF),
    borderSubtle = Color(0xFFE3DCCE),
    borderStrong = Color(0xFFC9C0AE),
    textPrimary = Color(0xFF1B1A17),
    textSecondary = Color(0xFF5C5850),
    textMuted = Color(0xFF8C867A),
    accent = Color(0xFFB84D2C),
    onAccent = Color(0xFFFAF7F2),
    accentContainer = Color(0xFFF4E2DA),
    onAccentContainer = Color(0xFF4D1E10),
    selectionFill = Color(0x28B84D2C),
    highlightFill = Color(0x66ECC85F),
    calloutBackground = Color(0xFFF1EBE0),
    codeBackground = Color(0xFFEDE7DC),
    quoteBar = Color(0xFFC56E52),
    danger = Color(0xFFBA413A),
    onDanger = Color(0xFFFEFBF7),
    dangerContainer = Color(0xFFF6DEDB),
    scrim = Color(0x661B1A17)
)

val NordicMistLightColors = SiloColorTokens(
    background = Color(0xFFF2F5F9),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFE7EDF4),
    surface3 = Color(0xFFFFFFFF),
    borderSubtle = Color(0xFFDCE4EE),
    borderStrong = Color(0xFFBCC8D8),
    textPrimary = Color(0xFF151C26),
    textSecondary = Color(0xFF4F5D70),
    textMuted = Color(0xFF7D8C9F),
    accent = Color(0xFF1D5CA8),
    onAccent = Color(0xFFF8FAFC),
    accentContainer = Color(0xFFDCE9F8),
    onAccentContainer = Color(0xFF10325C),
    selectionFill = Color(0x261D5CA8),
    highlightFill = Color(0x66F0CA60),
    calloutBackground = Color(0xFFEBF0F7),
    codeBackground = Color(0xFFE8EEF5),
    quoteBar = Color(0xFF4F81BC),
    danger = Color(0xFFC23F43),
    onDanger = Color(0xFFFFFFFF),
    dangerContainer = Color(0xFFF8DFE0),
    scrim = Color(0x66151C26)
)

val MidnightSlateColors = SiloColorTokens(
    background = Color(0xFF0B1220),
    surface1 = Color(0xFF121C2E),
    surface2 = Color(0xFF1A273E),
    surface3 = Color(0xFF22334F),
    borderSubtle = Color(0xFF1F304B),
    borderStrong = Color(0xFF31486C),
    textPrimary = Color(0xFFEAF0F8),
    textSecondary = Color(0xFF97AAC2),
    textMuted = Color(0xFF627894),
    accent = Color(0xFF72AEE8),
    onAccent = Color(0xFF091A2B),
    accentContainer = Color(0xFF172D46),
    onAccentContainer = Color(0xFFC5E1FA),
    selectionFill = Color(0x3672AEE8),
    highlightFill = Color(0x4ADBB75C),
    calloutBackground = Color(0xFF142136),
    codeBackground = Color(0xFF142136),
    quoteBar = Color(0xFF5A90C4),
    danger = Color(0xFFE47F7C),
    onDanger = Color(0xFF2A1110),
    dangerContainer = Color(0xFF3A1F24),
    scrim = Color(0xA6060B14)
)

val SepiaParchmentColors = SiloColorTokens(
    background = Color(0xFFF2E9DA),
    surface1 = Color(0xFFFAF4E8),
    surface2 = Color(0xFFE8DCC8),
    surface3 = Color(0xFFFDF9F0),
    borderSubtle = Color(0xFFDCCEB7),
    borderStrong = Color(0xFFC2B094),
    textPrimary = Color(0xFF2B2218),
    textSecondary = Color(0xFF635340),
    textMuted = Color(0xFF917F69),
    accent = Color(0xFF9C4A2B),
    onAccent = Color(0xFFFAF4E8),
    accentContainer = Color(0xFFECD6C6),
    onAccentContainer = Color(0xFF471E0F),
    selectionFill = Color(0x2B9C4A2B),
    highlightFill = Color(0x66E4B94D),
    calloutBackground = Color(0xFFECE1CE),
    codeBackground = Color(0xFFE8DCC8),
    quoteBar = Color(0xFFB16A4C),
    danger = Color(0xFFAF3B34),
    onDanger = Color(0xFFFAF4E8),
    dangerContainer = Color(0xFFF0D5D0),
    scrim = Color(0x662B2218)
)

fun resolveSiloColors(
    themeMode: SiloThemeMode,
    accentPreset: SiloAccentPreset
): SiloColorTokens {
    val base = when (themeMode) {
        SiloThemeMode.OBSIDIAN_DARK -> ObsidianDarkColors
        SiloThemeMode.OLED_BLACK -> OledBlackColors
        SiloThemeMode.WARM_PAPER_LIGHT -> WarmPaperLightColors
        SiloThemeMode.NORDIC_MIST_LIGHT -> NordicMistLightColors
        SiloThemeMode.MIDNIGHT_SLATE -> MidnightSlateColors
        SiloThemeMode.SEPIA_PARCHMENT -> SepiaParchmentColors
    }
    val isDark = themeMode.isDark
    val accent = accentPreset.resolveAccent(isDark)
    val onAccent = accentPreset.resolveOnAccent(isDark)
    val accentContainer = if (isDark) {
        lerp(base.surface1, accent, 0.20f)
    } else {
        lerp(base.surface1, accent, 0.14f)
    }
    val onAccentContainer = if (isDark) {
        lerp(accent, Color.White, 0.42f)
    } else {
        lerp(accent, Color.Black, 0.36f)
    }
    return base.copy(
        accent = accent,
        onAccent = onAccent,
        accentContainer = accentContainer,
        onAccentContainer = onAccentContainer,
        selectionFill = accent.copy(alpha = if (isDark) 0.24f else 0.18f),
        quoteBar = accent.copy(alpha = 0.78f)
    )
}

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

fun buildSiloTypography(
    fontStyle: SiloFontStyle = SiloFontStyle.EDITORIAL,
    fontScale: SiloFontScale = SiloFontScale.DEFAULT,
    lineSpacing: SiloLineSpacing = SiloLineSpacing.COMFORTABLE
): SiloTypographyTokens {
    val displayFamily = when (fontStyle) {
        SiloFontStyle.EDITORIAL -> FontFamily.Serif
        SiloFontStyle.MODERN_SANS -> FontFamily.SansSerif
        SiloFontStyle.CLASSIC_SERIF -> FontFamily.Serif
        SiloFontStyle.STUDIO_MONO -> FontFamily.Monospace
    }
    val bodyFamily = when (fontStyle) {
        SiloFontStyle.EDITORIAL -> FontFamily.SansSerif
        SiloFontStyle.MODERN_SANS -> FontFamily.SansSerif
        SiloFontStyle.CLASSIC_SERIF -> FontFamily.Serif
        SiloFontStyle.STUDIO_MONO -> FontFamily.Monospace
    }
    val s = fontScale.multiplier
    val lh = lineSpacing.multiplier

    return SiloTypographyTokens(
        brandWordmark = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 27.sp,
            letterSpacing = (-0.4).sp
        ),
        screenTitle = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            letterSpacing = (-0.5).sp
        ),
        noteTitle = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * s).sp,
            lineHeight = (28f * s * 1.28f).sp,
            letterSpacing = (-0.6).sp
        ),
        heading1 = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (23f * s).sp,
            lineHeight = (23f * s * 1.32f).sp,
            letterSpacing = (-0.3).sp
        ),
        heading2 = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (19.5f * s).sp,
            lineHeight = (19.5f * s * 1.36f).sp,
            letterSpacing = (-0.2).sp
        ),
        heading3 = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (17f * s).sp,
            lineHeight = (17f * s * 1.38f).sp,
            letterSpacing = (-0.1).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (16f * s).sp,
            lineHeight = (16f * s * lh).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * s.coerceAtMost(1.1f)).sp,
            lineHeight = (14f * s.coerceAtMost(1.1f) * 1.48f).sp
        ),
        caption = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13f * s.coerceAtMost(1.08f)).sp,
            lineHeight = (13f * s.coerceAtMost(1.08f) * 1.45f).sp
        ),
        quote = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal,
            fontSize = (16.5f * s).sp,
            lineHeight = (16.5f * s * lh).sp
        ),
        inlineCode = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * s).sp,
            lineHeight = (13.5f * s * 1.52f).sp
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
}

val DefaultSiloTypography = buildSiloTypography()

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
    val md: RoundedCornerShape = RoundedCornerShape(16.dp),
    val lg: RoundedCornerShape = RoundedCornerShape(20.dp),
    val xl: RoundedCornerShape = RoundedCornerShape(26.dp),
    val pill: RoundedCornerShape = RoundedCornerShape(50)
)

@Immutable
data class SiloElevationTokens(
    val flat: Dp = 0.dp,
    val subtle: Dp = 1.dp,
    val raised: Dp = 5.dp,
    val modal: Dp = 12.dp
)

@Immutable
data class SiloMotionTokens(
    val fastMillis: Int = 140,
    val mediumMillis: Int = 240,
    val slowMillis: Int = 360,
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
 * all six Silo themes.
 */
enum class AccentSwatch(val key: String, val darkColor: Color, val lightColor: Color) {
    EMBER("ember", Color(0xFFE08363), Color(0xFFB84D2C)),
    SAGE("sage", Color(0xFF83BC92), Color(0xFF2E6640)),
    SLATE("slate", Color(0xFF72AEE8), Color(0xFF1D5CA8)),
    OCHRE("ochre", Color(0xFFE2B45C), Color(0xFF9A6A10)),
    CLAY("clay", Color(0xFFD9957E), Color(0xFF8B4C35)),
    PLUM("plum", Color(0xFFBC99DB), Color(0xFF6B4494)),
    TEAL("teal", Color(0xFF62C2B8), Color(0xFF19756C)),
    PEWTER("pewter", Color(0xFFA5AEBC), Color(0xFF525B68));

    fun resolve(isDark: Boolean): Color = if (isDark) darkColor else lightColor

    companion object {
        fun fromKey(key: String?): AccentSwatch =
            entries.firstOrNull { it.key == key } ?: EMBER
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
val LocalSiloAccentPreset = staticCompositionLocalOf { SiloAccentPreset.EMBER }
val LocalSiloCardStyle = staticCompositionLocalOf { SiloCardStyle.ELEVATED }
val LocalSiloDensity = staticCompositionLocalOf { SiloLayoutDensity.COMFORTABLE }
val LocalSiloNavBarStyle = staticCompositionLocalOf { SiloNavBarStyle.FLOATING_PILL }
val LocalSiloParagraphSpacing = staticCompositionLocalOf { SiloParagraphSpacing.BALANCED }
val LocalSiloHapticsEnabled = staticCompositionLocalOf { true }
val LocalSiloReducedMotion = staticCompositionLocalOf { false }
