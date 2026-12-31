package com.group5.gupit.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import com.group5.gupit.ui.components.GupitIcons

/**
 * Unauthenticated flow routes.
 */
object AuthRoutes {
    const val SIGN_IN = "auth/sign_in"
    const val SIGN_UP = "auth/sign_up"
    const val VERIFY_EMAIL = "auth/verify_email"
}

/**
 * Top-level destinations in the Customer bottom navigation shell (`role == customer`).
 */
enum class CustomerDestination(
    val route: String,
    val label: String
) {
    Home("customer/home", "Home"),
    Scan("customer/scan", "Scan"),
    Saved("customer/saved", "Saved"),
    Shops("customer/shops", "Shops");

    val icon: ImageVector
        get() = when (this) {
            Home -> GupitIcons.Home
            Scan -> GupitIcons.Scan
            Saved -> GupitIcons.Saved
            Shops -> GupitIcons.Store
        }

    companion object {
        const val RESULTS_ROUTE = "customer/results"
    }
}

/**
 * Top-level destinations in the isolated Barber Console shell (`role == barber_owner`).
 * Shares zero routes or screens with [AdminDestination].
 */
enum class BarberDestination(
    val route: String,
    val label: String
) {
    Queue("barber/queue", "Queue"),
    Shop("barber/shop", "Shop"),
    CutCardQr("barber/cut_card_qr", "Cut Card QR");

    val icon: ImageVector
        get() = when (this) {
            Queue -> GupitIcons.Queue
            Shop -> GupitIcons.Store
            CutCardQr -> GupitIcons.QrCode
        }
}

/**
 * Top-level destinations in the isolated Admin Dashboard shell (`role == system_admin`).
 * Shares zero routes or screens with [BarberDestination].
 */
enum class AdminDestination(
    val route: String,
    val label: String
) {
    Shops("admin/shops", "Shops"),
    Styles("admin/styles", "Styles"),
    Reports("admin/reports", "Reports"),
    Metrics("admin/metrics", "Metrics");

    val icon: ImageVector
        get() = when (this) {
            Shops -> GupitIcons.Store
            Styles -> GupitIcons.Styles
            Reports -> GupitIcons.Reports
            Metrics -> GupitIcons.Metrics
        }
}
