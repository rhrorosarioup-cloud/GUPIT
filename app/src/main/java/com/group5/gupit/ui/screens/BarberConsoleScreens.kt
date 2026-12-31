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
 * Barber Console — Queue tab shell (`role == barber_owner`).
 */
@Composable
fun BarberQueueScreen(
    ownerName: String,
    modifier: Modifier = Modifier
) {
    BarberShellScreenLayout(
        eyebrow = "BARBER CONSOLE · QUEUE",
        title = "Live Queue",
        subtitle = if (ownerName.isNotBlank()) {
            "Welcome, $ownerName. Manage incoming walk-ins and active chairs here."
        } else {
            "Manage incoming walk-ins and active chairs from one place."
        },
        icon = GupitIcons.Queue,
        badge = "READY FOR MILESTONE 3",
        emptyTitle = "No active queue yet",
        emptyDetail = "Once your barbershop is configured and live, walk-in tickets and chair assignments will appear here in real time.",
        checklistHeading = "QUEUE WORKFLOW",
        checklistItems = listOf(
            "01" to ("Check in walk-ins" to "Call the next ticket and update chair status in one tap."),
            "02" to ("Review style context" to "See each customer's preferred cut and barber script upfront."),
            "03" to ("Track wait estimates" to "Keep wait times transparent for nearby customers.")
        ),
        modifier = modifier
    )
}

/**
 * Barber Console — Shop tab shell (`role == barber_owner`).
 */
@Composable
fun BarberShopScreen(
    modifier: Modifier = Modifier
) {
    BarberShellScreenLayout(
        eyebrow = "BARBER CONSOLE · SHOP",
        title = "Shop Profile",
        subtitle = "Configure your barbershop identity, operating hours, and service lineup.",
        icon = GupitIcons.Store,
        badge = "SETUP SHELL · MILESTONE 3",
        emptyTitle = "Shop profile not created yet",
        emptyDetail = "Shop onboarding, address verification, operating hours, and service pricing will unlock here in Milestone 3.",
        checklistHeading = "ONBOARDING STEPS",
        checklistItems = listOf(
            "01" to ("Shop details" to "Add your barbershop name, location, and operating schedule."),
            "02" to ("Service menu" to "List haircut services, durations, and transparent pricing."),
            "03" to ("Verification review" to "Submit your shop listing for directory approval.")
        ),
        modifier = modifier
    )
}

/**
 * Barber Console — Cut Card QR tab shell (`role == barber_owner`).
 */
@Composable
fun BarberCutCardQrScreen(
    modifier: Modifier = Modifier
) {
    BarberShellScreenLayout(
        eyebrow = "BARBER CONSOLE · CUT CARD",
        title = "Cut Card QR",
        subtitle = "Scan a customer's Cut Card QR to inspect their recommended style and Taglish barber notes.",
        icon = GupitIcons.QrCode,
        badge = "READY FOR MILESTONE 2",
        emptyTitle = "QR scanner standing by",
        emptyDetail = "In Milestone 2, scan customer Cut Cards to view face-shape notes, reference blueprints, and exact clipper guard instructions at the chair.",
        checklistHeading = "AT THE CHAIR",
        checklistItems = listOf(
            "01" to ("Scan customer QR" to "Pull up the customer's saved hairstyle blueprint instantly."),
            "02" to ("Read Taglish script" to "Review side fade guards, crown length, and finish notes."),
            "03" to ("Confirm before cutting" to "Align expectations cleanly before picking up the clippers.")
        ),
        modifier = modifier
    )
}

@Composable
private fun BarberShellScreenLayout(
    eyebrow: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    badge: String,
    emptyTitle: String,
    emptyDetail: String,
    checklistHeading: String,
    checklistItems: List<Pair<String, Pair<String, String>>>,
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
                    text = emptyTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = GupitWhite,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = emptyDetail,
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = checklistHeading,
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText
                )
                checklistItems.forEachIndexed { index, (step, content) ->
                    HorizontalDivider(thickness = 1.dp, color = GupitBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            modifier = Modifier.size(28.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = GupitSurfaceVariant,
                            border = BorderStroke(1.dp, GupitBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GupitWhite
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = content.first,
                                style = MaterialTheme.typography.titleMedium,
                                color = GupitWhite
                            )
                            Text(
                                text = content.second,
                                style = MaterialTheme.typography.bodyMedium,
                                color = GupitMutedText
                            )
                        }
                    }
                    if (index == checklistItems.lastIndex) {
                        // Clean bottom breathing room inside card
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun BarberQueueScreenPreview() {
    GUPITTheme {
        BarberQueueScreen(ownerName = "Mang Tony")
    }
}
