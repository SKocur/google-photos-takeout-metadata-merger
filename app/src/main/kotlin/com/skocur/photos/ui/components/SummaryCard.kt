package com.skocur.photos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.skocur.photos.processing.ProcessingSummary
import kotlin.io.path.absolutePathString

@Composable
fun SummaryCard(
    summary: ProcessingSummary,
    canOpenOutput: Boolean,
    onOpenOutput: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        border = CardDefaults.outlinedCardBorder(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Last run", style = MaterialTheme.typography.titleMedium)
            Text("Total metadata files: ${summary.totalJson}")
            Text("Merged: ${summary.merged}")
            Text("Skipped: ${summary.skipped}")
            Text("Failed: ${summary.failed}")
            Text("Duplicated copies: ${summary.duplicates}")
            Text(
                summary.outputRoot.toAbsolutePath().absolutePathString(),
                style = MaterialTheme.typography.bodySmall
            )
            if (summary.failures.isNotEmpty()) {
                Text("Failures", style = MaterialTheme.typography.titleSmall)
                summary.failures.forEach { failure ->
                    Text(
                        "${failure.jsonFile.fileName}: ${failure.reason}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (canOpenOutput) {
                TextButton(onClick = onOpenOutput) {
                    Text("Open output folder")
                }
            }
        }
    }
}
