package app.silo.notes.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.silo.notes.R
import app.silo.notes.core.BidiTextUtils
import app.silo.notes.core.FormatUtils
import app.silo.notes.domain.model.NoteSummary
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.ui.theme.AccentSwatch
import app.silo.notes.ui.theme.LocalSiloReducedMotion
import app.silo.notes.ui.theme.SiloCardStyle
import app.silo.notes.ui.theme.SiloLayoutDensity
import app.silo.notes.ui.theme.SiloMotion
import app.silo.notes.ui.theme.SiloTheme
import app.silo.notes.ui.theme.siloPressableScale
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.io.File

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SiloNoteCard(
    note: NoteSummary,
    layoutMode: NotesLayoutMode,
    selectionMode: Boolean,
    isSelected: Boolean,
    resolveFile: (String) -> File,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightQuery: String = "",
    overrideSnippet: String? = null,
    showPreview: Boolean = true
) {
    val isDark = SiloTheme.mode.isDark
    val cardStyle = SiloTheme.cardStyle
    val density = SiloTheme.density
    val reducedMotion = LocalSiloReducedMotion.current
    val appLayoutDir = LocalLayoutDirection.current
    val context = LocalContext.current

    val cardPadding = when (density) {
        SiloLayoutDensity.COMPACT -> 10.dp
        SiloLayoutDensity.COMFORTABLE -> 14.dp
        SiloLayoutDensity.SPACIOUS -> 18.dp
    }
    val previewMaxLines = when {
        layoutMode == NotesLayoutMode.LIST -> 2
        density == SiloLayoutDensity.COMPACT -> 3
        density == SiloLayoutDensity.COMFORTABLE -> 5
        else -> 7
    }

    val baseContainer = when (cardStyle) {
        SiloCardStyle.ELEVATED -> SiloTheme.colors.surface1
        SiloCardStyle.OUTLINED -> SiloTheme.colors.background
        SiloCardStyle.MINIMAL -> SiloTheme.colors.surface1.copy(alpha = 0.72f)
    }

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) SiloTheme.colors.accentContainer else baseContainer,
        animationSpec = SiloMotion.snappySpring(reducedMotion),
        label = "NoteCardContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> SiloTheme.colors.accent
            cardStyle == SiloCardStyle.OUTLINED -> SiloTheme.colors.borderStrong
            cardStyle == SiloCardStyle.ELEVATED -> SiloTheme.colors.borderSubtle
            else -> SiloTheme.colors.borderSubtle.copy(alpha = 0.35f)
        },
        animationSpec = SiloMotion.snappySpring(reducedMotion),
        label = "NoteCardBorder"
    )
    val shadowElev = when {
        isSelected -> 0.dp
        cardStyle == SiloCardStyle.ELEVATED && !isDark -> 2.dp
        cardStyle == SiloCardStyle.ELEVATED && isDark -> 1.dp
        else -> 0.dp
    }

    val coverFile = remember(note.coverThumbnailPath, note.isLocked) {
        if (note.isLocked) null
        else note.coverThumbnailPath?.let(resolveFile)?.takeIf { it.exists() }
    }

    val displayTitle = note.title.ifBlank { stringResource(R.string.home_untitled) }
    val displayPreview = (overrideSnippet ?: note.previewText).trim()
    val titleDir = remember(displayTitle, appLayoutDir) {
        BidiTextUtils.resolveLayoutDirection(displayTitle, appLayoutDir)
    }
    val titleTextDir = remember(displayTitle, titleDir) {
        BidiTextUtils.resolveTextDirection(displayTitle, titleDir)
    }
    val previewDir = remember(displayPreview, appLayoutDir) {
        BidiTextUtils.resolveLayoutDirection(displayPreview, appLayoutDir)
    }
    val previewTextDir = remember(displayPreview, previewDir) {
        BidiTextUtils.resolveTextDirection(displayPreview, previewDir)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .siloPressableScale(pressedScale = 0.978f)
            .clip(SiloTheme.radius.md)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = SiloTheme.radius.md,
        color = containerColor,
        shadowElevation = shadowElev,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        if (layoutMode == NotesLayoutMode.MASONRY) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (coverFile != null) {
                    val req = remember(coverFile) {
                        ImageRequest.Builder(context)
                            .data(coverFile)
                            .size(540, 420)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp, max = 148.dp)
                            .clip(SiloTheme.radius.md)
                    )
                }

                Column(
                    modifier = Modifier.padding(cardPadding),
                    verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides titleDir) {
                            HighlightedText(
                                text = displayTitle,
                                query = highlightQuery,
                                style = SiloTheme.typography.heading3.copy(
                                    textDirection = titleTextDir,
                                    textAlign = TextAlign.Start
                                ),
                                color = if (note.title.isBlank()) SiloTheme.colors.textMuted else SiloTheme.colors.textPrimary,
                                maxLines = 2,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        NoteStatusBadges(
                            isPinned = note.isPinned,
                            isFavorite = note.isFavorite,
                            isLocked = note.isLocked,
                            selectionMode = selectionMode,
                            isSelected = isSelected
                        )
                    }

                    if (note.isLocked) {
                        LockedPreviewChip()
                    } else if (showPreview && displayPreview.isNotEmpty()) {
                        CompositionLocalProvider(LocalLayoutDirection provides previewDir) {
                            HighlightedText(
                                text = displayPreview,
                                query = highlightQuery,
                                style = SiloTheme.typography.bodyMedium.copy(
                                    textDirection = previewTextDir,
                                    textAlign = TextAlign.Start
                                ),
                                color = SiloTheme.colors.textSecondary,
                                maxLines = previewMaxLines,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(SiloTheme.spacing.xxs))

                    NoteCardFooter(
                        note = note,
                        isDark = isDark,
                        maxTags = 2
                    )
                }
            }
        } else {
            // Editorial List Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(cardPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides titleDir) {
                            HighlightedText(
                                text = displayTitle,
                                query = highlightQuery,
                                style = SiloTheme.typography.heading3.copy(
                                    textDirection = titleTextDir,
                                    textAlign = TextAlign.Start
                                ),
                                color = if (note.title.isBlank()) SiloTheme.colors.textMuted else SiloTheme.colors.textPrimary,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        NoteStatusBadges(
                            isPinned = note.isPinned,
                            isFavorite = note.isFavorite,
                            isLocked = note.isLocked,
                            selectionMode = selectionMode,
                            isSelected = isSelected
                        )
                    }

                    if (note.isLocked) {
                        LockedPreviewChip()
                    } else if (showPreview && displayPreview.isNotEmpty()) {
                        CompositionLocalProvider(LocalLayoutDirection provides previewDir) {
                            HighlightedText(
                                text = displayPreview,
                                query = highlightQuery,
                                style = SiloTheme.typography.bodyMedium.copy(
                                    textDirection = previewTextDir,
                                    textAlign = TextAlign.Start
                                ),
                                color = SiloTheme.colors.textSecondary,
                                maxLines = previewMaxLines,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    NoteCardFooter(
                        note = note,
                        isDark = isDark,
                        maxTags = 3
                    )
                }

                if (coverFile != null) {
                    val req = remember(coverFile) {
                        ImageRequest.Builder(context)
                            .data(coverFile)
                            .size(200, 200)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(SiloTheme.radius.sm)
                    )
                }
            }
        }
    }
}

