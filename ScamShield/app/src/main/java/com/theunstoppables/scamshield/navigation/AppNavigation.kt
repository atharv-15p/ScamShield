
package com.theunstoppables.scamshield.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

import com.theunstoppables.scamshield.ui.screens.HomeScreen
import com.theunstoppables.scamshield.ui.screens.DetectionScreen
import com.theunstoppables.scamshield.ui.screens.SmsDetectionScreen
import com.theunstoppables.scamshield.ui.screens.FamilyScreen
import com.theunstoppables.scamshield.ui.screens.AlertsScreen
import com.theunstoppables.scamshield.ui.screens.SettingsScreen

private val Navy = Color(0xFF091525)
private val CardColor = Color(0xFF142438)
private val Teal = Color(0xFF36D6C5)
private val Muted = Color(0xFF9CB0C7)
private val White = Color(0xFFF4F7FC)

@Composable
fun AppNavigation() {

    val navController = rememberNavController()

    var protectionActive by rememberSaveable {
        mutableStateOf(false)
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Teal,
            background = Navy,
            surface = CardColor,
            onPrimary = Navy,
            onBackground = White,
            onSurface = White,
            onSurfaceVariant = Muted
        )
    ) {

        Scaffold(
            containerColor = Navy,

            bottomBar = {

                NavigationBar(
                    containerColor = Color(0xFF101E30),
                    contentColor = White
                ) {

                    Screen.bottomNavigationItems.forEach { screen ->

                        val selected = currentRoute == screen.route

                        val symbol = when (screen) {
                            Screen.Home -> "⌂"
                            Screen.Alerts -> "◉"
                            Screen.Family -> "♡"
                            Screen.Settings -> "⚙"
                            else -> "•"
                        }

                        NavigationBarItem(
                            selected = selected,

                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(
                                        navController.graph.findStartDestination().id
                                    ) {
                                        saveState = true
                                    }

                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },

                            icon = {
                                Text(symbol)
                            },

                            label = {
                                Text(screen.title)
                            },

                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Teal,
                                selectedTextColor = Teal,
                                indicatorColor = Color(0xFF203B4D),
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }

        ) { innerPadding ->

            NavHost(
                navController = navController,
                startDestination = Screen.Home.route,
                modifier = Modifier.padding(innerPadding)
            ) {

                composable(Screen.Home.route) {

                    HomeScreen(
                        protectionActive = protectionActive,

                        onToggleProtection = {
                            protectionActive = !protectionActive
                        },

                        onNavigateToFamily = {
                            navController.navigate(Screen.Family.route)
                        },

                        onNavigateToDetection = {
                            navController.navigate(Screen.Detection.route)
                        }
                    )
                }

                composable(Screen.Detection.route) {

                    DetectionScreen(
                        protectionActive = protectionActive,

                        onToggleProtection = {
                            protectionActive = !protectionActive
                        },

                        onBack = {
                            navController.popBackStack()
                        },

                        onNavigateToSms = {
                            navController.navigate(Screen.SmsDetection.route)
                        }
                    )
                }

                composable(Screen.SmsDetection.route) {
                    SmsDetectionScreen()
                }

                composable(Screen.Family.route) {
                    FamilyScreen()
                }

                composable(Screen.Alerts.route) {
                    AlertsScreen()
                }

                composable(Screen.Settings.route) {
                    SettingsScreen()
                }
            }
        }
    }
}
