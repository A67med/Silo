package app.silo.notes.domain.model

import kotlinx.serialization.Serializable

enum class BlockType(val storageKey: String) {
    HEADING_1("heading_1"),
    HEADING_2("heading_2"),
    HEADING_3("heading_3"),
    BODY("body"),
    CAPTION("caption"),
    CHECKLIST("checklist"),
    BULLET_LIST("bullet_list"),
    NUMBERED_LIST("numbered_list"),
    QUOTE("quote"),
    CALLOUT("callout"),
    CODE_BLOCK("code_block"),
    DIVIDER("divider"),
    IMAGE("image");

    val isTextual: Boolean
        get() = this != DIVIDER && this != IMAGE

    val isListLike: Boolean
        get() = this == CHECKLIST || this == BULLET_LIST || this == NUMBERED_LIST

    val allowsMultilineInsideBlock: Boolean
        get() = this == CODE_BLOCK

    companion object {
        fun fromStorageKey(key: String): BlockType =
            entries.firstOrNull { it.storageKey == key } ?: BODY
    }
}

@Serializable
enum class BlockAlignment {
    START,
    CENTER,
    END
}

@Serializable
enum class ImageCropPreset(val aspectRatio: Float?) {
    ORIGINAL(null),
    WIDE_16_9(16f / 9f),
    CLASSIC_4_3(4f / 3f),
    SQUARE_1_1(1f)
}

data class ImageLayoutConfig(
    val widthFraction: Float = DEFAULT_WIDTH_FRACTION,
    val aspectRatioOverride: Float? = null,
    val alignment: BlockAlignment = BlockAlignment.CENTER,
    val lockAspectRatio: Boolean = true,
    val cropPreset: ImageCropPreset = ImageCropPreset.ORIGINAL
) {
    fun normalized(): ImageLayoutConfig = copy(
        widthFraction = widthFraction.coerceIn(MIN_WIDTH_FRACTION, MAX_WIDTH_FRACTION),
        aspectRatioOverride = aspectRatioOverride?.coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
    )

    companion object {
        const val MIN_WIDTH_FRACTION = 0.25f
        const val MAX_WIDTH_FRACTION = 1.0f
        const val DEFAULT_WIDTH_FRACTION = 1.0f
        const val MIN_ASPECT_RATIO = 0.35f
        const val MAX_ASPECT_RATIO = 3.0f
    }
}

@Serializable
enum class InlineStyle {
    BOLD,
    ITALIC,
    UNDERLINE,
    STRIKETHROUGH,
    CODE,
    HIGHLIGHT,
    LINK
}

@Serializable
data class InlineSpan(
    val start: Int,
    val end: Int,
    val style: InlineStyle,
    val linkUrl: String? = null
)

