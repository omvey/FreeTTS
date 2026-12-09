package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.KelamViewModel
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TranscribeScreen
import com.example.ui.screens.TtsStudioScreen
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.DeepBronze
import com.example.ui.theme.IvoryText
import com.example.ui.theme.KelamSuaraTheme
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateText
import kotlinx.serialization.Serializable

@Serializable
object TtsRoute

@Serializable
object TranscribeRoute

@Serializable
object HistoryRoute

@Serializable
object SettingsRoute

private data class NavTabItem(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KelamSuaraTheme {
                KelamSuaraApp()
            }
        }
    }
}

@Composable
fun KelamSuaraApp(
    viewModel: KelamViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val navTabs = remember {
        listOf(
            NavTabItem(
                route = TtsRoute,
                labelRes = R.string.nav_tts,
                selectedIcon = Icons.Filled.GraphicEq,
                unselectedIcon = Icons.Outlined.GraphicEq,
                testTag = "nav_tts"
            ),
            NavTabItem(
                route = TranscribeRoute,
                labelRes = R.string.nav_transcribe,
                selectedIcon = Icons.Filled.Subtitles,
                unselectedIcon = Icons.Outlined.Subtitles,
                testTag = "nav_transcribe"
            ),
            NavTabItem(
                route = HistoryRoute,
                labelRes = R.string.nav_history,
                selectedIcon = Icons.Filled.History,
                unselectedIcon = Icons.Outlined.History,
                testTag = "nav_history"
            ),
            NavTabItem(
                route = SettingsRoute,
                labelRes = R.string.nav_settings,
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings"
            )
        )
    }

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MidnightSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BurnishedGold,
                                    selectedTextColor = BurnishedGold,
                                    indicatorColor = DeepBronze,
                                    unselectedIconColor = SlateText,
                                    unselectedTextColor = SlateText
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MidnightSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) BurnishedGold else IvoryText
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = BurnishedGold,
                                    selectedTextColor = BurnishedGold,
                                    indicatorColor = DeepBronze,
                                    unselectedIconColor = SlateText,
                                    unselectedTextColor = SlateText
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = TtsRoute,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable<TtsRoute> {
                        TtsStudioScreen(
                            viewModel = viewModel,
                            onOpenSettings = { navigateToTab(SettingsRoute) }
                        )
                    }
                    composable<TranscribeRoute> {
                        TranscribeScreen(
                            viewModel = viewModel,
                            onNavigateToTts = { navigateToTab(TtsRoute) },
                            onOpenSettings = { navigateToTab(SettingsRoute) }
                        )
                    }
                    composable<HistoryRoute> {
                        HistoryScreen(
                            viewModel = viewModel,
                            onReuseInTts = { text ->
                                viewModel.updateScriptText(text)
                                navigateToTab(TtsRoute)
                            }
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }
}
