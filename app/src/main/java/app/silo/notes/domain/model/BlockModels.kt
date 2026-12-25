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
    DIVIDER("divider"),
    IMAGE("image");

    val isTextual: Boolean
        get() = this != DIVIDER && this != IMAGE

    val isListLike: Boolean
        get() = this == CHECKLIST || this == BULLET_LIST || this == NUMBERED_LIST

    companion object {
        fun fromStorageKey(key: String): BlockType =
            entries.firstOrNull { it.storageKey == key } ?: BODY
    }
}

@Serializable
enum class InlineStyle {
    BOLD,
    ITALIC,
    UNDERLINE,
    STRIKETHROUGH,
    CODE
}

@Serializable
data class InlineSpan(
    val start: Int,
    val end: Int,
    val style: InlineStyle
)

@Serializable
data class BlockPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val spans: List<InlineSpan> = emptyList(),
    val checked: Boolean = false,
    val attachmentId: String? = null
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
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
            if (s < e) InlineSpan(s, e, span.style) else null
        }
        clamped.groupBy { it.style }.forEach { (style, group) ->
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
            result.add(current.copy(style = style))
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
        style: InlineStyle
    ): List<InlineSpan> {
        val start = minOf(selStart, selEnd).coerceIn(0, textLength)
        val end = maxOf(selStart, selEnd).coerceIn(0, textLength)
        if (start >= end) return normalize(spans, textLength)

        val normalized = normalize(spans, textLength)
        val isFullyCovered = normalized.any { it.style == style && it.start <= start && it.end >= end }

        val updated = ArrayList<InlineSpan>(normalized.size + 2)
        for (span in normalized) {
            if (span.style != style || span.end <= start || span.start >= end) {
                updated.add(span)
            } else if (isFullyCovered) {
                if (span.start < start) updated.add(InlineSpan(span.start, start, style))
                if (span.end > end) updated.add(InlineSpan(end, span.end, style))
            } else {
                updated.add(span)
            }
        }
        if (!isFullyCovered) {
            updated.add(InlineSpan(start, end, style))
        }
        return normalize(updated, textLength)
    }

    fun activeStylesAt(spans: List<InlineSpan>, selStart: Int, selEnd: Int): Set<InlineStyle> {
        val start = minOf(selStart, selEnd)
        val end = maxOf(selStart, selEnd)
        return if (start == end) {
            spans.filter { start > it.start && start <= it.end }.mapTo( LinkedHashSet() ) { it.style }
        } else {
            InlineStyle.entries.filterTo(LinkedHashSet()) { style ->
                spans.any { it.style == style && it.start <= start && it.end >= end }
            }
        }
    }

    /**
     * Adjusts inline spans when [oldText] transitions to [newText] via user typing/deletion.
     */
    fun adjustForTextEdit(
        spans: List<InlineSpan>,
        oldText: String,
        newText: String
    ): List<InlineSpan> {
        if (spans.isEmpty() || newText.isEmpty()) return emptyList()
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

        val adjusted = spans.mapNotNull { span ->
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
            if (newStart < newEnd) InlineSpan(newStart, newEnd, span.style) else null
        }
        return normalize(adjusted, newText.length)
    }

    /**
     * Splits spans at [splitOffset], returning `(beforeSpans, afterSpans)` for Enter block splits.
     */
    fun splitAt(
        spans: List<InlineSpan>,
        splitOffset: Int,
        totalLength: Int
    ): Pair<List<InlineSpan>, List<InlineSpan>> {
        val clampedSplit = splitOffset.coerceIn(0, totalLength)
        val before = spans.mapNotNull { span ->
            if (span.start < clampedSplit) {
                InlineSpan(span.start, minOf(span.end, clampedSplit), span.style)
            } else null
        }
        val after = spans.mapNotNull { span ->
            if (span.end > clampedSplit) {
                InlineSpan(
                    start = maxOf(0, span.start - clampedSplit),
                    end = span.end - clampedSplit,
                    style = span.style
                )
            } else null
        }
        return normalize(before, clampedSplit) to normalize(after, totalLength - clampedSplit)
    }

    /**
     * Merges [rightSpans] after [leftLength] onto [leftSpans] for Backspace block merges.
     */
    fun merge(
        leftSpans: List<InlineSpan>,
        leftLength: Int,
        rightSpans: List<InlineSpan>,
        rightLength: Int
    ): List<InlineSpan> {
        val shiftedRight = rightSpans.map {
            InlineSpan(it.start + leftLength, it.end + leftLength, it.style)
        }
        return normalize(leftSpans + shiftedRight, leftLength + rightLength)
    }
}
