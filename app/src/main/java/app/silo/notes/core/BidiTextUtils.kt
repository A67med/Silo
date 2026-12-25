package app.silo.notes.core

enum class DetectedDirection {
    LTR,
    RTL,
    NEUTRAL
}

object BidiTextUtils {
    /**
     * Detects the natural paragraph direction of [text] from its first strong directional
     * Unicode code point so mixed Arabic and English blocks align independently.
     */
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
}
