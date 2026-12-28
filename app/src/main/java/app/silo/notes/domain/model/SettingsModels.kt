package app.silo.notes.domain.model

import app.silo.notes.ui.theme.SiloAccentPreset
import app.silo.notes.ui.theme.SiloCardStyle
import app.silo.notes.ui.theme.SiloFontScale
import app.silo.notes.ui.theme.SiloFontStyle
import app.silo.notes.ui.theme.SiloLayoutDensity
import app.silo.notes.ui.theme.SiloLineSpacing
import app.silo.notes.ui.theme.SiloNavBarStyle
import app.silo.notes.ui.theme.SiloParagraphSpacing
import app.silo.notes.ui.theme.SiloThemeMode

enum class NotesLayoutMode {
    LIST,
    MASONRY
}

enum class AppLanguage(val localeTag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    ARABIC("ar");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.localeTag.equals(tag.orEmpty(), ignoreCase = true) } ?: SYSTEM
    }
}

data class UserPreferences(
    val themeMode: SiloThemeMode = SiloThemeMode.OBSIDIAN_DARK,
    val accentPreset: SiloAccentPreset = SiloAccentPreset.EMBER,
    val fontStyle: SiloFontStyle = SiloFontStyle.EDITORIAL,
    val fontScale: SiloFontScale = SiloFontScale.DEFAULT,
    val lineSpacing: SiloLineSpacing = SiloLineSpacing.COMFORTABLE,
    val paragraphSpacing: SiloParagraphSpacing = SiloParagraphSpacing.BALANCED,
    val cardStyle: SiloCardStyle = SiloCardStyle.ELEVATED,
    val layoutDensity: SiloLayoutDensity = SiloLayoutDensity.COMFORTABLE,
    val navBarStyle: SiloNavBarStyle = SiloNavBarStyle.FLOATING_PILL,
    val sortOrder: NotesSortOrder = NotesSortOrder.UPDATED_DESC,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val layoutMode: NotesLayoutMode = NotesLayoutMode.MASONRY,
    val defaultFolderId: String? = null,
    val defaultTemplateId: String = NoteTemplateId.BLANK.storageKey,
    val showNotePreviews: Boolean = true,
    val showWordCount: Boolean = true,
    val showReadingTime: Boolean = true,
    val autoContinueLists: Boolean = true,
    val markdownShortcutsEnabled: Boolean = true,
    val showToolbarByDefault: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val recentSearches: List<String> = emptyList()
)

data class StorageStats(
    val databaseBytes: Long,
    val attachmentsBytes: Long,
    val attachmentCount: Int,
    val trashedNotesCount: Int
) {
    val totalBytes: Long
        get() = databaseBytes + attachmentsBytes
}