@Serializable
data class BlockPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val spans: List<InlineSpan> = emptyList(),
    val checked: Boolean = false,
    val attachmentId: String? = null,
    val alignment: BlockAlignment = BlockAlignment.START,
    val imageWidthFraction: Float = ImageLayoutConfig.DEFAULT_WIDTH_FRACTION,
    val imageAspectRatio: Float? = null,
    val imageAlignment: BlockAlignment = BlockAlignment.CENTER,
    val imageLockAspectRatio: Boolean = true,
    val imageCropPreset: ImageCropPreset = ImageCropPreset.ORIGINAL
) {
    fun toImageLayoutConfig(): ImageLayoutConfig = ImageLayoutConfig(
        widthFraction = imageWidthFraction,
        aspectRatioOverride = imageAspectRatio,
        alignment = imageAlignment,
        lockAspectRatio = imageLockAspectRatio,
        cropPreset = imageCropPreset
    ).normalized()

    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

data class NoteBlock(
    val id: String,
    val noteId: String,
    val type: BlockType,
    val position: Int,
    val text: String = "",
    val spans: List<InlineSpan> = emptyList(),
    val isChecked: Boolean = false,
    val attachmentId: String? = null,
    val alignment: BlockAlignment = BlockAlignment.START,
    val imageLayout: ImageLayoutConfig = ImageLayoutConfig(),
    val updatedAt: Long = System.currentTimeMillis()
)

object InlineSpanOps {
    /**
     * Clamps, merges overlapping identical styles, and removes empty spans against [textLength].
     */
    fun normalize(spans: List<InlineSpan>, textLength: Int): List<InlineSpan> {
        if (spans.isEmpty() || textLength <= 0) return emptyList()
        val result = ArrayList<InlineSpan>()
        val clamped = spans.mapNotNull { span ->
            val s = span.start.coerceIn(0, textLength)
            val e = span.end.coerceIn(0, textLength)
            if (s < e) span.copy(start = s, end = e) else null
        }
        clamped.groupBy { it.style to it.linkUrl }.forEach { (key, group) ->
            val (style, linkUrl) = key
            val sorted = group.sortedBy { it.start }
            var current = sorted.first()
            for (i in 1 until sorted.size) {
                val next = sorted[i]
                current = if (next.start <= current.end) {
                    current.copy(end = maxOf(current.end, next.end))
                } else {
                    result.add(current)
                    next
                }
            }
            result.add(current.copy(style = style, linkUrl = linkUrl))
        }
        return result.sortedWith(compareBy<InlineSpan> { it.start }.thenBy { it.end }.thenBy { it.style.ordinal })
    }

    /**
     * Toggles [style] over `[selStart, selEnd)`. If the entire selection already carries [style],
     * removes [style] from that range; otherwise applies [style] across the range.
     */
    fun toggleStyle(
        spans: List<InlineSpan>,
        textLength: Int,
        selStart: Int,
        selEnd: Int,
        style: InlineStyle,
        linkUrl: String? = null
    ): List<InlineSpan> {
        val start = minOf(selStart, selEnd).coerceIn(0, textLength)
        val end = maxOf(selStart, selEnd).coerceIn(0, textLength)
        if (start >= end) return normalize(spans, textLength)

        val normalized = normalize(spans, textLength)
        val isFullyCovered = normalized.any {
            it.style == style && it.start <= start && it.end >= end &&
                (style != InlineStyle.LINK || linkUrl == null || it.linkUrl == linkUrl)
        }

        val updated = ArrayList<InlineSpan>(normalized.size + 2)
        for (span in normalized) {
            if (span.style != style || span.end <= start || span.start >= end) {
                updated.add(span)
            } else if (isFullyCovered || style == InlineStyle.LINK) {
                if (span.start < start) updated.add(span.copy(end = start))
                if (span.end > end) updated.add(span.copy(start = end))
            } else {
                updated.add(span)
            }
        }
        if (!isFullyCovered) {
            updated.add(InlineSpan(start, end, style, linkUrl = if (style == InlineStyle.LINK) linkUrl else null))
        }
        return normalize(updated, textLength)
    }

    fun activeStylesAt(spans: List<InlineSpan>, selStart: Int, selEnd: Int): Set<InlineStyle> {
        val start = minOf(selStart, selEnd)
        val end = maxOf(selStart, selEnd)
        return if (start == end) {
            spans.filter { start > it.start && start <= it.end }.mapTo(LinkedHashSet()) { it.style }
        } else {
            InlineStyle.entries.filterTo(LinkedHashSet()) { style ->
                spans.any { it.style == style && it.start <= start && it.end >= end }
            }
        }
    }

    /**
     * Adjusts inline spans when [oldText] transitions to [newText] via user typing/deletion,
     * optionally applying [pendingTypingStyles] to newly inserted characters.
     */
    fun adjustForTextEdit(
        spans: List<InlineSpan>,
        oldText: String,
        newText: String,
        pendingTypingStyles: Set<InlineStyle> = emptySet()
    ): List<InlineSpan> {
        if (newText.isEmpty()) return emptyList()
        if (oldText == newText) return normalize(spans, newText.length)

        var prefix = 0
        val maxPrefix = minOf(oldText.length, newText.length)
        while (prefix < maxPrefix && oldText[prefix] == newText[prefix]) {
            prefix++
        }

        var oldSuffix = oldText.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix && oldText[oldSuffix - 1] == newText[newSuffix - 1]) {
            oldSuffix--
            newSuffix--
        }

        val removedLen = oldSuffix - prefix
        val insertedLen = newSuffix - prefix
        val delta = insertedLen - removedLen

        val adjusted = ArrayList<InlineSpan>(spans.size + pendingTypingStyles.size)
        for (span in spans) {
            val newStart = when {
                span.start <= prefix -> span.start
                span.start >= oldSuffix -> span.start + delta
                else -> prefix + insertedLen
            }
            val newEnd = when {
                span.end < prefix -> span.end
                span.end == prefix -> prefix
                span.end >= oldSuffix -> span.end + delta
                else -> prefix
            }
            if (newStart < newEnd) {
                adjusted.add(span.copy(start = newStart, end = newEnd))
            }
        }

        if (insertedLen > 0 && pendingTypingStyles.isNotEmpty()) {
            for (style in pendingTypingStyles) {
                if (style != InlineStyle.LINK) {
                    adjusted.add(InlineSpan(prefix, prefix + insertedLen, style))
                }
            }
        }
        return normalize(adjusted, newText.length)
    }

    fun splitAt(
        spans: List<InlineSpan>,
        splitOffset: Int,
        totalLength: Int
    ): Pair<List<InlineSpan>, List<InlineSpan>> {
        val clampedSplit = splitOffset.coerceIn(0, totalLength)
        val before = spans.mapNotNull { span ->
            if (span.start < clampedSplit) {
                span.copy(start = span.start, end = minOf(span.end, clampedSplit))
            } else null
        }
        val after = spans.mapNotNull { span ->
            if (span.end > clampedSplit) {
                span.copy(
                    start = maxOf(0, span.start - clampedSplit),
                    end = span.end - clampedSplit
                )
            } else null
        }
        return normalize(before, clampedSplit) to normalize(after, totalLength - clampedSplit)
    }

    fun merge(
        leftSpans: List<InlineSpan>,
        leftLength: Int,
        rightSpans: List<InlineSpan>,
        rightLength: Int
    ): List<InlineSpan> {
        val shiftedRight = rightSpans.map {
            it.copy(start = it.start + leftLength, end = it.end + leftLength)
        }
        return normalize(leftSpans + shiftedRight, leftLength + rightLength)
    }
}
