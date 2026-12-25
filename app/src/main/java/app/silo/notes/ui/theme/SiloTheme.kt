package app.silo.notes.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

object SiloTheme {
    val colors: SiloColorTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSiloColors.current

    val typography: SiloTypographyTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSiloTypography.current

    val spacing: SiloSpacingTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSiloSpacing.current

    val radius: SiloRadiusTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSiloRadius.current

    val elevation: SiloElevationTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSiloElevation.current

    val motion: SiloMotionTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSiloMotion.current

    val iconSizes: SiloIconSizeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSiloIconSizes.current

    val mode: SiloThemeMode
        @Composable
        @ReadOnlyComposable
        get() = LocalSiloThemeMode.current
}

@Composable
fun SiloTheme(
    themeMode: SiloThemeMode = SiloThemeMode.OBSIDIAN_DARK,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val target = when (themeMode) {
        SiloThemeMode.OBSIDIAN_DARK -> ObsidianDarkColors
        SiloThemeMode.WARM_PAPER_LIGHT -> WarmPaperLightColors
        SiloThemeMode.MIDNIGHT_SLATE -> MidnightSlateColors
    }

    val duration = if (reducedMotion) 0 else 220
    val animatedColors = SiloColorTokens(
        background = animateThemeColor(target.background, duration),
        surface1 = animateThemeColor(target.surface1, duration),
        surface2 = animateThemeColor(target.surface2, duration),
        surface3 = animateThemeColor(target.surface3, duration),
        borderSubtle = animateThemeColor(target.borderSubtle, duration),
        borderStrong = animateThemeColor(target.borderStrong, duration),
        textPrimary = animateThemeColor(target.textPrimary, duration),
        textSecondary = animateThemeColor(target.textSecondary, duration),
        textMuted = animateThemeColor(target.textMuted, duration),
        accent = animateThemeColor(target.accent, duration),
        onAccent = animateThemeColor(target.onAccent, duration),
        accentContainer = animateThemeColor(target.accentContainer, duration),
        onAccentContainer = animateThemeColor(target.onAccentContainer, duration),
        selectionFill = animateThemeColor(target.selectionFill, duration),
        highlightFill = animateThemeColor(target.highlightFill, duration),
        codeBackground = animateThemeColor(target.codeBackground, duration),
        quoteBar = animateThemeColor(target.quoteBar, duration),
        danger = animateThemeColor(target.danger, duration),
        onDanger = animateThemeColor(target.onDanger, duration),
        dangerContainer = animateThemeColor(target.dangerContainer, duration),
        scrim = animateThemeColor(target.scrim, duration)
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !themeMode.isDark
            controller.isAppearanceLightNavigationBars = !themeMode.isDark
        }
    }

    val materialColorScheme = toMaterialColorScheme(animatedColors, themeMode.isDark)
    val selectionColors = remember(animatedColors.accent, animatedColors.selectionFill) {
        TextSelectionColors(
            handleColor = animatedColors.accent,
            backgroundColor = animatedColors.selectionFill
        )
    }

    CompositionLocalProvider(
        LocalSiloColors provides animatedColors,
        LocalSiloTypography provides DefaultSiloTypography,
        LocalSiloThemeMode provides themeMode,
        LocalSiloHapticsEnabled provides hapticsEnabled,
        LocalSiloReducedMotion provides reducedMotion,
        LocalTextSelectionColors provides selectionColors
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            content = content
        )
    }
}

@Composable
private fun animateThemeColor(target: Color, durationMillis: Int): Color =
    if (durationMillis == 0) target
    else animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = durationMillis),
        label = "SiloThemeColor"
    ).value

private fun toMaterialColorScheme(tokens: SiloColorTokens, isDark: Boolean): ColorScheme =
    if (isDark) {
        darkColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            primaryContainer = tokens.accentContainer,
            onPrimaryContainer = tokens.onAccentContainer,
            secondary = tokens.accent,
            onSecondary = tokens.onAccent,
            secondaryContainer = tokens.surface2,
            onSecondaryContainer = tokens.textPrimary,
            background = tokens.background,
            onBackground = tokens.textPrimary,
            surface = tokens.surface1,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.surface2,
            onSurfaceVariant = tokens.textSecondary,
            surfaceContainerLowest = tokens.background,
            surfaceContainerLow = tokens.surface1,
            surfaceContainer = tokens.surface2,
            surfaceContainerHigh = tokens.surface3,
            surfaceContainerHighest = tokens.surface3,
            outline = tokens.borderStrong,
            outlineVariant = tokens.borderSubtle,
            error = tokens.danger,
            onError = tokens.onDanger,
            errorContainer = tokens.dangerContainer,
            onErrorContainer = tokens.danger,
            scrim = tokens.scrim
        )
    } else {
        lightColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            primaryContainer = tokens.accentContainer,
            onPrimaryContainer = tokens.onAccentContainer,
            secondary = tokens.accent,
            onSecondary = tokens.onAccent,
            secondaryContainer = tokens.surface2,
            onSecondaryContainer = tokens.textPrimary,
            background = tokens.background,
            onBackground = tokens.textPrimary,
            surface = tokens.surface1,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.surface2,
            onSurfaceVariant = tokens.textSecondary,
            surfaceContainerLowest = tokens.background,
            surfaceContainerLow = tokens.surface1,
            surfaceContainer = tokens.surface2,
            surfaceContainerHigh = tokens.surface3,
            surfaceContainerHighest = tokens.surface3,
            outline = tokens.borderStrong,
            outlineVariant = tokens.borderSubtle,
            error = tokens.danger,
            onError = tokens.onDanger,
            errorContainer = tokens.dangerContainer,
            onErrorContainer = tokens.danger,
            scrim = tokens.scrim
        )
    }
