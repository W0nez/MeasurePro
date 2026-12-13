package com.measurepro.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.measurepro.app.viewmodel.HistoryViewModel
import com.measurepro.app.viewmodel.SettingsViewModel

private class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Главная", Icons.Default.Home),
    Tab("history", "История", Icons.AutoMirrored.Filled.List),
    Tab("settings", "Настройки", Icons.Default.Settings)
)

@Composable
fun AppRoot(settingsVm: SettingsViewModel, historyVm: HistoryViewModel) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val topLevel = tabs.any { it.route == route }

    fun goTop(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                if (topLevel) {
                    NavigationBar {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = route == t.route,
                                onClick = { goTop(t.route) },
                                icon = { Icon(t.icon, t.label) },
                                label = { Text(t.label) }
                            )
                        }
                    }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                NavHost(nav, startDestination = "home") {
                    val back: () -> Unit = { nav.popBackStack() }
                    composable("home") {
                        HomeScreen { r -> if (tabs.any { it.route == r }) goTop(r) else nav.navigate(r) { launchSingleTop = true } }
                    }
                    composable("history") { HistoryScreen(settingsVm, historyVm) }
                    composable("settings") { SettingsScreen(settingsVm) }
                    composable("ruler") { RulerScreen(settingsVm, historyVm, back) }
                    composable("protractor") { ProtractorScreen(settingsVm, historyVm, back) }
                    composable("level") { LevelScreen(settingsVm, historyVm, back) }
                    composable("area") { AreaScreen(settingsVm, historyVm, back) }
                    composable("height") { HeightScreen(settingsVm, historyVm, back) }
                }
            }
        }
    }
}
