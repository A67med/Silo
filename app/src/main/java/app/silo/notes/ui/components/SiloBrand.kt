package app.silo.notes.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.silo.notes.R
import app.silo.notes.ui.theme.LocalSiloHapticsEnabled
import app.silo.notes.ui.theme.SiloTheme

/**
 * Architectural Silo emblem: an arched containment vessel housing three ordered thought strata.
 * Rendered crisply with Canvas geometry at any density.
 */
@Composable
fun SiloLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val frameColor = SiloTheme.colors.textPrimary
    val accentColor = SiloTheme.colors.accent
    val mutedBarColor = SiloTheme.colors.textSecondary

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = (w * 0.075f).coerceAtLeast(1.8f)

        val left = w * 0.16f
        val right = w * 0.84f
        val top = h * 0.08f
        val bottom = h * 0.92f
        val vesselWidth = right - left
        val archRadius = vesselWidth / 2f
        val baseCorner = w * 0.12f

        val vesselPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(left, top, right, bottom),
                    topLeft = CornerRadius(archRadius, archRadius),
                    topRight = CornerRadius(archRadius, archRadius),
                    bottomLeft = CornerRadius(baseCorner, baseCorner),
                    bottomRight = CornerRadius(baseCorner, baseCorner)
                )
            )
        }

        drawPath(
            path = vesselPath,
            color = frameColor,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val barHeight = h * 0.115f
        val barCorner = CornerRadius(barHeight / 2f, barHeight / 2f)
        val innerLeft = left + vesselWidth * 0.17f

        // Top focal thought block
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(innerLeft, top + (bottom - top) * 0.30f),
            size = Size(vesselWidth * 0.48f, barHeight),
            cornerRadius = barCorner
        )
        // Middle primary body block
        drawRoundRect(
            color = frameColor,
            topLeft = Offset(innerLeft, top + (bottom - top) * 0.50f),
            size = Size(vesselWidth * 0.66f, barHeight),
            cornerRadius = barCorner
        )
        // Base anchored block
        drawRoundRect(
            color = mutedBarColor,
            topLeft = Offset(innerLeft, top + (bottom - top) * 0.70f),
            size = Size(vesselWidth * 0.54f, barHeight),
            cornerRadius = barCorner
        )
    }
}

@Composable
fun SiloWordmark(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
    ) {
        SiloLogoMark(size = 24.dp)
        Text(
            text = stringResource(R.string.app_name),
            style = SiloTheme.typography.brandWordmark,
            color = SiloTheme.colors.textPrimary
        )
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SiloTheme.spacing.xxl, vertical = SiloTheme.spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SiloTheme.colors.textMuted,
                modifier = Modifier.size(SiloTheme.iconSizes.xl)
            )
        } else {
            SiloLogoMark(size = 38.dp)
        }
        Spacer(modifier = Modifier.height(SiloTheme.spacing.lg))
        Text(
            text = title,
            style = SiloTheme.typography.heading3,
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
                )
            ) {
                Text(
                    text = actionLabel,
                    style = SiloTheme.typography.labelMedium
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
