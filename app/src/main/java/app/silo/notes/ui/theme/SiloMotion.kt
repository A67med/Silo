package app.silo.notes.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Unified Silo 2.0 motion physics and helpers.
 * All specs automatically collapse to instant [snap] when Android reduced motion is enabled.
 */
object SiloMotion {
    fun <T> snappySpring(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) snap()
        else spring(dampingRatio = 0.82f, stiffness = 540f)

    fun <T> smoothSpring(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) snap()
        else spring(dampingRatio = 0.88f, stiffness = 360f)

    fun <T> gentleSpring(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) snap()
        else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 280f)

    fun <T> emphasizedTween(durationMillis: Int = 260, reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) snap()
        else tween(durationMillis = durationMillis, easing = SiloMotionTokens().standardEasing)
}

/**
 * Adds a tactile, restrained press-scale micro-interaction without interfering with click/longClick
 * semantics on the target composable.
 */
fun Modifier.siloPressableScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.972f
): Modifier = composed {
    val reducedMotion = LocalSiloReducedMotion.current
    if (!enabled || reducedMotion) return@composed this

    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = SiloMotion.snappySpring(reducedMotion = false),
        label = "SiloPressScale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    waitForUpOrCancellation()
                    isPressed = false
                }
            }
        }
}

/**
 * Subtle living status dot that breathes gently while saving and settles calmly once saved.
 */
@Composable
fun SiloStatusPulseDot(
    isPulsing: Boolean,
    activeColor: Color,
    settledColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 7.dp
) {
    val reducedMotion = LocalSiloReducedMotion.current
    val alpha = if (isPulsing && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "SavePulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650),
                repeatMode = RepeatMode.Reverse
            ),
            label = "SavePulseAlpha"
        ).value
    } else {
        1f
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { this.alpha = alpha }
            .clip(CircleShape)
            .background(if (isPulsing) activeColor else settledColor)
    )
}
