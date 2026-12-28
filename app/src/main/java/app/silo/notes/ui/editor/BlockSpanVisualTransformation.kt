@file:Suppress("DEPRECATION")

package app.silo.notes.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import app.silo.notes.domain.model.InlineSpan
import app.silo.notes.domain.model.InlineStyle

/**
 * Renders rich inline formatting ([InlineSpan]) directly inside each editable block with strict
 * 1:1 offset identity so cursor positions, selection handles, and Arabic/Latin ligatures remain exact.
 */
class BlockSpanVisualTransformation(
    private val spans: List<InlineSpan>,
    private val codeBackground: Color,
    private val codeTextColor: Color,
    private val highlightBackground: Color,
    private val linkColor: Color,
    private val strikethroughAll: Boolean = false
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        if (spans.isEmpty() && !strikethroughAll) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val builder = AnnotatedString.Builder(text)
        val len = text.length

        if (strikethroughAll && len > 0) {
            builder.addStyle(
                SpanStyle(textDecoration = TextDecoration.LineThrough),
                start = 0,
                end = len
            )
        }

        for (span in spans) {
            val start = span.start.coerceIn(0, len)
            val end = span.end.coerceIn(0, len)
            if (start >= end) continue

            val style = when (span.style) {
                InlineStyle.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
                InlineStyle.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                InlineStyle.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
                InlineStyle.STRIKETHROUGH -> SpanStyle(textDecoration = TextDecoration.LineThrough)
                InlineStyle.CODE -> SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = codeBackground,
                    color = codeTextColor
                )
                InlineStyle.HIGHLIGHT -> SpanStyle(
                    background = highlightBackground
                )
                InlineStyle.LINK -> SpanStyle(
                    color = linkColor,
                    textDecoration = TextDecoration.Underline
                )
            }
            builder.addStyle(style, start, end)
        }

        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BlockSpanVisualTransformation) return false
        return spans == other.spans &&
            codeBackground == other.codeBackground &&
            codeTextColor == other.codeTextColor &&
            highlightBackground == other.highlightBackground &&
            linkColor == other.linkColor &&
            strikethroughAll == other.strikethroughAll
    }

    override fun hashCode(): Int {
        var result = spans.hashCode()
        result = 31 * result + codeBackground.hashCode()
        result = 31 * result + codeTextColor.hashCode()
        result = 31 * result + highlightBackground.hashCode()
        result = 31 * result + linkColor.hashCode()
        result = 31 * result + strikethroughAll.hashCode()
        return result
    }
}
