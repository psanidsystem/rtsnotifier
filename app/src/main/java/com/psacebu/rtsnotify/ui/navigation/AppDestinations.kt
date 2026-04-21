package com.psacebu.rtsnotify.ui.navigation

sealed class AppDestinations(val route: String, val label: String) {
    data object Dashboard : AppDestinations("dashboard", "Dashboard")
    data object Import : AppDestinations("import", "Import")
    data object Clients : AppDestinations("clients", "Clients")
    data object Reports : AppDestinations("reports", "Reports")
    data object Dialer : AppDestinations("dialer/{clientId}", "Dialer") {
        fun createRoute(clientId: Long): String = "dialer/$clientId"
    }
    data object ClientDetail : AppDestinations("client/{clientId}", "Detail") {
        fun createRoute(clientId: Long): String = "client/$clientId"
    }
}
