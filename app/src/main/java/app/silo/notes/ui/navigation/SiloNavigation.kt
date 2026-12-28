package app.silo.notes.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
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
import app.silo.notes.ui.theme.SiloMotion
import app.silo.notes.ui.theme.SiloNavBarStyle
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
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings);

    companion object {
        fun indexOfRoute(route: String?): Int =
            entries.indexOfFirst { it.route == route }
    }
}

sealed interface AppLaunchShortcut {
    data object NewNote : AppLaunchShortcut
    data object NewChecklist : AppLaunchShortcut
    data object OpenSearch : AppLaunchShortcut
    data class OpenNote(val noteId: String) : AppLaunchShortcut
}

object SiloRoutes {
    const val EDITOR_PATTERN = "editor/{noteId}"
    fun editorRoute(noteId: String): String = "editor/$noteId"
}

@Composable
fun SiloAppRoot(
    pendingShortcut: AppLaunchShortcut? = null,
    onShortcutConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val reducedMotion = LocalSiloReducedMotion.current
    val duration = if (reducedMotion) 0 else SiloTheme.motion.mediumMillis

    var requestedHomeFilter by rememberSaveable { mutableStateOf<NotesViewFilter?>(null) }
    var requestedQuickAction by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingShortcut) {
        when (pendingShortcut) {
            AppLaunchShortcut.NewNote -> {
                requestedQuickAction = "new_note"
                navController.navigate(MainTabDestination.NOTES.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                    launchSingleTop = true
                }
                onShortcutConsumed()
            }
            AppLaunchShortcut.NewChecklist -> {
                requestedQuickAction = "new_checklist"
                navController.navigate(MainTabDestination.NOTES.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                    launchSingleTop = true
                }
                onShortcutConsumed()
            }
            AppLaunchShortcut.OpenSearch -> {
                navController.navigate(MainTabDestination.SEARCH.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                }
                onShortcutConsumed()
            }
            is AppLaunchShortcut.OpenNote -> {
                navController.navigate(SiloRoutes.editorRoute(pendingShortcut.noteId))
                onShortcutConsumed()
            }
            null -> Unit
        }
    }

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
            enterTransition = {
                if (reducedMotion) fadeIn(tween(0))
                else {
                    val fromIdx = MainTabDestination.indexOfRoute(initialState.destination.route)
                    val toIdx = MainTabDestination.indexOfRoute(targetState.destination.route)
                    if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                        val dir = if (toIdx > fromIdx) 1 else -1
                        slideInHorizontally(SiloMotion.emphasizedTween(duration, false)) { (it * 0.08f * dir).toInt() } +
                            fadeIn(tween(duration))
                    } else {
                        fadeIn(tween(duration))
                    }
                }
            },
            exitTransition = {
                if (reducedMotion) fadeOut(tween(0))
                else fadeOut(tween((duration * 0.7f).toInt()))
            },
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
                    onConsumedInitialFilter = { requestedHomeFilter = null },
                    quickAction = requestedQuickAction,
                    onConsumedQuickAction = { requestedQuickAction = null }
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
                    else slideInHorizontally(SiloMotion.emphasizedTween(280, false)) { it / 6 } +
                        scaleIn(initialScale = 0.96f, animationSpec = SiloMotion.emphasizedTween(280, false)) +
                        fadeIn(tween(220))
                },
                exitTransition = {
                    if (reducedMotion) fadeOut(tween(0))
                    else fadeOut(tween(140))
                },
                popEnterTransition = {
                    if (reducedMotion) fadeIn(tween(0))
                    else scaleIn(initialScale = 0.98f, animationSpec = tween(220)) + fadeIn(tween(220))
                },
                popExitTransition = {
                    if (reducedMotion) fadeOut(tween(0))
                    else slideOutHorizontally(SiloMotion.emphasizedTween(240, false)) { it / 5 } +
                        scaleOut(targetScale = 0.97f, animationSpec = tween(200)) +
                        fadeOut(tween(200))
                }
            ) {
                NoteEditorScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenNote = { newId ->
                        navController.navigate(SiloRoutes.editorRoute(newId))
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = showBottomBar,
            enter = slideInVertically(SiloMotion.smoothSpring(reducedMotion)) { it } + fadeIn(),
            exit = slideOutVertically(SiloMotion.smoothSpring(reducedMotion)) { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            SiloBottomNavigationBar(
                currentRoute = currentRoute,
                navBarStyle = SiloTheme.navBarStyle,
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
    navBarStyle: SiloNavBarStyle,
    onSelectTab: (MainTabDestination) -> Unit
) {
    val tick = rememberSiloHaptics()
    val reducedMotion = LocalSiloReducedMotion.current

    when (navBarStyle) {
        SiloNavBarStyle.DOCKED -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SiloTheme.colors.surface1.copy(alpha = 0.98f),
                shadowElevation = SiloTheme.elevation.raised
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = SiloTheme.colors.borderSubtle, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SiloTheme.spacing.md, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MainTabDestination.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val contentColor by animateColorAsState(
                                targetValue = if (selected) SiloTheme.colors.accent else SiloTheme.colors.textSecondary,
                                animationSpec = SiloMotion.snappySpring(reducedMotion),
                                label = "DockedNavColor"
                            )
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.08f else 1f,
                                animationSpec = SiloMotion.snappySpring(reducedMotion),
                                label = "DockedIconScale"
                            )
                            Column(
                                modifier = Modifier
                                    .clip(SiloTheme.radius.md)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        tick()
                                        onSelectTab(tab)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes),
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                                )
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = SiloTheme.typography.labelSmall,
                                    color = contentColor
                                )
                            }
                        }
                    }
                }
            }
        }

        SiloNavBarStyle.FLOATING_PILL, SiloNavBarStyle.COMPACT -> {
            val isCompact = navBarStyle == SiloNavBarStyle.COMPACT
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.sm),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = SiloTheme.radius.pill,
                    color = SiloTheme.colors.surface2.copy(alpha = 0.97f),
                    border = BorderStroke(1.dp, SiloTheme.colors.borderStrong.copy(alpha = 0.65f)),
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
                                targetValue = when {
                                    isCompact -> 14.dp
                                    selected -> 18.dp
                                    else -> 14.dp
                                },
                                animationSpec = SiloMotion.snappySpring(reducedMotion),
                                label = "NavPillPadding"
                            )
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) SiloTheme.colors.accentContainer else SiloTheme.colors.surface2.copy(alpha = 0f),
                                animationSpec = SiloMotion.snappySpring(reducedMotion),
                                label = "NavPillBg"
                            )
                            val contentColor by animateColorAsState(
                                targetValue = if (selected) SiloTheme.colors.accent else SiloTheme.colors.textSecondary,
                                animationSpec = SiloMotion.snappySpring(reducedMotion),
                                label = "NavPillContent"
                            )
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.08f else 1f,
                                animationSpec = SiloMotion.snappySpring(reducedMotion),
                                label = "NavIconScale"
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
                                    .padding(horizontal = horizontalPadding, vertical = if (isCompact) 9.dp else 10.dp),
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
                                        modifier = Modifier
                                            .size(SiloTheme.iconSizes.md)
                                            .graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                                    )
                                    AnimatedVisibility(visible = selected && !isCompact) {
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
    }
}
