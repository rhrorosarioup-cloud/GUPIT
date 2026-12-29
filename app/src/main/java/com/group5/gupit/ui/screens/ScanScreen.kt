package com.group5.gupit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.group5.gupit.ui.theme.GUPITTheme
import com.group5.gupit.ui.theme.GupitBlack
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSoftWhite
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitWhite

/**
 * Placeholder face-scan screen with viewfinder canvas framing and capture feedback trigger.
 */
@Composable
fun ScanScreen(
    onCapturePlaceholder: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "FACE SCAN",
                style = MaterialTheme.typography.labelSmall,
                color = GupitMutedText
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Center your face",
                style = MaterialTheme.typography.headlineMedium,
                color = GupitWhite
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Align eyes and jawline inside the guide frame.",
                style = MaterialTheme.typography.bodyMedium,
                color = GupitMutedText
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(20.dp),
            color = GupitSurface,
            border = BorderStroke(1.dp, GupitBorder)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                ViewfinderOverlay(modifier = Modifier.fillMaxSize())

                Text(
                    text = "Camera preview placeholder",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GupitMutedText
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onCapturePlaceholder,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GupitWhite,
                contentColor = GupitBlack
            )
        ) {
            Text(
                text = "Capture",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun ViewfinderOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.padding(24.dp)) {
        val bracketLength = size.minDimension * 0.12f
        val strokeWidth = 2.dp.toPx()

        // Corner viewfinder brackets
        val corners = listOf(
            // Top-left
            Offset(0f, bracketLength) to Offset(0f, 0f),
            Offset(0f, 0f) to Offset(bracketLength, 0f),
            // Top-right
            Offset(size.width - bracketLength, 0f) to Offset(size.width, 0f),
            Offset(size.width, 0f) to Offset(size.width, bracketLength),
            // Bottom-right
            Offset(size.width, size.height - bracketLength) to Offset(size.width, size.height),
            Offset(size.width, size.height) to Offset(size.width - bracketLength, size.height),
            // Bottom-left
            Offset(bracketLength, size.height) to Offset(0f, size.height),
            Offset(0f, size.height) to Offset(0f, size.height - bracketLength)
        )

        corners.forEach { (start, end) ->
            drawLine(
                color = GupitSoftWhite.copy(alpha = 0.7f),
                start = start,
                end = end,
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }

        // Centered face oval guide
        val ovalWidth = (size.width * 0.56f).coerceAtMost(size.height * 0.48f)
        val ovalHeight = ovalWidth * 1.32f
        val ovalTopLeft = Offset(
            x = (size.width - ovalWidth) / 2f,
            y = (size.height - ovalHeight) / 2f
        )

        drawOval(
            color = GupitMutedText.copy(alpha = 0.45f),
            topLeft = ovalTopLeft,
            size = Size(ovalWidth, ovalHeight),
            style = Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
            )
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun ScanScreenPreview() {
    GUPITTheme {
        ScanScreen(onCapturePlaceholder = {})
    }
}
