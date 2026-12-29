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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.group5.gupit.data.AnalyzeResponse
import com.group5.gupit.data.FaceAnalysis
import com.group5.gupit.data.HairstyleRecommendation
import com.group5.gupit.ui.components.GupitIcons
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
import kotlin.math.roundToInt

/**
 * Displays extracted face/hair traits and ranked hairstyle recommendations with save actions.
 */
@Composable
fun ResultsScreen(
    analyzeResponse: AnalyzeResponse?,
    savedHairstyleIds: Set<String> = emptySet(),
    savingHairstyleIds: Set<String> = emptySet(),
    onBack: () -> Unit = {},
    onNewScan: () -> Unit = {},
    onSaveHairstyle: (HairstyleRecommendation) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        ResultsHeader(
            onBack = onBack,
            onNewScan = onNewScan
        )

        Spacer(modifier = Modifier.height(18.dp))

        if (analyzeResponse == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                EmptyResultsCard(onNewScan = onNewScan)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "analysis_summary") {
                    FaceAnalysisSummaryCard(analysis = analyzeResponse.analysis)
                }

                item(key = "recommendations_header") {
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        Text(
                            text = "TOP RECOMMENDATIONS",
                            style = MaterialTheme.typography.labelSmall,
                            color = GupitMutedText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tailored cuts for your proportions",
                            style = MaterialTheme.typography.titleMedium,
                            color = GupitWhite
                        )
                    }
                }

                itemsIndexed(
                    items = analyzeResponse.recommendations,
                    key = { index, item -> "${item.id}_$index" }
                ) { index, recommendation ->
                    RecommendationCard(
                        rank = index + 1,
                        recommendation = recommendation,
                        isSaved = savedHairstyleIds.contains(recommendation.id),
                        isSaving = savingHairstyleIds.contains(recommendation.id),
                        onSave = { onSaveHairstyle(recommendation) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultsHeader(
    onBack: () -> Unit,
    onNewScan: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = GupitSurface,
                border = BorderStroke(1.dp, GupitBorder)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = GupitIcons.Back,
                        contentDescription = "Back",
                        tint = GupitWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column {
                Text(
                    text = "ANALYSIS",
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText
                )
                Text(
                    text = "Style Results",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GupitWhite
                )
            }
        }

        OutlinedButton(
            onClick = onNewScan,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, GupitBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = GupitSurface,
                contentColor = GupitWhite
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = "New Scan",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun FaceAnalysisSummaryCard(analysis: FaceAnalysis) {
    val confidencePercent = (analysis.confidence * 100.0).roundToInt().coerceIn(0, 100)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = GupitSurface,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FACE & HAIR PROFILE",
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = GupitSurfaceElevated,
                    border = BorderStroke(1.dp, GupitBorder)
                ) {
                    Text(
                        text = "$confidencePercent% confidence",
                        style = MaterialTheme.typography.labelMedium,
                        color = GupitSoftWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = GupitBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TraitTile(
                    label = "FACE SHAPE",
                    value = formatTraitLabel(analysis.faceShape),
                    modifier = Modifier.weight(1f)
                )
                TraitTile(
                    label = "HAIR TYPE",
                    value = formatTraitLabel(analysis.hairType),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TraitTile(
                    label = "HAIR DENSITY",
                    value = formatTraitLabel(analysis.hairDensity),
                    modifier = Modifier.weight(1f)
                )
                TraitTile(
                    label = "FOREHEAD",
                    value = formatTraitLabel(analysis.foreheadHeight),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TraitTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = GupitSurfaceVariant,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = GupitMutedText
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = GupitWhite
            )
        }
    }
}

@Composable
private fun RecommendationCard(
    rank: Int,
    recommendation: HairstyleRecommendation,
    isSaved: Boolean,
    isSaving: Boolean,
    onSave: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = GupitSurface,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = GupitWhite
                ) {
                    Text(
                        text = "#0$rank",
                        style = MaterialTheme.typography.labelMedium,
                        color = GupitBlack,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = GupitSurfaceElevated,
                    border = BorderStroke(1.dp, GupitBorder)
                ) {
                    Text(
                        text = "${recommendation.matchScore}% match",
                        style = MaterialTheme.typography.labelMedium,
                        color = GupitWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = recommendation.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = GupitWhite
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StyleChip(label = "Length: ${formatTraitLabel(recommendation.length)}")
                    StyleChip(label = "Maintenance: ${formatTraitLabel(recommendation.maintenance)}")
                }
            }

            if (recommendation.whyItFits.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "WHY IT FITS",
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitMutedText
                    )
                    Text(
                        text = recommendation.whyItFits,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GupitSoftWhite
                    )
                }
            }

            if (recommendation.description.isNotBlank()) {
                Text(
                    text = recommendation.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GupitMutedText
                )
            }

            if (recommendation.stylingTips.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "STYLING TIPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitMutedText
                    )
                    Text(
                        text = recommendation.stylingTips,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GupitSoftWhite
                    )
                }
            }

            if (recommendation.barberNotes.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = GupitSurfaceVariant,
                    border = BorderStroke(1.dp, GupitBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "BARBER NOTES",
                            style = MaterialTheme.typography.labelSmall,
                            color = GupitSoftWhite
                        )
                        Text(
                            text = recommendation.barberNotes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = GupitWhite
                        )
                    }
                }
            }

            if (isSaved) {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GupitSoftWhite.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        disabledContainerColor = GupitSurfaceVariant,
                        disabledContentColor = GupitWhite
                    )
                ) {
                    Icon(
                        imageVector = GupitIcons.Check,
                        contentDescription = null,
                        tint = GupitWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Saved",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                Button(
                    onClick = onSave,
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GupitWhite,
                        contentColor = GupitBlack,
                        disabledContainerColor = GupitSurfaceElevated,
                        disabledContentColor = GupitMutedText
                    )
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = GupitWhite,
                            trackColor = GupitBorder,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Saving...",
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Text(
                            text = "Save Style",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleChip(label: String) {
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

@Composable
private fun EmptyResultsCard(onNewScan: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = GupitSurface,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "No analysis loaded",
                style = MaterialTheme.typography.titleMedium,
                color = GupitWhite,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Capture a front-facing photo to generate personalized haircut recommendations.",
                style = MaterialTheme.typography.bodyMedium,
                color = GupitMutedText,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onNewScan,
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

private fun formatTraitLabel(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "—"
    return trimmed.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase(Locale.US) else char.toString()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun ResultsScreenPreview() {
    GUPITTheme {
        ResultsScreen(
            analyzeResponse = AnalyzeResponse(
                analysis = FaceAnalysis(
                    faceShape = "oval",
                    hairType = "wavy",
                    hairDensity = "medium",
                    foreheadHeight = "average",
                    confidence = 0.91
                ),
                recommendations = listOf(
                    HairstyleRecommendation(
                        id = "textured-crop",
                        name = "Textured French Crop",
                        length = "short",
                        maintenance = "low",
                        description = "Point-cut 1.5 to 2 inch top with natural forward texture and a clean tapered perimeter.",
                        stylingTips = "Work a pea-sized amount of matte clay into towel-dried hair and finger-style forward.",
                        matchScore = 94,
                        whyItFits = "Balances your oval proportions and highlights natural wave movement.",
                        barberNotes = "Ask for a #1.5 to #0.5 mid taper fade with 1.5 inches point-cut on top."
                    ),
                    HairstyleRecommendation(
                        id = "classic-side-part",
                        name = "Tapered Side Part",
                        length = "medium",
                        maintenance = "medium",
                        description = "Structured crown length paired with clean scissor-over-comb sides.",
                        stylingTips = "Blow-dry along your natural part and finish with light matte paste.",
                        matchScore = 88,
                        whyItFits = "Frames the upper forehead cleanly without elongating your silhouette.",
                        barberNotes = "Keep 2.5 inches on top, soft natural part, and a #2 low taper around the ears."
                    )
                )
            ),
            savedHairstyleIds = setOf("classic-side-part")
        )
    }
}
