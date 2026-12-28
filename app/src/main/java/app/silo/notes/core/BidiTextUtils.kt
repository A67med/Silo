package app.silo.notes.core

import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection

enum class DetectedDirection {
    LTR,
    RTL,
    NEUTRAL
}

/**
 * Unicode UAX #9 first-strong bidirectional paragraph direction detector.
 * Evaluates strong directional code points (Arabic AL, Hebrew R, Latin/Greek/Cyrillic L)
 * while ignoring digits, whitespace, punctuation, emojis, and neutral formatting controls.
 */
object BidiTextUtils {

    fun detectDirection(text: String): DetectedDirection {
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            when (Character.getDirectionality(codePoint)) {
                Character.DIRECTIONALITY_RIGHT_TO_LEFT,
                Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC,
                Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING,
                Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE -> return DetectedDirection.RTL

                Character.DIRECTIONALITY_LEFT_TO_RIGHT,
                Character.DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING,
                Character.DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE -> return DetectedDirection.LTR
            }
            index += Character.charCount(codePoint)
        }
        return DetectedDirection.NEUTRAL
    }

    /**
     * Resolves the effective Compose [LayoutDirection] for a paragraph or block row so RTL
     * paragraphs place bullets, checkboxes, quote bars, and start-alignment on the right edge,
     * while LTR paragraphs keep them on the left edge — independent of the app UI language.
     */
    fun resolveLayoutDirection(
        text: String,
        fallback: LayoutDirection
    ): LayoutDirection = when (detectDirection(text)) {
        DetectedDirection.RTL -> LayoutDirection.Rtl
        DetectedDirection.LTR -> LayoutDirection.Ltr
        DetectedDirection.NEUTRAL -> fallback
    }

    /**
     * Resolves the Compose [TextDirection] for a paragraph. Uses explicit [TextDirection.Rtl] or
     * [TextDirection.Ltr] whenever strong directional characters exist, and falls back to
     * [TextDirection.Content] (which follows the provided [LayoutDirection]) for empty/neutral text.
     */
    fun resolveTextDirection(
        text: String,
        fallback: LayoutDirection = LayoutDirection.Ltr
    ): TextDirection = when (detectDirection(text)) {
        DetectedDirection.RTL -> TextDirection.Rtl
        DetectedDirection.LTR -> TextDirection.Ltr
        DetectedDirection.NEUTRAL -> if (fallback == LayoutDirection.Rtl) TextDirection.Rtl else TextDirection.Content
    }

    /**
     * Detects whether [text] contains any strong RTL (Arabic/Hebrew) character.
     */
    fun containsRtl(text: String): Boolean {
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            val dir = Character.getDirectionality(codePoint)
            if (dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
                dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
            ) {
                return true
            }
            index += Character.charCount(codePoint)
        }
        return false
    }

    /**
     * Detects whether [text] contains any strong LTR character.
     */
    fun containsLtr(text: String): Boolean {
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            if (Character.getDirectionality(codePoint) == Character.DIRECTIONALITY_LEFT_TO_RIGHT) {
                return true
            }
            index += Character.charCount(codePoint)
        }
        return false
    }
}
