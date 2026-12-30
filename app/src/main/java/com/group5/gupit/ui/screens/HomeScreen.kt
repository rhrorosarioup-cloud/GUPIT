package com.group5.gupit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.group5.gupit.ui.theme.GUPITTheme
import com.group5.gupit.ui.theme.GupitBlack
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitSurfaceVariant
import com.group5.gupit.ui.theme.GupitWhite

/**
 * Landing screen presenting the GUPIT wordmark, minimalist framing, and scan CTA.
 */
@Composable
fun HomeScreen(
    onStartScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 32.dp, end = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "FACE-FIRST HAIRCUT STUDIO",
                style = MaterialTheme.typography.labelSmall,
                color = GupitMutedText
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "GUPIT",
                style = MaterialTheme.typography.displaySmall,
                color = GupitWhite
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(1.5.dp)
                    .background(GupitWhite)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Structured haircut recommendations shaped around your natural proportions.",
                style = MaterialTheme.typography.bodyLarge,
                color = GupitMutedText
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = GupitSurface,
            border = BorderStroke(1.dp, GupitBorder)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HOW IT WORKS",
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitMutedText
                    )
                    Text(
                        text = "3 STEPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitMutedText
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = GupitBorder)

                WorkflowStepRow(
                    step = "01",
                    title = "Frame your face",
                    detail = "Align in neutral lighting for clean proportion analysis."
                )
                HorizontalDivider(thickness = 1.dp, color = GupitBorder)
                WorkflowStepRow(
                    step = "02",
                    title = "Match silhouettes",
                    detail = "Review tailored cuts balanced for jawline and crown."
                )
                HorizontalDivider(thickness = 1.dp, color = GupitBorder)
                WorkflowStepRow(
                    step = "03",
                    title = "Save references",
                    detail = "Keep your favorite styles and barber notes ready."
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onStartScan,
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
                    text = "Start Face Scan",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Text(
                text = "Front camera · On-device face check",
                style = MaterialTheme.typography.labelMedium,
                color = GupitMutedText,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun WorkflowStepRow(
    step: String,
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
private fun HomeScreenPreview() {
    GUPITTheme {
        HomeScreen(onStartScan = {})
    }
}
