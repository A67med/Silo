package app.silo.notes.domain.model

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
    val language: AppLanguage = AppLanguage.SYSTEM,
    val layoutMode: NotesLayoutMode = NotesLayoutMode.MASONRY,
    val defaultFolderId: String? = null,
    val showWordCount: Boolean = true,
    val autoContinueLists: Boolean = true,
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
