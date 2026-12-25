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
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.domain.model.UserPreferences
import app.silo.notes.domain.repository.PreferencesRepository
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
            val theme = runCatching {
                prefs[KEY_THEME]?.let { SiloThemeMode.valueOf(it) }
            }.getOrNull() ?: SiloThemeMode.OBSIDIAN_DARK

            val language = AppLanguage.fromTag(prefs[KEY_LANGUAGE])
            val layout = runCatching {
                prefs[KEY_LAYOUT]?.let { NotesLayoutMode.valueOf(it) }
            }.getOrNull() ?: NotesLayoutMode.MASONRY

            val recentSearches = prefs[KEY_RECENT_SEARCHES]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
            }.orEmpty()

            UserPreferences(
                themeMode = theme,
                language = language,
                layoutMode = layout,
                defaultFolderId = prefs[KEY_DEFAULT_FOLDER]?.takeIf { it.isNotBlank() },
                showWordCount = prefs[KEY_SHOW_WORD_COUNT] ?: true,
                autoContinueLists = prefs[KEY_AUTO_CONTINUE_LISTS] ?: true,
                hapticsEnabled = prefs[KEY_HAPTICS] ?: true,
                recentSearches = recentSearches
            )
        }

    override suspend fun setThemeMode(mode: SiloThemeMode) {
        dataStore.edit { it[KEY_THEME] = mode.name }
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

    override suspend fun setShowWordCount(enabled: Boolean) {
        dataStore.edit { it[KEY_SHOW_WORD_COUNT] = enabled }
    }

    override suspend fun setAutoContinueLists(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_CONTINUE_LISTS] = enabled }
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

    companion object {
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_LAYOUT = stringPreferencesKey("notes_layout_mode")
        private val KEY_DEFAULT_FOLDER = stringPreferencesKey("default_folder_id")
        private val KEY_SHOW_WORD_COUNT = booleanPreferencesKey("show_word_count")
        private val KEY_AUTO_CONTINUE_LISTS = booleanPreferencesKey("auto_continue_lists")
        private val KEY_HAPTICS = booleanPreferencesKey("haptics_enabled")
        private val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches_json")
        private const val MAX_RECENT_SEARCHES = 8
    }
}
