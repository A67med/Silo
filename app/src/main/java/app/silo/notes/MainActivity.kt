package app.silo.notes

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.silo.notes.domain.model.UserPreferences
import app.silo.notes.domain.repository.PreferencesRepository
import app.silo.notes.ui.navigation.AppLaunchShortcut
import app.silo.notes.ui.navigation.SiloAppRoot
import app.silo.notes.ui.theme.SiloTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    preferencesRepository: PreferencesRepository
) : ViewModel() {
    val preferences: StateFlow<UserPreferences?> = preferencesRepository.preferences
        .map<UserPreferences, UserPreferences?> { it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val mainViewModel: MainViewModel by viewModels()
    private val pendingShortcut = mutableStateOf<AppLaunchShortcut?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition {
            mainViewModel.preferences.value == null
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        parseIntentShortcut(intent)

        setContent {
            val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()
            val resolved = prefs ?: UserPreferences()
            SiloTheme(
                themeMode = resolved.themeMode,
                accentPreset = resolved.accentPreset,
                fontStyle = resolved.fontStyle,
                fontScale = resolved.fontScale,
                lineSpacing = resolved.lineSpacing,
                paragraphSpacing = resolved.paragraphSpacing,
                cardStyle = resolved.cardStyle,
                density = resolved.layoutDensity,
                navBarStyle = resolved.navBarStyle,
                hapticsEnabled = resolved.hapticsEnabled
            ) {
                SiloAppRoot(
                    pendingShortcut = pendingShortcut.value,
                    onShortcutConsumed = { pendingShortcut.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIntentShortcut(intent)
    }

    private fun parseIntentShortcut(intent: Intent?) {
        if (intent == null) return
        val noteId = intent.getStringExtra(EXTRA_OPEN_NOTE_ID)
        if (!noteId.isNullOrBlank()) {
            pendingShortcut.value = AppLaunchShortcut.OpenNote(noteId)
            return
        }
        when (intent.action) {
            ACTION_NEW_NOTE -> pendingShortcut.value = AppLaunchShortcut.NewNote
            ACTION_NEW_CHECKLIST -> pendingShortcut.value = AppLaunchShortcut.NewChecklist
            ACTION_SEARCH -> pendingShortcut.value = AppLaunchShortcut.OpenSearch
        }
    }

    companion object {
        const val ACTION_NEW_NOTE = "app.silo.notes.ACTION_NEW_NOTE"
        const val ACTION_NEW_CHECKLIST = "app.silo.notes.ACTION_NEW_CHECKLIST"
        const val ACTION_SEARCH = "app.silo.notes.ACTION_SEARCH"
        const val EXTRA_OPEN_NOTE_ID = "extra_open_note_id"
    }
}
