package app.silo.notes.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.silo.notes.R
import app.silo.notes.domain.model.NotesViewFilter
import app.silo.notes.ui.components.rememberSiloHaptics
import app.silo.notes.ui.editor.NoteEditorScreen
import app.silo.notes.ui.screens.folders.FoldersScreen
import app.silo.notes.ui.screens.home.HomeScreen
import app.silo.notes.ui.screens.search.SearchScreen
import app.silo.notes.ui.screens.settings.SettingsScreen
import app.silo.notes.ui.theme.LocalSiloReducedMotion
import app.silo.notes.ui.theme.SiloTheme

enum class MainTabDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    NOTES("notes", R.string.nav_notes, Icons.AutoMirrored.Filled.Notes, Icons.AutoMirrored.Outlined.Notes),
    FOLDERS("folders", R.string.nav_folders, Icons.Filled.Folder, Icons.Outlined.Folder),
    SEARCH("search", R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

object SiloRoutes {
    const val EDITOR_PATTERN = "editor/{noteId}"
    fun editorRoute(noteId: String): String = "editor/$noteId"
}

@Composable
fun SiloAppRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val reducedMotion = LocalSiloReducedMotion.current
    val duration = if (reducedMotion) 0 else SiloTheme.motion.mediumMillis

    var requestedHomeFilter by rememberSaveable { mutableStateOf<NotesViewFilter?>(null) }

    val showBottomBar = remember(currentRoute) {
        MainTabDestination.entries.any { it.route == currentRoute }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SiloTheme.colors.background)
    ) {
        NavHost(
            navController = navController,
            startDestination = MainTabDestination.NOTES.route,
            enterTransition = { fadeIn(animationSpec = tween(duration)) },
            exitTransition = { fadeOut(animationSpec = tween(duration)) },
            modifier = Modifier.fillMaxSize()
        ) {
            composable(MainTabDestination.NOTES.route) {
                HomeScreen(
                    onOpenNote = { id -> navController.navigate(SiloRoutes.editorRoute(id)) },
                    onOpenSearch = {
                        navController.navigate(MainTabDestination.SEARCH.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    initialFilter = requestedHomeFilter,
                    onConsumedInitialFilter = { requestedHomeFilter = null }
                )
            }

            composable(MainTabDestination.FOLDERS.route) {
                FoldersScreen(
                    onOpenNote = { id -> navController.navigate(SiloRoutes.editorRoute(id)) }
                )
            }

            composable(MainTabDestination.SEARCH.route) {
                SearchScreen(
                    onOpenNote = { id -> navController.navigate(SiloRoutes.editorRoute(id)) }
                )
            }

            composable(MainTabDestination.SETTINGS.route) {
                SettingsScreen(
                    onOpenTrashNotes = {
                        requestedHomeFilter = NotesViewFilter.TRASH
                        navController.navigate(MainTabDestination.NOTES.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(
                route = SiloRoutes.EDITOR_PATTERN,
                arguments = listOf(navArgument("noteId") { type = NavType.StringType }),
                enterTransition = {
                    if (reducedMotion) fadeIn(tween(0))
                    else slideInHorizontally(tween(duration)) { it / 5 } + fadeIn(tween(duration))
                },
                exitTransition = {
                    if (reducedMotion) fadeOut(tween(0))
                    else fadeOut(tween(duration / 2))
                },
                popEnterTransition = { fadeIn(tween(duration)) },
                popExitTransition = {
                    if (reducedMotion) fadeOut(tween(0))
                    else slideOutHorizontally(tween(duration)) { it / 4 } + fadeOut(tween(duration))
                }
            ) {
                NoteEditorScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }

        AnimatedVisibility(
            visible = showBottomBar,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            SiloBottomNavigationBar(
                currentRoute = currentRoute,
                onSelectTab = { destination ->
                    if (currentRoute != destination.route) {
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun SiloBottomNavigationBar(
    currentRoute: String?,
    onSelectTab: (MainTabDestination) -> Unit
) {
    val tick = rememberSiloHaptics()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = SiloTheme.radius.pill,
            color = SiloTheme.colors.surface2.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle),
            shadowElevation = SiloTheme.elevation.raised
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainTabDestination.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val horizontalPadding by animateDpAsState(
                        targetValue = if (selected) 16.dp else 14.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "NavPillPadding"
                    )
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) SiloTheme.colors.accentContainer else SiloTheme.colors.surface2.copy(alpha = 0f),
                        animationSpec = tween(SiloTheme.motion.fastMillis),
                        label = "NavPillBg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) SiloTheme.colors.accent else SiloTheme.colors.textSecondary,
                        animationSpec = tween(SiloTheme.motion.fastMillis),
                        label = "NavPillContent"
                    )

                    Box(
                        modifier = Modifier
                            .clip(SiloTheme.radius.pill)
                            .background(pillBg)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                tick()
                                onSelectTab(tab)
                            }
                            .padding(horizontal = horizontalPadding, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.labelRes),
                                tint = contentColor,
                                modifier = Modifier.size(SiloTheme.iconSizes.md)
                            )
                            AnimatedVisibility(visible = selected) {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = SiloTheme.typography.labelMedium,
                                    color = SiloTheme.colors.onAccentContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
