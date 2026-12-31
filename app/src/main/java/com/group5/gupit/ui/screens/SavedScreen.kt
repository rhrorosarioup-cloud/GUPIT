package com.group5.gupit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.group5.gupit.data.HairstyleDetails
import com.group5.gupit.data.SavedHairstyle
import com.group5.gupit.ui.components.BarberNotesSection
import com.group5.gupit.ui.components.GupitIcons
import com.group5.gupit.ui.components.HairstyleReferenceBlueprint
import com.group5.gupit.ui.theme.GUPITTheme
import com.group5.gupit.ui.theme.GupitBlack
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSoftWhite
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitSurfaceElevated
import com.group5.gupit.ui.theme.GupitSurfaceVariant
import com.group5.gupit.ui.theme.GupitWhite
import java.util.Locale

/**
 * Displays the user's saved hairstyles with loading, error/retry, empty, and delete states.
 */
@Composable
fun SavedScreen(
    savedHairstyles: List<SavedHairstyle> = emptyList(),
    isLoading: Boolean = false,
    errorMessage: String? = null,
    deletingIds: Set<String> = emptySet(),
    onRefresh: () -> Unit = {},
    onDelete: (String) -> Unit = {},
    onCopyBarberNotes: (String, String, String) -> Unit = { _, _, _ -> },
    onStartScan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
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
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = GupitSurface,
                border = BorderStroke(1.dp, GupitBorder)
            ) {
                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.size(42.dp)
                ) {
                    if (isLoading && savedHairstyles.isNotEmpty()) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = GupitWhite,
                            trackColor = GupitBorder,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = GupitIcons.Refresh,
                            contentDescription = "Refresh saved hairstyles",
                            tint = if (isLoading) GupitMutedText else GupitWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        when {
            isLoading && savedHairstyles.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    SavedLoadingCard()
                }
            }

            errorMessage != null && savedHairstyles.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    SavedErrorCard(
                        message = errorMessage,
                        onRetry = onRefresh
                    )
                }
            }

            savedHairstyles.isEmpty() -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    item(key = "empty_state") {
                        SavedEmptyStateCard(onStartScan = onStartScan)
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (errorMessage != null) {
                        item(key = "inline_error") {
                            SavedInlineErrorBanner(
                                message = errorMessage,
                                onRetry = onRefresh
                            )
                        }
                    }

                    items(
                        items = savedHairstyles,
                        key = { it.id }
                    ) { saved ->
                        SavedHairstyleCard(
                            saved = saved,
                            isDeleting = deletingIds.contains(saved.id),
                            onDelete = { onDelete(saved.id) },
                            onCopyBarberNotes = onCopyBarberNotes
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedLoadingCard() {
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = GupitWhite,
                trackColor = GupitBorder,
                strokeWidth = 2.5.dp
            )
            Text(
                text = "Loading saved hairstyles...",
                style = MaterialTheme.typography.bodyMedium,
                color = GupitMutedText,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SavedErrorCard(
    message: String,
    onRetry: () -> Unit
) {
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
            Text(
                text = "COULD NOT LOAD SAVED STYLES",
                style = MaterialTheme.typography.labelSmall,
                color = GupitMutedText,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = GupitSoftWhite,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GupitWhite,
                    contentColor = GupitBlack
                )
            ) {
                Text(
                    text = "Retry",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun SavedInlineErrorBanner(
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = GupitSurfaceVariant,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = GupitSoftWhite,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, GupitBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = GupitSurface,
                    contentColor = GupitWhite
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Retry",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun SavedEmptyStateCard(
    onStartScan: () -> Unit = {}
) {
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
                        tint = GupitWhite,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "No saved styles yet",
                style = MaterialTheme.typography.titleMedium,
                color = GupitWhite,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Scan your face to save tailored cuts.",
                style = MaterialTheme.typography.bodyMedium,
                color = GupitMutedText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = onStartScan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GupitWhite,
                    contentColor = GupitBlack
                )
            ) {
                Text(
                    text = "Start Face Scan",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun SavedHairstyleCard(
    saved: SavedHairstyle,
    isDeleting: Boolean,
    onDelete: () -> Unit,
    onCopyBarberNotes: (String, String, String) -> Unit
) {
    val details = saved.hairstyle
    val title = details?.name?.takeIf { it.isNotBlank() } ?: formatFallbackId(saved.hairstyleId)
    val localAlias = details?.localAlias.orEmpty()
    val taglishScript = details?.barberScriptTl.orEmpty()
    val englishBarberNotes = saved.barberNotes.ifBlank { details?.description.orEmpty() }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = GupitSurface,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairstyleReferenceBlueprint(
                imageUrl = details?.imageUrl,
                styleName = title
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = GupitWhite
                    )

                    if (localAlias.isNotBlank()) {
                        Text(
                            text = "Also known as: $localAlias",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GupitMutedText
                        )
                    }
                }

                if (details != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SavedPill(label = "Length: ${formatSavedTrait(details.length)}")
                        SavedPill(label = "Maintenance: ${formatSavedTrait(details.maintenance)}")
                    }
                }
            }

            if (details != null && details.description.isNotBlank()) {
                Text(
                    text = details.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GupitMutedText
                )
            }

            if (details != null && details.stylingTips.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "STYLING TIPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitMutedText
                    )
                    Text(
                        text = details.stylingTips,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GupitSoftWhite
                    )
                }
            }

            if (englishBarberNotes.isNotBlank() || taglishScript.isNotBlank()) {
                BarberNotesSection(
                    styleName = title,
                    localAlias = localAlias,
                    barberNotes = englishBarberNotes,
                    taglishScript = taglishScript,
                    onCopyNotes = onCopyBarberNotes
                )
            }

            OutlinedButton(
                onClick = onDelete,
                enabled = !isDeleting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GupitBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = GupitSurfaceElevated,
                    contentColor = GupitSoftWhite,
                    disabledContainerColor = GupitSurfaceVariant,
                    disabledContentColor = GupitMutedText
                )
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = GupitWhite,
                        trackColor = GupitBorder,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Removing...",
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = GupitIcons.Trash,
                        contentDescription = null,
                        tint = GupitSoftWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Delete",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedPill(label: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = GupitSurfaceVariant,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = GupitSoftWhite,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private fun formatSavedTrait(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "—"
    return trimmed.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase(Locale.US) else char.toString()
    }
}

private fun formatFallbackId(id: String): String =
    id.split('-', '_')
        .filter { it.isNotBlank() }
        .joinToString(" ") { formatSavedTrait(it) }
        .ifBlank { "Saved Style" }

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun SavedScreenPreview() {
    GUPITTheme {
        SavedScreen()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun SavedScreenPopulatedPreview() {
    GUPITTheme {
        SavedScreen(
            savedHairstyles = listOf(
                SavedHairstyle(
                    id = "row-1",
                    userId = "user-1",
                    hairstyleId = "textured-crop",
                    barberNotes = "Ask for a #1.5 mid taper fade with point-cut texture on top.",
                    createdAt = "2026-12-29T06:00:00Z",
                    hairstyle = HairstyleDetails(
                        id = "textured-crop",
                        name = "Textured French Crop",
                        localAlias = "French Crop / Textured Bangs",
                        barberScriptTl = "Boss, textured French crop: mid taper sa gilid, tapos 1.5 to 2 inches point-cut sa taas.",
                        length = "short",
                        maintenance = "low",
                        description = "Point-cut 1.5 to 2 inch top with natural forward texture.",
                        stylingTips = "Work a pea-sized amount of matte clay into towel-dried hair."
                    )
                )
            )
        )
    }
}
