package com.group5.gupit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
 * Customer-only Shops placeholder destination prepared for Milestone 3.
 */
@Composable
fun CustomerShopsScreen(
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
                text = "DIRECTORY",
                style = MaterialTheme.typography.labelSmall,
                color = GupitMutedText
            )
            Text(
                text = "Shops",
                style = MaterialTheme.typography.headlineMedium,
                color = GupitWhite
            )
            Text(
                text = "Discover verified local barbershops and live walk-in queues.",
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
                    .padding(horizontal = 24.dp, vertical = 32.dp),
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
                            imageVector = GupitIcons.Store,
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
                        text = "COMING IN MILESTONE 3",
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitSoftWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "Barbershop discovery is on the way",
                    style = MaterialTheme.typography.titleMedium,
                    color = GupitWhite,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Browse verified partner shops near you, check queue length in real time, and bring your saved Cut Card straight to the chair.",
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
                    text = "PLANNED CAPABILITIES",
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText
                )
                HorizontalDivider(thickness = 1.dp, color = GupitBorder)
                CustomerShopFeatureRow(
                    code = "01",
                    title = "Verified partner shops",
                    detail = "Curated barbershops reviewed and approved on GUPIT."
                )
                HorizontalDivider(thickness = 1.dp, color = GupitBorder)
                CustomerShopFeatureRow(
                    code = "02",
                    title = "Live walk-in queue",
                    detail = "Join the line remotely and track your turn before arriving."
                )
                HorizontalDivider(thickness = 1.dp, color = GupitBorder)
                CustomerShopFeatureRow(
                    code = "03",
                    title = "Instant Cut Card handoff",
                    detail = "Share your AI-matched style notes with your barber via QR."
                )
            }
        }
    }
}

@Composable
private fun CustomerShopFeatureRow(
    code: String,
    title: String,
    detail: String
) {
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
                    text = code,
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
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = GupitWhite
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = GupitMutedText
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun CustomerShopsScreenPreview() {
    GUPITTheme {
        CustomerShopsScreen()
    }
}
