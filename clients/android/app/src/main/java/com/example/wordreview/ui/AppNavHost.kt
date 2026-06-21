package com.example.wordreview.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.wordreview.ui.bank.BankScreen
import com.example.wordreview.ui.review.ReviewScreen
import com.example.wordreview.ui.settings.SettingsScreen

private sealed class Dest(val route: String, val label: String, val icon: ImageVector) {
    object Review : Dest("review", "复习", Icons.Filled.School)
    object Bank : Dest("bank", "词库", Icons.AutoMirrored.Filled.List)
    object Settings : Dest("settings", "设置", Icons.Filled.Settings)
}

private val destinations = listOf(Dest.Review, Dest.Bank, Dest.Settings)

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination

    Scaffold(
        bottomBar = {
            NavigationBar {
                destinations.forEach { dest ->
                    val selected = current?.hierarchy?.any { it.route == dest.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Dest.Review.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(Dest.Review.route) { ReviewScreen() }
            composable(Dest.Bank.route) { BankScreen() }
            composable(Dest.Settings.route) { SettingsScreen() }
        }
    }
}
