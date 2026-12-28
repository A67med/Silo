package app.silo.notes

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.silo.notes.ui.components.SiloEmptyState
import app.silo.notes.ui.theme.SiloAccentPreset
import app.silo.notes.ui.theme.SiloTheme
import app.silo.notes.ui.theme.SiloThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SiloUiInstrumentationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomNavigation_noteCreation_arabicRtlEditing_themeSwitching_andSelection_workEndToEnd() {
        val ctx = composeRule.activity

        // 1. Navigate across Folders, Search, Settings, and back to Notes
        composeRule.onNodeWithContentDescription(ctx.getString(R.string.nav_folders)).performClick()
        composeRule.onNodeWithText(ctx.getString(R.string.folders_unfiled)).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(ctx.getString(R.string.nav_search)).performClick()
        composeRule.onNodeWithText(ctx.getString(R.string.search_placeholder)).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(ctx.getString(R.string.nav_settings)).performClick()
        composeRule.onNodeWithText(ctx.getString(R.string.settings_section_appearance)).assertIsDisplayed()

        // Switch across Silo 2.0 curated themes including OLED Black and Warm Alabaster
        composeRule.onNodeWithText(ctx.getString(R.string.theme_oled)).performClick()
        composeRule.onNodeWithText(ctx.getString(R.string.theme_warm_paper)).performClick()
        composeRule.onNodeWithText(ctx.getString(R.string.theme_obsidian)).performClick()

        // 2. Return to Notes tab, create a new note, edit mixed Arabic & English title, and navigate back
        composeRule.onNodeWithContentDescription(ctx.getString(R.string.nav_notes)).performClick()
        composeRule.onNodeWithText(ctx.getString(R.string.home_new_note)).performClick()

        composeRule.waitUntil(timeoutMillis = 8_000L) {
            composeRule.onAllNodesWithTag("editor_title_field").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("editor_title_field")
            .performClick()
            .performTextInput("ملاحظات Silo 2.0")

        composeRule.onNodeWithContentDescription(ctx.getString(R.string.action_back)).performClick()

        // 3. Verify persisted bilingual note appears in Home overview and supports long-press selection mode
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            composeRule.onAllNodesWithText("ملاحظات Silo 2.0").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("ملاحظات Silo 2.0").assertIsDisplayed()
        composeRule.onNodeWithText("ملاحظات Silo 2.0").performTouchInput { longClick() }
        composeRule.onNodeWithContentDescription(ctx.getString(R.string.home_clear_selection)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(ctx.getString(R.string.home_clear_selection)).performClick()
    }
}

@RunWith(AndroidJUnit4::class)
class SiloRtlAndThemeRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun arabicRtlLayout_andSilo2Themes_renderCleanly() {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                SiloTheme(
                    themeMode = SiloThemeMode.SEPIA_PARCHMENT,
                    accentPreset = SiloAccentPreset.EMBER
                ) {
                    SiloEmptyState(
                        title = "مساحة هادئة لأفكارك",
                        body = "احفظ أفكارك، في مكان واحد."
                    )
                }
            }
        }
        composeRule.onNodeWithText("مساحة هادئة لأفكارك").assertIsDisplayed()
        composeRule.onNodeWithText("احفظ أفكارك، في مكان واحد.").assertIsDisplayed()
    }
}
