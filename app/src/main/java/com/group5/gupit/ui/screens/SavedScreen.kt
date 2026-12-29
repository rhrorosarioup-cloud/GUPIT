package com.group5.gupit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
 * Placeholder screen for saved hairstyles, displaying a clean monochrome empty-state list.
 */
@Composable
fun SavedScreen(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Text(
            text = "COLLECTION",
            style = MaterialTheme.typography.labelSmall,
            color = GupitMutedText
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Saved",
            style = MaterialTheme.typography.headlineMedium,
            color = GupitWhite
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Your bookmarked hairstyles and barber references.",
            style = MaterialTheme.typography.bodyMedium,
            color = GupitMutedText
        )

        Spacer(modifier = Modifier.height(24.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            item {
                SavedEmptyStateCard()
            }
        }
    }
}

@Composable
private fun SavedEmptyStateCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = GupitSurface,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = GupitSurfaceVariant,
                border = BorderStroke(1.dp, GupitBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = GupitIcons.Saved,
                        contentDescription = null,
                        tint = GupitSoftWhite,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "No saved hairstyles yet",
                style = MaterialTheme.typography.titleMedium,
                color = GupitWhite,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Complete a face scan to explore recommended cuts and save looks for later.",
                style = MaterialTheme.typography.bodyMedium,
                color = GupitMutedText,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun SavedScreenPreview() {
    GUPITTheme {
        SavedScreen()
    }
}
