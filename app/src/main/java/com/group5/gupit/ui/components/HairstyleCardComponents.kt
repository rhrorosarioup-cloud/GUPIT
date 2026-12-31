package com.group5.gupit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.group5.gupit.ui.theme.GupitBlack
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSoftWhite
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitSurfaceVariant
import com.group5.gupit.ui.theme.GupitWhite

private val BlueprintCanvasColor = Color(0xFF0E0E0E)

/**
 * Renders a 4:3 hairstyle reference blueprint with a dark bottom scrim, optional rank/match
 * overlays, and a dark monochrome geometric placeholder whenever the image is null, loading,
 * or fails to load.
 */
@Composable
fun HairstyleReferenceBlueprint(
    imageUrl: String?,
    styleName: String,
    modifier: Modifier = Modifier,
    rankLabel: String? = null,
    matchLabel: String? = null
) {
    val shape = RoundedCornerShape(12.dp)
    val isInspectionMode = LocalInspectionMode.current
    val normalizedUrl = imageUrl?.trim()?.takeIf { it.isNotEmpty() }
    val hasBottomBadges = rankLabel != null || matchLabel != null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(shape)
            .background(BlueprintCanvasColor)
            .border(1.dp, GupitBorder, shape)
    ) {
        if (normalizedUrl == null || isInspectionMode) {
            HairstyleBlueprintPlaceholder(
                styleName = styleName,
                isLoading = false,
                hasBottomOverlay = hasBottomBadges
            )
        } else {
            val context = LocalContext.current
            val imageRequest = remember(context, normalizedUrl) {
                ImageRequest.Builder(context)
                    .data(normalizedUrl)
                    .crossfade(true)
                    .build()
            }
            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = "$styleName reference blueprint",
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    HairstyleBlueprintPlaceholder(
                        styleName = styleName,
                        isLoading = true,
                        hasBottomOverlay = hasBottomBadges
                    )
                },
                error = {
                    HairstyleBlueprintPlaceholder(
                        styleName = styleName,
                        isLoading = false,
                        hasBottomOverlay = hasBottomBadges
                    )
                }
            )
        }

        // Subtle dark bottom scrim gradient so overlaid rank/match pills stay crisp.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(if (hasBottomBadges) 0.46f else 0.24f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            GupitBlack.copy(alpha = if (hasBottomBadges) 0.36f else 0.12f),
                            GupitBlack.copy(alpha = if (hasBottomBadges) 0.88f else 0.38f)
                        )
                    )
                )
        )

        if (hasBottomBadges) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (rankLabel != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = GupitWhite
                    ) {
                        Text(
                            text = rankLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = GupitBlack,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (matchLabel != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = GupitBlack.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, GupitSoftWhite.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = matchLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = GupitWhite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HairstyleBlueprintPlaceholder(
    styleName: String,
    isLoading: Boolean,
    hasBottomOverlay: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BlueprintCanvasColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeThin = 1.dp.toPx()
            val strokeMedium = 1.25.dp.toPx()
            val lineMuted = GupitBorder.copy(alpha = 0.85f)
            val lineAccent = GupitMutedText.copy(alpha = 0.28f)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

            // Corner blueprint registration ticks
            val pad = 16.dp.toPx()
            val tick = 14.dp.toPx()
            val corners = listOf(
                Offset(pad, pad + tick) to Offset(pad, pad),
                Offset(pad, pad) to Offset(pad + tick, pad),
                Offset(size.width - pad - tick, pad) to Offset(size.width - pad, pad),
                Offset(size.width - pad, pad) to Offset(size.width - pad, pad + tick),
                Offset(pad, size.height - pad - tick) to Offset(pad, size.height - pad),
                Offset(pad, size.height - pad) to Offset(pad + tick, size.height - pad),
                Offset(size.width - pad - tick, size.height - pad) to Offset(size.width - pad, size.height - pad),
                Offset(size.width - pad, size.height - pad - tick) to Offset(size.width - pad, size.height - pad)
            )
            corners.forEach { (start, end) ->
                drawLine(
                    color = lineAccent,
                    start = start,
                    end = end,
                    strokeWidth = strokeMedium,
                    cap = StrokeCap.Round
                )
            }

            // Subtle vertical symmetry axis and horizontal hairline proportion rule
            val centerX = size.width / 2f
            val hairlineY = size.height * 0.34f
            drawLine(
                color = lineMuted,
                start = Offset(centerX, pad),
                end = Offset(centerX, size.height - pad),
                strokeWidth = strokeThin,
                pathEffect = dashEffect
            )
            drawLine(
                color = lineMuted,
                start = Offset(size.width * 0.18f, hairlineY),
                end = Offset(size.width * 0.82f, hairlineY),
                strokeWidth = strokeThin,
                pathEffect = dashEffect
            )

            // Geometric mannequin head & crown silhouette
            val headWidth = size.height * 0.44f
            val headHeight = headWidth * 1.18f
            val headLeft = centerX - headWidth / 2f
            val headTop = size.height * 0.17f

            drawOval(
                color = lineAccent,
                topLeft = Offset(headLeft, headTop),
                size = Size(headWidth, headHeight),
                style = Stroke(width = strokeMedium)
            )

            // Subtle crown hairline contour arc
            val crownInset = headWidth * 0.12f
            drawArc(
                color = GupitSoftWhite.copy(alpha = 0.22f),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(headLeft - crownInset * 0.5f, headTop - crownInset * 0.45f),
                size = Size(headWidth + crownInset, headHeight * 0.52f),
                style = Stroke(width = strokeMedium, cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = if (hasBottomOverlay) 24.dp else 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = GupitSoftWhite,
                    trackColor = GupitBorder,
                    strokeWidth = 1.5.dp
                )
            }
            Text(
                text = if (isLoading) "LOADING BLUEPRINT" else "STYLE BLUEPRINT",
                style = MaterialTheme.typography.labelSmall,
                color = GupitMutedText,
                textAlign = TextAlign.Center
            )
            Text(
                text = styleName,
                style = MaterialTheme.typography.titleMedium,
                color = GupitSoftWhite,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Language options for the barber script segmented toggle inside [BarberNotesSection].
 */
enum class BarberScriptLanguage(val label: String) {
    TAGLISH("Taglish"),
    ENGLISH("English")
}

/**
 * Monochrome Barber Notes box with a Taglish / English segmented toggle and a one-tap
 * "Copy Notes" button that copies the style name, local alias, and currently selected script.
 */
@Composable
fun BarberNotesSection(
    styleName: String,
    barberNotes: String,
    onCopyNotes: (styleName: String, localAlias: String, barberNotes: String) -> Unit,
    modifier: Modifier = Modifier,
    localAlias: String = "",
    taglishScript: String = ""
) {
    var selectedLanguage by rememberSaveable(styleName) {
        mutableStateOf(BarberScriptLanguage.TAGLISH)
    }

    val normalizedTaglish = taglishScript.trim()
    val normalizedEnglish = barberNotes.trim()
    val displayedNotes = when (selectedLanguage) {
        BarberScriptLanguage.TAGLISH -> normalizedTaglish.ifBlank { normalizedEnglish }
        BarberScriptLanguage.ENGLISH -> normalizedEnglish.ifBlank { normalizedTaglish }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = GupitSurfaceVariant,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BARBER NOTES",
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitSoftWhite
                )

                Surface(
                    onClick = { onCopyNotes(styleName, localAlias, displayedNotes) },
                    shape = RoundedCornerShape(8.dp),
                    color = GupitSurface,
                    border = BorderStroke(1.dp, GupitBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = GupitIcons.Copy,
                            contentDescription = "Copy barber notes for $styleName",
                            tint = GupitWhite,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Copy Notes",
                            style = MaterialTheme.typography.labelMedium,
                            color = GupitWhite
                        )
                    }
                }
            }

            BarberScriptSegmentedToggle(
                selectedLanguage = selectedLanguage,
                onSelectLanguage = { selectedLanguage = it }
            )

            Text(
                text = displayedNotes,
                style = MaterialTheme.typography.bodyMedium,
                color = GupitWhite
            )
        }
    }
}

@Composable
private fun BarberScriptSegmentedToggle(
    selectedLanguage: BarberScriptLanguage,
    onSelectLanguage: (BarberScriptLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = GupitBlack,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BarberScriptLanguage.entries.forEach { language ->
                val isSelected = selectedLanguage == language
                Surface(
                    onClick = { onSelectLanguage(language) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(7.dp),
                    color = if (isSelected) GupitWhite else Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = language.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) GupitBlack else GupitMutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