@Composable
private fun LockedPreviewChip() {
    Surface(
        shape = SiloTheme.radius.sm,
        color = SiloTheme.colors.surface2
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = SiloTheme.colors.accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.note_locked_preview),
                style = SiloTheme.typography.labelSmall,
                color = SiloTheme.colors.textSecondary
            )
        }
    }
}

@Composable
private fun NoteStatusBadges(
    isPinned: Boolean,
    isFavorite: Boolean,
    isLocked: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs),
        modifier = Modifier.padding(start = SiloTheme.spacing.xs)
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (isSelected) SiloTheme.colors.accent else SiloTheme.colors.textMuted,
                modifier = Modifier.size(SiloTheme.iconSizes.sm)
            )
        } else {
            if (isLocked) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = SiloTheme.colors.textMuted,
                    modifier = Modifier.size(SiloTheme.iconSizes.xs)
                )
            }
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = AccentSwatch.OCHRE.resolve(SiloTheme.mode.isDark),
                    modifier = Modifier.size(SiloTheme.iconSizes.xs)
                )
            }
            if (isPinned) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = null,
                    tint = SiloTheme.colors.accent,
                    modifier = Modifier.size(SiloTheme.iconSizes.xs)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteCardFooter(
    note: NoteSummary,
    isDark: Boolean,
    maxTags: Int
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = FormatUtils.formatTimestamp(note.updatedAt),
            style = SiloTheme.typography.labelSmall,
            color = SiloTheme.colors.textMuted
        )

        if (!note.folderName.isNullOrBlank()) {
            val swatch = AccentSwatch.fromKey(note.folderColorKey).resolve(isDark)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(swatch)
                )
                Text(
                    text = note.folderName,
                    style = SiloTheme.typography.labelSmall,
                    color = SiloTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        note.tags.take(maxTags).forEach { tag ->
            Text(
                text = "#${tag.name}",
                style = SiloTheme.typography.labelSmall,
                color = SiloTheme.colors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (note.tags.size > maxTags) {
            Text(
                text = "+${FormatUtils.formatCount(note.tags.size - maxTags)}",
                style = SiloTheme.typography.labelSmall,
                color = SiloTheme.colors.textMuted
            )
        }
    }
}

@Composable
fun HighlightedText(
    text: String,
    query: String,
    style: androidx.compose.ui.text.TextStyle,
    color: androidx.compose.ui.graphics.Color,
    maxLines: Int,
    modifier: Modifier = Modifier
) {
    val highlightBg = SiloTheme.colors.highlightFill
    val highlightFg = SiloTheme.colors.textPrimary

    val annotated: AnnotatedString = remember(text, query, highlightBg, highlightFg) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            AnnotatedString(text)
        } else {
            buildAnnotatedString {
                append(text)
                var searchFrom = 0
                while (searchFrom < text.length) {
                    val idx = text.indexOf(trimmed, startIndex = searchFrom, ignoreCase = true)
                    if (idx < 0) break
                    addStyle(
                        SpanStyle(
                            background = highlightBg,
                            color = highlightFg,
                            fontWeight = FontWeight.SemiBold
                        ),
                        start = idx,
                        end = (idx + trimmed.length).coerceAtMost(text.length)
                    )
                    searchFrom = idx + trimmed.length
                }
            }
        }
    }

    Text(
        text = annotated,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
