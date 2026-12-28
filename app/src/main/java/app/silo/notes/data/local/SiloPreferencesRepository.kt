package app.silo.notes.data.local

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.silo.notes.domain.model.AppLanguage
import app.silo.notes.domain.model.NoteTemplateId
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.domain.model.NotesSortOrder
import app.silo.notes.domain.model.UserPreferences
import app.silo.notes.domain.repository.PreferencesRepository
import app.silo.notes.ui.theme.SiloAccentPreset
import app.silo.notes.ui.theme.SiloCardStyle
import app.silo.notes.ui.theme.SiloFontScale
import app.silo.notes.ui.theme.SiloFontStyle
import app.silo.notes.ui.theme.SiloLayoutDensity
import app.silo.notes.ui.theme.SiloLineSpacing
import app.silo.notes.ui.theme.SiloNavBarStyle
import app.silo.notes.ui.theme.SiloParagraphSpacing
import app.silo.notes.ui.theme.SiloThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SiloPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val json: Json
) : PreferencesRepository {

    override val preferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val theme = parseEnum(prefs[KEY_THEME], SiloThemeMode.OBSIDIAN_DARK)
            val accent = SiloAccentPreset.fromKey(prefs[KEY_ACCENT])
            val fontStyle = parseEnum(prefs[KEY_FONT_STYLE], SiloFontStyle.EDITORIAL)
            val fontScale = parseEnum(prefs[KEY_FONT_SCALE], SiloFontScale.DEFAULT)
            val lineSpacing = parseEnum(prefs[KEY_LINE_SPACING], SiloLineSpacing.COMFORTABLE)
            val paragraphSpacing = parseEnum(prefs[KEY_PARAGRAPH_SPACING], SiloParagraphSpacing.BALANCED)
            val cardStyle = parseEnum(prefs[KEY_CARD_STYLE], SiloCardStyle.ELEVATED)
            val density = parseEnum(prefs[KEY_LAYOUT_DENSITY], SiloLayoutDensity.COMFORTABLE)
            val navBarStyle = parseEnum(prefs[KEY_NAV_BAR_STYLE], SiloNavBarStyle.FLOATING_PILL)
            val sortOrder = parseEnum(prefs[KEY_SORT_ORDER], NotesSortOrder.UPDATED_DESC)
            val language = AppLanguage.fromTag(prefs[KEY_LANGUAGE])
            val layout = parseEnum(prefs[KEY_LAYOUT], NotesLayoutMode.MASONRY)

            val recentSearches = prefs[KEY_RECENT_SEARCHES]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
            }.orEmpty()

            UserPreferences(
                themeMode = theme,
                accentPreset = accent,
                fontStyle = fontStyle,
                fontScale = fontScale,
                lineSpacing = lineSpacing,
                paragraphSpacing = paragraphSpacing,
                cardStyle = cardStyle,
                layoutDensity = density,
                navBarStyle = navBarStyle,
                sortOrder = sortOrder,
                language = language,
                layoutMode = layout,
                defaultFolderId = prefs[KEY_DEFAULT_FOLDER]?.takeIf { it.isNotBlank() },
                defaultTemplateId = prefs[KEY_DEFAULT_TEMPLATE]?.takeIf { it.isNotBlank() }
                    ?: NoteTemplateId.BLANK.storageKey,
                showNotePreviews = prefs[KEY_SHOW_PREVIEWS] ?: true,
                showWordCount = prefs[KEY_SHOW_WORD_COUNT] ?: true,
                showReadingTime = prefs[KEY_SHOW_READING_TIME] ?: true,
                autoContinueLists = prefs[KEY_AUTO_CONTINUE_LISTS] ?: true,
                markdownShortcutsEnabled = prefs[KEY_MARKDOWN_SHORTCUTS] ?: true,
                showToolbarByDefault = prefs[KEY_SHOW_TOOLBAR_DEFAULT] ?: true,
                hapticsEnabled = prefs[KEY_HAPTICS] ?: true,
                recentSearches = recentSearches
            )
        }

    override suspend fun setThemeMode(mode: SiloThemeMode) {
        dataStore.edit { it[KEY_THEME] = mode.name }
    }

    override suspend fun setAccentPreset(preset: SiloAccentPreset) {
        dataStore.edit { it[KEY_ACCENT] = preset.key }
    }

    override suspend fun setFontStyle(style: SiloFontStyle) {
        dataStore.edit { it[KEY_FONT_STYLE] = style.name }
    }

    override suspend fun setFontScale(scale: SiloFontScale) {
        dataStore.edit { it[KEY_FONT_SCALE] = scale.name }
    }

    override suspend fun setLineSpacing(spacing: SiloLineSpacing) {
        dataStore.edit { it[KEY_LINE_SPACING] = spacing.name }
    }

    override suspend fun setParagraphSpacing(spacing: SiloParagraphSpacing) {
        dataStore.edit { it[KEY_PARAGRAPH_SPACING] = spacing.name }
    }

    override suspend fun setCardStyle(style: SiloCardStyle) {
        dataStore.edit { it[KEY_CARD_STYLE] = style.name }
    }

    override suspend fun setLayoutDensity(density: SiloLayoutDensity) {
        dataStore.edit { it[KEY_LAYOUT_DENSITY] = density.name }
    }

    override suspend fun setNavBarStyle(style: SiloNavBarStyle) {
        dataStore.edit { it[KEY_NAV_BAR_STYLE] = style.name }
    }

    override suspend fun setSortOrder(order: NotesSortOrder) {
        dataStore.edit { it[KEY_SORT_ORDER] = order.name }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_LANGUAGE] = language.localeTag }
        val localeList = if (language == AppLanguage.SYSTEM) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.localeTag)
        }
        AppCompatDelegate.setApplicationLocales(localeList)
    }

    override suspend fun setLayoutMode(mode: NotesLayoutMode) {
        dataStore.edit { it[KEY_LAYOUT] = mode.name }
    }

    override suspend fun setDefaultFolderId(folderId: String?) {
        dataStore.edit { prefs ->
            if (folderId.isNullOrBlank()) prefs.remove(KEY_DEFAULT_FOLDER)
            else prefs[KEY_DEFAULT_FOLDER] = folderId
        }
    }

    override suspend fun setDefaultTemplateId(templateId: String) {
        dataStore.edit { it[KEY_DEFAULT_TEMPLATE] = templateId }
    }

    override suspend fun setShowNotePreviews(enabled: Boolean) {
        dataStore.edit { it[KEY_SHOW_PREVIEWS] = enabled }
    }

    override suspend fun setShowWordCount(enabled: Boolean) {
        dataStore.edit { it[KEY_SHOW_WORD_COUNT] = enabled }
    }

    override suspend fun setShowReadingTime(enabled: Boolean) {
        dataStore.edit { it[KEY_SHOW_READING_TIME] = enabled }
    }

    override suspend fun setAutoContinueLists(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_CONTINUE_LISTS] = enabled }
    }

    override suspend fun setMarkdownShortcutsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_MARKDOWN_SHORTCUTS] = enabled }
    }

    override suspend fun setShowToolbarByDefault(enabled: Boolean) {
        dataStore.edit { it[KEY_SHOW_TOOLBAR_DEFAULT] = enabled }
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_HAPTICS] = enabled }
    }

    override suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        dataStore.edit { prefs ->
            val existing = prefs[KEY_RECENT_SEARCHES]?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
            }.orEmpty()
            val updated = (listOf(trimmed) + existing.filterNot { it.equals(trimmed, ignoreCase = true) })
                .take(MAX_RECENT_SEARCHES)
            prefs[KEY_RECENT_SEARCHES] = json.encodeToString(updated)
        }
    }

    override suspend fun clearRecentSearches() {
        dataStore.edit { it.remove(KEY_RECENT_SEARCHES) }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T =
        raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback

    companion object {
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_ACCENT = stringPreferencesKey("accent_preset")
        private val KEY_FONT_STYLE = stringPreferencesKey("font_style")
        private val KEY_FONT_SCALE = stringPreferencesKey("font_scale")
        private val KEY_LINE_SPACING = stringPreferencesKey("line_spacing")
        private val KEY_PARAGRAPH_SPACING = stringPreferencesKey("paragraph_spacing")
        private val KEY_CARD_STYLE = stringPreferencesKey("card_style")
        private val KEY_LAYOUT_DENSITY = stringPreferencesKey("layout_density")
        private val KEY_NAV_BAR_STYLE = stringPreferencesKey("nav_bar_style")
        private val KEY_SORT_ORDER = stringPreferencesKey("sort_order")
        private val KEY_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_LAYOUT = stringPreferencesKey("notes_layout_mode")
        private val KEY_DEFAULT_FOLDER = stringPreferencesKey("default_folder_id")
        private val KEY_DEFAULT_TEMPLATE = stringPreferencesKey("default_template_id")
        private val KEY_SHOW_PREVIEWS = booleanPreferencesKey("show_note_previews")
        private val KEY_SHOW_WORD_COUNT = booleanPreferencesKey("show_word_count")
        private val KEY_SHOW_READING_TIME = booleanPreferencesKey("show_reading_time")
        private val KEY_AUTO_CONTINUE_LISTS = booleanPreferencesKey("auto_continue_lists")
        private val KEY_MARKDOWN_SHORTCUTS = booleanPreferencesKey("markdown_shortcuts")
        private val KEY_SHOW_TOOLBAR_DEFAULT = booleanPreferencesKey("show_toolbar_default")
        private val KEY_HAPTICS = booleanPreferencesKey("haptics_enabled")
        private val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches_json")
        private const val MAX_RECENT_SEARCHES = 8
    }
}
