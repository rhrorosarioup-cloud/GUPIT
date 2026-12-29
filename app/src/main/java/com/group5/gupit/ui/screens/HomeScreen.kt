package com.group5.gupit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "FACE-FIRST HAIRCUT STUDIO",
                style = MaterialTheme.typography.labelSmall,
                color = GupitMutedText
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "GUPIT",
                style = MaterialTheme.typography.displaySmall,
                color = GupitWhite
            )
            Spacer(modifier = Modifier.height(10.dp))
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
                Text(
                    text = "HOW IT WORKS",
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText
                )
                HorizontalDivider(thickness = 1.dp, color = GupitBorder)
                WorkflowStepRow(
                    step = "01",
                    title = "Frame your face",
                    detail = "Align in neutral lighting for clean proportion analysis."
                )
                WorkflowStepRow(
                    step = "02",
                    title = "Match silhouettes",
                    detail = "Review tailored cuts balanced for jawline and crown."
                )
                WorkflowStepRow(
                    step = "03",
                    title = "Save references",
                    detail = "Keep your favorite styles ready for your next visit."
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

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
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = step,
            style = MaterialTheme.typography.labelMedium,
            color = GupitMutedText,
            modifier = Modifier.padding(top = 2.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = GupitSoftWhite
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
