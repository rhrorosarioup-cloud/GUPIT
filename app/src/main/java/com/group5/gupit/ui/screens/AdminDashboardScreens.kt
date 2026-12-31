package com.group5.gupit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.group5.gupit.ui.components.GupitIcons
import com.group5.gupit.ui.theme.GUPITTheme
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSoftWhite
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitSurfaceVariant
import com.group5.gupit.ui.theme.GupitWhite

/**
 * Admin Dashboard — Shops tab shell (`role == system_admin`).
 */
@Composable
fun AdminShopsScreen(
    modifier: Modifier = Modifier
) {
    AdminShellScreenLayout(
        eyebrow = "ADMIN DASHBOARD · SHOPS",
        title = "Shop Approvals",
        subtitle = "Review barbershop applications, verify documents, and manage directory status.",
        icon = GupitIcons.Store,
        badge = "MILESTONE 4 SHELL",
        statusTitle = "No pending shop reviews",
        statusDetail = "Barbershop onboarding approval workflows and suspension controls will connect here in Milestone 4.",
        summaryCards = listOf(
            "PENDING" to "0",
            "VERIFIED" to "0"
        ),
        moduleNotes = listOf(
            "Verify business details before publishing a shop to the customer directory.",
            "Audit barbershop status changes independently of barber console operations."
        ),
        modifier = modifier
    )
}

/**
 * Admin Dashboard — Styles tab shell (`role == system_admin`).
 */
@Composable
fun AdminStylesScreen(
    modifier: Modifier = Modifier
) {
    AdminShellScreenLayout(
        eyebrow = "ADMIN DASHBOARD · STYLES",
        title = "Style Catalog",
        subtitle = "Maintain the canonical hairstyle catalog, Taglish barber scripts, and blueprint imagery.",
        icon = GupitIcons.Styles,
        badge = "MILESTONE 4 SHELL",
        statusTitle = "Catalog editor ready for Milestone 4",
        statusDetail = "Create, update, and curate hairstyles in public.hairstyles with face-shape and hair-type mappings.",
        summaryCards = listOf(
            "CATALOG" to "ACTIVE",
            "BLUEPRINTS" to "SYNCED"
        ),
        moduleNotes = listOf(
            "Manage local aliases and Taglish chair scripts used by AI ranking.",
            "Upload and validate high-contrast monochrome style blueprints."
        ),
        modifier = modifier
    )
}

/**
 * Admin Dashboard — Reports tab shell (`role == system_admin`).
 */
@Composable
fun AdminReportsScreen(
    modifier: Modifier = Modifier
) {
    AdminShellScreenLayout(
        eyebrow = "ADMIN DASHBOARD · REPORTS",
        title = "Moderation Reports",
        subtitle = "Triage flagged listings, customer feedback issues, and account safety alerts.",
        icon = GupitIcons.Reports,
        badge = "MILESTONE 4 SHELL",
        statusTitle = "Moderation queue is clear",
        statusDetail = "Reported shops, abusive content flags, and resolution audit logs will populate here in Milestone 4.",
        summaryCards = listOf(
            "OPEN" to "0",
            "RESOLVED" to "0"
        ),
        moduleNotes = listOf(
            "Review submitted incidents with full timestamped context.",
            "Enforce platform guidelines with clear resolution tracking."
        ),
        modifier = modifier
    )
}

/**
 * Admin Dashboard — Metrics tab shell (`role == system_admin`).
 */
@Composable
fun AdminMetricsScreen(
    modifier: Modifier = Modifier
) {
    AdminShellScreenLayout(
        eyebrow = "ADMIN DASHBOARD · METRICS",
        title = "Platform Metrics",
        subtitle = "Monitor daily AI scan volume, user growth, and system quota utilization.",
        icon = GupitIcons.Metrics,
        badge = "MILESTONE 4 SHELL",
        statusTitle = "Telemetry dashboards coming in Milestone 4",
        statusDetail = "Aggregated AI usage logs, Asia/Manila daily scan trends, and verified account metrics will appear here.",
        summaryCards = listOf(
            "QUOTA CAP" to "5 / DAY",
            "TIMEZONE" to "PHT"
        ),
        moduleNotes = listOf(
            "Track full photo scans vs. fast profile-override re-ranks.",
            "Monitor API latency, verification rates, and active role distribution."
        ),
        modifier = modifier
    )
}

@Composable
private fun AdminShellScreenLayout(
    eyebrow: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    badge: String,
    statusTitle: String,
    statusDetail: String,
    summaryCards: List<Pair<String, String>>,
    moduleNotes: List<String>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = GupitMutedText
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = GupitWhite
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = GupitMutedText
            )
        }

        if (summaryCards.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                summaryCards.forEach { (label, value) ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = GupitSurface,
                        border = BorderStroke(1.dp, GupitBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = GupitMutedText
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleLarge,
                                color = GupitWhite
                            )
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = GupitSurface,
            border = BorderStroke(1.dp, GupitBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                    color = GupitSurfaceVariant,
                    border = BorderStroke(1.dp, GupitBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = GupitWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = GupitSurfaceVariant,
                    border = BorderStroke(1.dp, GupitBorder)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitSoftWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = statusTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = GupitWhite,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = statusDetail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GupitMutedText,
                    textAlign = TextAlign.Center
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = GupitSurface,
            border = BorderStroke(1.dp, GupitBorder)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "ADMIN GOVERNANCE SCOPE",
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText
                )
                moduleNotes.forEach { note ->
                    HorizontalDivider(thickness = 1.dp, color = GupitBorder)
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GupitSoftWhite
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun AdminShopsScreenPreview() {
    GUPITTheme {
        AdminShopsScreen()
    }
}
