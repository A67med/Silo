package app.silo.notes.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.silo.notes.R
import app.silo.notes.ui.theme.LocalSiloHapticsEnabled
import app.silo.notes.ui.theme.LocalSiloReducedMotion
import app.silo.notes.ui.theme.SiloMotion
import app.silo.notes.ui.theme.SiloTheme
import app.silo.notes.ui.theme.siloPressableScale

/**
 * Silo 2.0 Monolith Chamber Emblem:
 * Two interlocking architectural vault chambers forming a sculptural "S" around a centered
 * keystone diamond nexus. Scales crisply across top bars, splash screens, and empty states.
 */
@Composable
fun SiloLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    primaryColor: Color = SiloTheme.colors.textPrimary,
    secondaryColor: Color = SiloTheme.colors.textSecondary,
    accentColor: Color = SiloTheme.colors.accent
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        fun x(v: Float) = w * (v / 100f)
        fun y(v: Float) = h * (v / 100f)

        // Upper Vault Chamber
        val upperChamber = Path().apply {
            moveTo(x(26f), y(10f))
            lineTo(x(82f), y(10f))
            cubicTo(x(88f), y(10f), x(90f), y(14f), x(90f), y(20f))
            lineTo(x(90f), y(28f))
            cubicTo(x(90f), y(34f), x(86f), y(36f), x(80f), y(36f))
            lineTo(x(38f), y(36f))
            cubicTo(x(32f), y(36f), x(29f), y(40f), x(29f), y(45f))
            lineTo(x(29f), y(47f))
            lineTo(x(10f), y(38f))
            lineTo(x(10f), y(22f))
            cubicTo(x(10f), y(14f), x(17f), y(10f), x(26f), y(10f))
            close()
        }
        drawPath(path = upperChamber, color = primaryColor)

        // Lower Foundation Chamber
        val lowerChamber = Path().apply {
            moveTo(x(74f), y(90f))
            lineTo(x(18f), y(90f))
            cubicTo(x(12f), y(90f), x(10f), y(86f), x(10f), y(80f))
            lineTo(x(10f), y(72f))
            cubicTo(x(10f), y(66f), x(14f), y(64f), x(20f), y(64f))
            lineTo(x(62f), y(64f))
            cubicTo(x(68f), y(64f), x(71f), y(60f), x(71f), y(55f))
            lineTo(x(71f), y(53f))
            lineTo(x(90f), y(62f))
            lineTo(x(90f), y(78f))
            cubicTo(x(90f), y(86f), x(83f), y(90f), x(74f), y(90f))
            close()
        }
        drawPath(path = lowerChamber, color = secondaryColor)

        // Interlocking Diagonal Bridge
        val bridge = Path().apply {
            moveTo(x(10f), y(38f))
            lineTo(x(90f), y(62f))
            lineTo(x(90f), y(50f))
            cubicTo(x(90f), y(45f), x(86f), y(42f), x(81f), y(40f))
            lineTo(x(23f), y(24f))
            cubicTo(x(15f), y(22f), x(10f), y(27f), x(10f), y(34f))
            close()
        }
        drawPath(path = bridge, color = primaryColor)

        // Focal Keystone Nexus Diamond
        val keystone = Path().apply {
            moveTo(x(50f), y(38f))
            lineTo(x(62f), y(50f))
            lineTo(x(50f), y(62f))
            lineTo(x(38f), y(50f))
            close()
        }
        drawPath(path = keystone, color = accentColor)
    }
}

@Composable
fun SiloWordmark(
    modifier: Modifier = Modifier,
    showTagline: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SiloLogoMark(size = 26.dp)
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = SiloTheme.typography.brandWordmark,
                color = SiloTheme.colors.textPrimary
            )
            if (showTagline) {
                Text(
                    text = stringResource(R.string.brand_tagline),
                    style = SiloTheme.typography.labelSmall,
                    color = SiloTheme.colors.accent
                )
            }
        }
    }
}

@Composable
fun SiloEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val reducedMotion = LocalSiloReducedMotion.current
    val entranceProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            entranceProgress.animateTo(
                targetValue = 1f,
                animationSpec = SiloMotion.smoothSpring(reducedMotion = false)
            )
        } else {
            entranceProgress.snapTo(1f)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entranceProgress.value
                translationY = (1f - entranceProgress.value) * 20f
            }
            .padding(horizontal = SiloTheme.spacing.xxl, vertical = SiloTheme.spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = SiloTheme.radius.xl,
            color = SiloTheme.colors.surface1,
            border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = SiloTheme.colors.accent,
                        modifier = Modifier.size(30.dp)
                    )
                } else {
                    SiloLogoMark(size = 36.dp)
                }
            }
        }
        Spacer(modifier = Modifier.height(SiloTheme.spacing.xl))
        Text(
            text = title,
            style = SiloTheme.typography.heading2,
            color = SiloTheme.colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(SiloTheme.spacing.sm))
        Text(
            text = body,
            style = SiloTheme.typography.bodyMedium,
            color = SiloTheme.colors.textSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(SiloTheme.spacing.xl))
            Button(
                onClick = onAction,
                shape = SiloTheme.radius.pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SiloTheme.colors.accent,
                    contentColor = SiloTheme.colors.onAccent
                ),
                modifier = Modifier.siloPressableScale()
            ) {
                Text(
                    text = actionLabel,
                    style = SiloTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = SiloTheme.spacing.sm, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun rememberSiloHaptics(): () -> Unit {
    val enabled = LocalSiloHapticsEnabled.current
    val view = LocalView.current
    return remember(enabled, view) {
        {
            if (enabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
    }
}
