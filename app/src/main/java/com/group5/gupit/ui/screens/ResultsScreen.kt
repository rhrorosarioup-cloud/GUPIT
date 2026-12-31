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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.group5.gupit.data.AnalyzeResponse
import com.group5.gupit.data.FaceAnalysis
import com.group5.gupit.data.HairstyleRecommendation
import com.group5.gupit.data.ProfileTrait
import com.group5.gupit.ui.components.AnalysisProgressCard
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
import kotlin.math.roundToInt

/**
 * Displays extracted face/hair traits and ranked hairstyle recommendations with save actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    analyzeResponse: AnalyzeResponse?,
    isProfileAdjusted: Boolean = false,
    isUpdatingRecommendations: Boolean = false,
    savedHairstyleIds: Set<String> = emptySet(),
    savingHairstyleIds: Set<String> = emptySet(),
    onBack: () -> Unit = {},
    onNewScan: () -> Unit = {},
    onProfileTraitSelected: (ProfileTrait, String) -> Unit = { _, _ -> },
    onSaveHairstyle: (HairstyleRecommendation) -> Unit = {},
    onCopyBarberNotes: (String, String, String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    // Keep the last non-null result rendered during pop transitions after shared state is cleared.
    var displayedResponse by remember { mutableStateOf(analyzeResponse) }
    if (analyzeResponse != null) {
        displayedResponse = analyzeResponse
    }

    var editingTrait by remember { mutableStateOf<ProfileTrait?>(null) }
    if (isUpdatingRecommendations && editingTrait != null) {
        editingTrait = null
    }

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

        val activeResponse = displayedResponse
        if (activeResponse == null) {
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
                    FaceAnalysisSummaryCard(
                        analysis = activeResponse.analysis,
                        isProfileAdjusted = isProfileAdjusted,
                        isEditingEnabled = !isUpdatingRecommendations,
                        onEditTrait = { trait -> editingTrait = trait }
                    )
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

                if (isUpdatingRecommendations) {
                    item(key = "recommendations_updating") {
                        RecommendationsUpdatingBanner()
                    }
                }

                itemsIndexed(
                    items = activeResponse.recommendations,
                    key = { index, item -> "${item.id}_$index" }
                ) { index, recommendation ->
                    RecommendationCard(
                        rank = index + 1,
                        recommendation = recommendation,
                        isSaved = savedHairstyleIds.contains(recommendation.id),
                        isSaving = savingHairstyleIds.contains(recommendation.id),
                        saveEnabled = !isUpdatingRecommendations,
                        onSave = { onSaveHairstyle(recommendation) },
                        onCopyBarberNotes = onCopyBarberNotes,
                        modifier = Modifier.alpha(if (isUpdatingRecommendations) 0.45f else 1f)
                    )
                }
            }

            val activeTrait = editingTrait
            if (activeTrait != null) {
                val currentValue = when (activeTrait) {
                    ProfileTrait.FACE_SHAPE -> activeResponse.analysis.faceShape
                    ProfileTrait.HAIR_TYPE -> activeResponse.analysis.hairType
                    ProfileTrait.HAIR_DENSITY -> activeResponse.analysis.hairDensity
                    ProfileTrait.FOREHEAD -> activeResponse.analysis.foreheadHeight
                }
                ProfileTraitPickerSheet(
                    trait = activeTrait,
                    currentValue = currentValue,
                    onDismiss = { editingTrait = null },
                    onSelectOption = { selected ->
                        editingTrait = null
                        if (!selected.equals(currentValue.trim(), ignoreCase = true)) {
                            onProfileTraitSelected(activeTrait, selected)
                        }
                    }
                )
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
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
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
                    color = GupitWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
private fun FaceAnalysisSummaryCard(
    analysis: FaceAnalysis,
    isProfileAdjusted: Boolean,
    isEditingEnabled: Boolean,
    onEditTrait: (ProfileTrait) -> Unit
) {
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
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isProfileAdjusted) GupitSoftWhite.copy(alpha = 0.45f) else GupitBorder
                    )
                ) {
                    Text(
                        text = if (isProfileAdjusted) "Adjusted" else "$confidencePercent% confidence",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isProfileAdjusted) GupitWhite else GupitSoftWhite,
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
                    label = ProfileTrait.FACE_SHAPE.label,
                    value = formatTraitLabel(analysis.faceShape),
                    enabled = isEditingEnabled,
                    onClick = { onEditTrait(ProfileTrait.FACE_SHAPE) },
                    modifier = Modifier.weight(1f)
                )
                TraitTile(
                    label = ProfileTrait.HAIR_TYPE.label,
                    value = formatTraitLabel(analysis.hairType),
                    enabled = isEditingEnabled,
                    onClick = { onEditTrait(ProfileTrait.HAIR_TYPE) },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TraitTile(
                    label = ProfileTrait.HAIR_DENSITY.label,
                    value = formatTraitLabel(analysis.hairDensity),
                    enabled = isEditingEnabled,
                    onClick = { onEditTrait(ProfileTrait.HAIR_DENSITY) },
                    modifier = Modifier.weight(1f)
                )
                TraitTile(
                    label = ProfileTrait.FOREHEAD.label,
                    value = formatTraitLabel(analysis.foreheadHeight),
                    enabled = isEditingEnabled,
                    onClick = { onEditTrait(ProfileTrait.FOREHEAD) },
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
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = GupitSurfaceVariant,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = GupitIcons.Edit,
                    contentDescription = "Edit $label",
                    tint = GupitMutedText.copy(alpha = if (enabled) 0.85f else 0.4f),
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = GupitWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecommendationsUpdatingBanner() {
    AnalysisProgressCard(compact = true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileTraitPickerSheet(
    trait: ProfileTrait,
    currentValue: String,
    onDismiss: () -> Unit,
    onSelectOption: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GupitSurface,
        contentColor = GupitWhite,
        scrimColor = GupitBlack.copy(alpha = 0.72f),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = GupitBorder)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "EDIT PROFILE",
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText
                )
                Text(
                    text = trait.sheetTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = GupitWhite
                )
                Text(
                    text = "Select an option to refresh your Top 3 recommendations.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GupitMutedText
                )
            }

            HorizontalDivider(thickness = 1.dp, color = GupitBorder)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                trait.options.forEach { option ->
                    val isSelected = currentValue.trim().equals(option, ignoreCase = true)
                    Surface(
                        onClick = { onSelectOption(option) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) GupitSurfaceElevated else GupitSurfaceVariant,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) GupitWhite else GupitBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatTraitLabel(option),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) GupitWhite else GupitSoftWhite
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = GupitIcons.Check,
                                    contentDescription = "Selected",
                                    tint = GupitWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    rank: Int,
    recommendation: HairstyleRecommendation,
    isSaved: Boolean,
    isSaving: Boolean,
    saveEnabled: Boolean,
    onSave: () -> Unit,
    onCopyBarberNotes: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = GupitSurface,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HairstyleReferenceBlueprint(
                imageUrl = recommendation.imageUrl,
                styleName = recommendation.name,
                rankLabel = "#0$rank",
                matchLabel = "${recommendation.matchScore}% match"
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = recommendation.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = GupitWhite
                    )

                    if (recommendation.localAlias.isNotBlank()) {
                        Text(
                            text = "Also known as: ${recommendation.localAlias}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GupitMutedText
                        )
                    }
                }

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

            val englishBarberNotes = recommendation.barberNotes.ifBlank { recommendation.description }
            if (englishBarberNotes.isNotBlank() || recommendation.barberScriptTl.isNotBlank()) {
                BarberNotesSection(
                    styleName = recommendation.name,
                    localAlias = recommendation.localAlias,
                    barberNotes = englishBarberNotes,
                    taglishScript = recommendation.barberScriptTl,
                    onCopyNotes = onCopyBarberNotes
                )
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
                    enabled = saveEnabled && !isSaving,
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
                        localAlias = "French Crop / Textured Bangs",
                        barberScriptTl = "Boss, textured French crop: mid taper sa gilid, tapos 1.5 to 2 inches point-cut sa taas.",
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
                        localAlias = "Hati sa Gilid / Executive Cut",
                        barberScriptTl = "Boss, classic side-part taper: #2 taper lang sa gilid, tapos 2.5 inches sa taas.",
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
