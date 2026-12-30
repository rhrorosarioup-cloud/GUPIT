package com.group5.gupit.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitSurfaceElevated
import com.group5.gupit.ui.theme.GupitSurfaceVariant
import com.group5.gupit.ui.theme.GupitWhite
import kotlinx.coroutines.delay

private data class AnalysisStepCopy(
    val badge: String,
    val title: String,
    val subtitle: String
)

private val AnalysisSteps = listOf(
    AnalysisStepCopy(
        badge = "01 / 02",
        title = "Analyzing features...",
        subtitle = "Mapping face proportions, hairline, and hair texture"
    ),
    AnalysisStepCopy(
        badge = "02 / 02",
        title = "Matching styles...",
        subtitle = "Ranking tailored cuts and barber notes for your profile"
    )
)

/**
 * Refined monochrome progress and skeleton card displayed during gupit-analyze requests.
 */
@Composable
fun AnalysisProgressCard(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    var stepIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        delay(2200L)
        stepIndex = 1
    }

    val currentStep = AnalysisSteps[stepIndex]
    val infiniteTransition = rememberInfiniteTransition(label = "analysisProgressTransition")
    val sweepProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "progressSweep"
    )
    val pulseFraction by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonPulse"
    )
    val skeletonTone = lerp(GupitSurfaceVariant, GupitSurfaceElevated, pulseFraction)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = GupitSurface,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = if (compact) 16.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GUPIT ANALYSIS",
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText
                )
                AnimatedContent(
                    targetState = currentStep.badge,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    },
                    label = "analysisStepBadge"
                ) { badge ->
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitWhite
                    )
                }
            }

            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 5 }) togetherWith
                        (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 5 }) using
                        SizeTransform(clip = false)
                },
                label = "analysisStepCopy"
            ) { step ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = GupitWhite
                    )
                    Text(
                        text = step.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GupitMutedText
                    )
                }
            }

            MonochromeSweepTrack(progress = sweepProgress)

            HorizontalDivider(thickness = 1.dp, color = GupitBorder)

            if (compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkeletonBlock(
                        color = skeletonTone,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(10.dp)
                    )
                    SkeletonBlock(
                        color = skeletonTone,
                        modifier = Modifier
                            .weight(0.8f)
                            .height(10.dp)
                    )
                    SkeletonBlock(
                        color = skeletonTone,
                        modifier = Modifier
                            .weight(0.6f)
                            .height(10.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SkeletonBlock(
                            color = skeletonTone,
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp),
                            cornerRadius = 8
                        )
                        SkeletonBlock(
                            color = skeletonTone,
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp),
                            cornerRadius = 8
                        )
                    }
                    SkeletonBlock(
                        color = skeletonTone,
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(12.dp)
                    )
                    SkeletonBlock(
                        color = skeletonTone,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .height(10.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SkeletonBlock(
                            color = skeletonTone,
                            modifier = Modifier
                                .width(64.dp)
                                .height(20.dp),
                            cornerRadius = 999
                        )
                        SkeletonBlock(
                            color = skeletonTone,
                            modifier = Modifier
                                .width(84.dp)
                                .height(20.dp),
                            cornerRadius = 999
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MonochromeSweepTrack(progress: Float) {
    val trackShape = RoundedCornerShape(999.dp)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .clip(trackShape)
            .background(GupitBorder)
    ) {
        val indicatorWidth = maxWidth * 0.38f
        val travelDistance = maxWidth + indicatorWidth
        val offsetX = (travelDistance * progress) - indicatorWidth

        Box(
            modifier = Modifier
                .offset(x = offsetX)
                .width(indicatorWidth)
                .fillMaxHeight()
                .clip(trackShape)
                .background(GupitWhite)
        )
    }
}

@Composable
private fun SkeletonBlock(
    color: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 6
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(color)
    )
}
