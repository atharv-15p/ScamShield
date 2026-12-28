
package com.theunstoppables.scamshield.navigation

sealed class Screen(val route: String, val title: String) {

    data object Home : Screen("home", "Home")

    data object Detection : Screen("detection", "Live Detection")

    data object SmsDetection : Screen("sms_detection", "SMS Detection")

    data object Family : Screen("family", "Family")

    data object Alerts : Screen("alerts", "Alerts")

    data object Settings : Screen("settings", "Settings")

    companion object {
        val bottomNavigationItems = listOf(
            Home,
            Alerts,
            Family,
            Settings
        )
    }
}
