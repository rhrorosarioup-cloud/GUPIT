package com.group5.gupit.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import com.group5.gupit.ui.components.GupitIcons

/**
 * Top-level destinations in the GUPIT bottom navigation shell.
 */
enum class GupitDestination(
    val route: String,
    val label: String
) {
    Home("home", "Home"),
    Scan("scan", "Scan"),
    Saved("saved", "Saved");

    val icon: ImageVector
        get() = when (this) {
            Home -> GupitIcons.Home
            Scan -> GupitIcons.Scan
            Saved -> GupitIcons.Saved
        }

    companion object {
        const val RESULTS_ROUTE = "results"
    }
}
