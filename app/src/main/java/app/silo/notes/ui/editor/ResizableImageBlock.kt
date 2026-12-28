@file:Suppress("DEPRECATION")

package app.silo.notes.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.silo.notes.R
import app.silo.notes.core.BidiTextUtils
import app.silo.notes.domain.model.BlockAlignment
import app.silo.notes.domain.model.ImageAttachment
import app.silo.notes.domain.model.ImageCropPreset
import app.silo.notes.domain.model.ImageLayoutConfig
import app.silo.notes.ui.components.rememberSiloHaptics
import app.silo.notes.ui.theme.LocalSiloReducedMotion
import app.silo.notes.ui.theme.SiloMotion
import app.silo.notes.ui.theme.SiloTheme
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.io.File
import kotlin.math.roundToInt

/**
 * Word-like interactive image block with:
 * - Corner & edge drag handles for smooth live resizing (width + optional aspect ratio override)
 * - Aspect ratio lock/unlock toggle
 * - Left / Center / Right alignment
 * - Quick size & crop presets
 * - Replace, Fullscreen, and Delete contextual controls
 * - Downsampled Coil loading for smooth memory efficiency on large photos
 */
@Composable
fun ResizableImageBlock(
    block: EditableBlockState,
    isSelected: Boolean,
    externalSyncRevision: Long,
    attachment: ImageAttachment?,
    resolveFile: (String) -> File,
    readOnly: Boolean,
    onSelect: () -> Unit,
    onImageLayoutCommitted: (ImageLayoutConfig) -> Unit,
    onCaptionChanged: (String, Int, Int) -> Unit,
    onReplaceImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onOpenFullscreen: (File, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val tick = rememberSiloHaptics()
    val reducedMotion = LocalSiloReducedMotion.current
    val appLayoutDir = LocalLayoutDirection.current

    val file = remember(attachment?.relativePath) {
        attachment?.relativePath?.let(resolveFile)?.takeIf { it.exists() }
    }

    val naturalAspectRatio = remember(attachment?.width, attachment?.height) {
        if (attachment != null && attachment.width > 0 && attachment.height > 0) {
            (attachment.width.toFloat() / attachment.height.toFloat())
                .coerceIn(ImageLayoutConfig.MIN_ASPECT_RATIO, ImageLayoutConfig.MAX_ASPECT_RATIO)
        } else {
            4f / 3f
        }
    }

    val persisted = block.imageLayout.normalized()
    var liveWidthFraction by remember(block.id, persisted.widthFraction) {
        mutableFloatStateOf(persisted.widthFraction)
    }
    var liveAspectRatio by remember(block.id, persisted.aspectRatioOverride, persisted.cropPreset, naturalAspectRatio) {
        mutableFloatStateOf(
            persisted.cropPreset.aspectRatio
                ?: persisted.aspectRatioOverride
                ?: naturalAspectRatio
        )
    }
    var isDraggingHandle by remember(block.id) { mutableStateOf(false) }

    val frameBorderColor by animateColorAsState(
        targetValue = if (isSelected && !readOnly) SiloTheme.colors.accent else SiloTheme.colors.borderSubtle,
        animationSpec = SiloMotion.snappySpring(reducedMotion),
        label = "ImageFrameBorder"
    )

    val horizontalAlignment = when (persisted.alignment) {
        BlockAlignment.START -> Alignment.Start
        BlockAlignment.CENTER -> Alignment.CenterHorizontally
        BlockAlignment.END -> Alignment.End
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = SiloTheme.spacing.sm),
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = when (persisted.alignment) {
                BlockAlignment.START -> Alignment.CenterStart
                BlockAlignment.CENTER -> Alignment.Center
                BlockAlignment.END -> Alignment.CenterEnd
            }
        ) {
            val containerMaxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(120f)
            val renderedWidthDp = (maxWidth * liveWidthFraction).coerceAtLeast(88.dp)
            val renderedHeightDp = (renderedWidthDp / liveAspectRatio).coerceIn(72.dp, 540.dp)

            val decodeWidthPx = with(density) { renderedWidthDp.toPx() }.roundToInt().coerceIn(256, 1600)
            val decodeHeightPx = with(density) { renderedHeightDp.toPx() }.roundToInt().coerceIn(256, 1600)

            Box(
                modifier = Modifier
                    .width(renderedWidthDp)
                    .height(renderedHeightDp)
                    .testTag("resizable_image_container_${block.id}")
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(SiloTheme.radius.md)
                        .clickable {
                            if (readOnly) {
                                if (file != null) onOpenFullscreen(file, block.text)
                            } else if (isSelected && file != null) {
                                onOpenFullscreen(file, block.text)
                            } else {
                                tick()
                                onSelect()
                            }
                        },
                    shape = SiloTheme.radius.md,
                    color = SiloTheme.colors.surface1,
                    border = BorderStroke(
                        width = if (isSelected && !readOnly) 2.dp else 1.dp,
                        color = frameBorderColor
                    )
                ) {
                    if (file != null) {
                        val contentScale = if (persisted.cropPreset != ImageCropPreset.ORIGINAL || !persisted.lockAspectRatio) {
                            ContentScale.Crop
                        } else {
                            ContentScale.Fit
                        }
                        val request = remember(file, decodeWidthPx, decodeHeightPx) {
                            ImageRequest.Builder(context)
                                .data(file)
                                .size(decodeWidthPx, decodeHeightPx)
                                .crossfade(true)
                                .build()
                        }
                        AsyncImage(
                            model = request,
                            contentDescription = block.text.ifBlank { stringResource(R.string.block_image) },
                            contentScale = contentScale,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(SiloTheme.spacing.lg),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BrokenImage,
                                contentDescription = null,
                                tint = SiloTheme.colors.textMuted
                            )
                            Text(
                                text = stringResource(R.string.editor_image_missing),
                                style = SiloTheme.typography.bodyMedium,
                                color = SiloTheme.colors.textSecondary,
                                modifier = Modifier.padding(start = SiloTheme.spacing.sm)
                            )
                        }
                    }
                }

                // Live resize badge during drag
                androidx.compose.animation.AnimatedVisibility(
                    visible = isDraggingHandle,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                ) {
                    Surface(
                        shape = SiloTheme.radius.pill,
                        color = SiloTheme.colors.scrim
                    ) {
                        val pct = (liveWidthFraction * 100f).roundToInt()
                        val ratioFormatted = String.format(java.util.Locale.US, "%.2f", liveAspectRatio)
                        Text(
                            text = "$pct% · ${ratioFormatted}:1",
                            style = SiloTheme.typography.labelSmall,
                            color = SiloTheme.colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Word-like interactive drag handles when selected in edit mode
                if (isSelected && !readOnly && file != null) {
                    fun commitLiveLayout() {
                        isDraggingHandle = false
                        val aspectChanged = !persisted.lockAspectRatio
                        val committed = persisted.copy(
                            widthFraction = liveWidthFraction.coerceIn(
                                ImageLayoutConfig.MIN_WIDTH_FRACTION,
                                ImageLayoutConfig.MAX_WIDTH_FRACTION
                            ),
                            aspectRatioOverride = if (aspectChanged) {
                                liveAspectRatio.coerceIn(
                                    ImageLayoutConfig.MIN_ASPECT_RATIO,
                                    ImageLayoutConfig.MAX_ASPECT_RATIO
                                )
                            } else {
                                persisted.aspectRatioOverride
                            },
                            cropPreset = if (aspectChanged) ImageCropPreset.ORIGINAL else persisted.cropPreset
                        ).normalized()
                        onImageLayoutCommitted(committed)
                    }

                    // Bottom-End corner handle (primary resize handle)
                    CornerResizeHandle(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .testTag("image_resize_handle_bottom_end_${block.id}"),
                        onDragStart = { isDraggingHandle = true; tick() },
                        onDragDelta = { dx, dy ->
                            val nextFraction = (liveWidthFraction + dx / containerMaxWidthPx)
                                .coerceIn(ImageLayoutConfig.MIN_WIDTH_FRACTION, ImageLayoutConfig.MAX_WIDTH_FRACTION)
                            liveWidthFraction = nextFraction
                            if (!persisted.lockAspectRatio) {
                                val currW = containerMaxWidthPx * nextFraction
                                val currH = (currW / liveAspectRatio + dy).coerceIn(72f, containerMaxWidthPx * 2.2f)
                                liveAspectRatio = (currW / currH)
                                    .coerceIn(ImageLayoutConfig.MIN_ASPECT_RATIO, ImageLayoutConfig.MAX_ASPECT_RATIO)
                            }
                        },
                        onDragEnd = ::commitLiveLayout
                    )

                    // Bottom-Start corner handle
                    CornerResizeHandle(
                        modifier = Modifier.align(Alignment.BottomStart),
                        onDragStart = { isDraggingHandle = true; tick() },
                        onDragDelta = { dx, dy ->
                            val nextFraction = (liveWidthFraction - dx / containerMaxWidthPx)
                                .coerceIn(ImageLayoutConfig.MIN_WIDTH_FRACTION, ImageLayoutConfig.MAX_WIDTH_FRACTION)
                            liveWidthFraction = nextFraction
                            if (!persisted.lockAspectRatio) {
                                val currW = containerMaxWidthPx * nextFraction
                                val currH = (currW / liveAspectRatio + dy).coerceIn(72f, containerMaxWidthPx * 2.2f)
                                liveAspectRatio = (currW / currH)
                                    .coerceIn(ImageLayoutConfig.MIN_ASPECT_RATIO, ImageLayoutConfig.MAX_ASPECT_RATIO)
                            }
                        },
                        onDragEnd = ::commitLiveLayout
                    )

                    // Top-End corner handle
                    CornerResizeHandle(
                        modifier = Modifier.align(Alignment.TopEnd),
                        onDragStart = { isDraggingHandle = true; tick() },
                        onDragDelta = { dx, _ ->
                            liveWidthFraction = (liveWidthFraction + dx / containerMaxWidthPx)
                                .coerceIn(ImageLayoutConfig.MIN_WIDTH_FRACTION, ImageLayoutConfig.MAX_WIDTH_FRACTION)
                        },
                        onDragEnd = ::commitLiveLayout
                    )

                    // Top-Start corner handle
                    CornerResizeHandle(
                        modifier = Modifier.align(Alignment.TopStart),
                        onDragStart = { isDraggingHandle = true; tick() },
                        onDragDelta = { dx, _ ->
                            liveWidthFraction = (liveWidthFraction - dx / containerMaxWidthPx)
                                .coerceIn(ImageLayoutConfig.MIN_WIDTH_FRACTION, ImageLayoutConfig.MAX_WIDTH_FRACTION)
                        },
                        onDragEnd = ::commitLiveLayout
                    )

                    // Bottom-center height handle (allows free height resize when unlocked or gentle zoom)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp)
                            .size(width = 36.dp, height = 14.dp)
                            .pointerInput(block.id, persisted.lockAspectRatio, containerMaxWidthPx) {
                                detectDragGestures(
                                    onDragStart = { isDraggingHandle = true; tick() },
                                    onDragEnd = { commitLiveLayout() },
                                    onDragCancel = { commitLiveLayout() },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (!persisted.lockAspectRatio) {
                                            val currW = containerMaxWidthPx * liveWidthFraction
                                            val currH = (currW / liveAspectRatio + dragAmount.y)
                                                .coerceIn(72f, containerMaxWidthPx * 2.2f)
                                            liveAspectRatio = (currW / currH)
                                                .coerceIn(ImageLayoutConfig.MIN_ASPECT_RATIO, ImageLayoutConfig.MAX_ASPECT_RATIO)
                                        } else {
                                            liveWidthFraction = (liveWidthFraction + dragAmount.y / containerMaxWidthPx)
                                                .coerceIn(ImageLayoutConfig.MIN_WIDTH_FRACTION, ImageLayoutConfig.MAX_WIDTH_FRACTION)
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 28.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(SiloTheme.colors.accent)
                        )
                    }
                }
            }
        }

        // Contextual Image Controls Bar (Alignment, Presets, Aspect Lock, Crop, Replace, Fullscreen, Delete)
        AnimatedVisibility(
            visible = isSelected && !readOnly,
            enter = expandVertically(SiloMotion.smoothSpring(reducedMotion)) + fadeIn(),
            exit = shrinkVertically(SiloMotion.smoothSpring(reducedMotion)) + fadeOut()
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = SiloTheme.radius.md,
                color = SiloTheme.colors.surface2,
                border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = SiloTheme.spacing.sm, vertical = SiloTheme.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                ) {
                    // Row 1: Alignment + Aspect Lock + Replace + Fullscreen + Delete
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImageControlIconPill(
                            icon = Icons.AutoMirrored.Outlined.FormatAlignLeft,
                            contentDescription = stringResource(R.string.align_start),
                            selected = persisted.alignment == BlockAlignment.START,
                            onClick = {
                                tick()
                                onImageLayoutCommitted(persisted.copy(alignment = BlockAlignment.START))
                            }
                        )
                        ImageControlIconPill(
                            icon = Icons.Outlined.FormatAlignCenter,
                            contentDescription = stringResource(R.string.align_center),
                            selected = persisted.alignment == BlockAlignment.CENTER,
                            onClick = {
                                tick()
                                onImageLayoutCommitted(persisted.copy(alignment = BlockAlignment.CENTER))
                            }
                        )
                        ImageControlIconPill(
                            icon = Icons.AutoMirrored.Outlined.FormatAlignRight,
                            contentDescription = stringResource(R.string.align_end),
                            selected = persisted.alignment == BlockAlignment.END,
                            onClick = {
                                tick()
                                onImageLayoutCommitted(persisted.copy(alignment = BlockAlignment.END))
                            }
                        )

                        ImageControlIconPill(
                            icon = if (persisted.lockAspectRatio) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = stringResource(
                                if (persisted.lockAspectRatio) R.string.image_aspect_locked else R.string.image_aspect_free
                            ),
                            selected = !persisted.lockAspectRatio,
                            onClick = {
                                tick()
                                onImageLayoutCommitted(persisted.copy(lockAspectRatio = !persisted.lockAspectRatio))
                            }
                        )

                        ImageControlIconPill(
                            icon = Icons.Outlined.SwapHoriz,
                            contentDescription = stringResource(R.string.image_replace),
                            selected = false,
                            onClick = { tick(); onReplaceImage() }
                        )

                        if (file != null) {
                            ImageControlIconPill(
                                icon = Icons.Outlined.Fullscreen,
                                contentDescription = stringResource(R.string.editor_view_image),
                                selected = false,
                                onClick = { tick(); onOpenFullscreen(file, block.text) }
                            )
                        }

                        ImageControlIconPill(
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.editor_remove_image),
                            selected = false,
                            isDanger = true,
                            onClick = { tick(); onRemoveImage() }
                        )
                    }

                    // Row 2: Quick Size & Aspect Framing Presets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sizePresets = listOf(
                            "40%" to 0.40f,
                            "65%" to 0.65f,
                            "85%" to 0.85f,
                            "100%" to 1.00f
                        )
                        sizePresets.forEach { (label, fraction) ->
                            val isMatch = kotlin.math.abs(persisted.widthFraction - fraction) < 0.04f
                            ImagePresetChip(
                                label = label,
                                selected = isMatch,
                                onClick = {
                                    tick()
                                    liveWidthFraction = fraction
                                    onImageLayoutCommitted(persisted.copy(widthFraction = fraction))
                                }
                            )
                        }

                        val cropOptions = listOf(
                            ImageCropPreset.ORIGINAL to stringResource(R.string.image_crop_original),
                            ImageCropPreset.WIDE_16_9 to "16:9",
                            ImageCropPreset.CLASSIC_4_3 to "4:3",
                            ImageCropPreset.SQUARE_1_1 to "1:1"
                        )
                        cropOptions.forEach { (preset, label) ->
                            ImagePresetChip(
                                label = label,
                                selected = persisted.cropPreset == preset,
                                onClick = {
                                    tick()
                                    liveAspectRatio = preset.aspectRatio ?: naturalAspectRatio
                                    onImageLayoutCommitted(
                                        persisted.copy(
                                            cropPreset = preset,
                                            aspectRatioOverride = preset.aspectRatio,
                                            lockAspectRatio = true
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // Bidi-safe editable image caption
        var captionTfv by remember(block.id) {
            mutableStateOf(TextFieldValue(block.text, TextRange(block.text.length)))
        }
        var lastRevision by remember(block.id) { mutableLongStateOf(externalSyncRevision) }
        if (lastRevision != externalSyncRevision) {
            lastRevision = externalSyncRevision
            if (captionTfv.text != block.text) {
                captionTfv = TextFieldValue(block.text, TextRange(block.text.length))
            }
        }

        val captionDir = remember(captionTfv.text, appLayoutDir) {
            BidiTextUtils.resolveLayoutDirection(captionTfv.text, appLayoutDir)
        }
        val captionTextDir = remember(captionTfv.text, captionDir) {
            BidiTextUtils.resolveTextDirection(captionTfv.text, captionDir)
        }

        if (!readOnly || block.text.isNotBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides captionDir) {
                BasicTextField(
                    value = captionTfv,
                    onValueChange = { incoming ->
                        captionTfv = incoming
                        onCaptionChanged(incoming.text, incoming.selection.start, incoming.selection.end)
                    },
                    readOnly = readOnly,
                    singleLine = true,
                    textStyle = SiloTheme.typography.caption.copy(
                        color = SiloTheme.colors.textSecondary,
                        textDirection = captionTextDir,
                        textAlign = when (persisted.alignment) {
                            BlockAlignment.START -> TextAlign.Start
                            BlockAlignment.CENTER -> TextAlign.Center
                            BlockAlignment.END -> TextAlign.End
                        }
                    ),
                    cursorBrush = SolidColor(SiloTheme.colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SiloTheme.spacing.xs)
                        .onFocusChanged { if (it.isFocused) onSelect() },
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = when (persisted.alignment) {
                                BlockAlignment.START -> Alignment.CenterStart
                                BlockAlignment.CENTER -> Alignment.Center
                                BlockAlignment.END -> Alignment.CenterEnd
                            }
                        ) {
                            if (captionTfv.text.isEmpty() && !readOnly) {
                                Text(
                                    text = stringResource(R.string.editor_image_caption_placeholder),
                                    style = SiloTheme.typography.caption,
                                    color = SiloTheme.colors.textMuted
                                )
                            }
                            inner()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CornerResizeHandle(
    modifier: Modifier = Modifier,
    onDragStart: () -> Unit,
    onDragDelta: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(SiloTheme.colors.accent)
                .border(2.dp, SiloTheme.colors.surface1, CircleShape)
        )
    }
}

@Composable
private fun ImageControlIconPill(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    isDanger: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(34.dp)
            .clip(SiloTheme.radius.sm)
            .clickable(onClick = onClick),
        shape = SiloTheme.radius.sm,
        color = when {
            isDanger -> SiloTheme.colors.dangerContainer
            selected -> SiloTheme.colors.accentContainer
            else -> SiloTheme.colors.surface3
        }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = when {
                    isDanger -> SiloTheme.colors.danger
                    selected -> SiloTheme.colors.accent
                    else -> SiloTheme.colors.textPrimary
                },
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun ImagePresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(SiloTheme.radius.pill)
            .clickable(onClick = onClick),
        shape = SiloTheme.radius.pill,
        color = if (selected) SiloTheme.colors.accentContainer else SiloTheme.colors.surface3,
        border = BorderStroke(
            1.dp,
            if (selected) SiloTheme.colors.accent else SiloTheme.colors.borderSubtle
        )
    ) {
        Text(
            text = label,
            style = SiloTheme.typography.labelSmall,
            color = if (selected) SiloTheme.colors.onAccentContainer else SiloTheme.colors.textSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
