package com.skocur.photos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.skocur.photos.processing.ProcessingProgress
import com.skocur.photos.processing.ProcessingSummary
import com.skocur.photos.processing.TakeoutProcessor
import com.skocur.photos.ui.components.DirectoryList
import com.skocur.photos.ui.components.LogPanel
import com.skocur.photos.ui.components.SummaryCard
import com.skocur.photos.ui.picker.pickDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.nio.file.Path
import java.nio.file.Paths
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.io.path.absolutePathString

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen() {
    val directories = remember { mutableStateListOf<Path>() }
    val logs = remember { mutableStateListOf<String>() }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(ProcessingProgress.Empty) }
    var summary by remember { mutableStateOf<ProcessingSummary?>(null) }
    val scope = rememberCoroutineScope()
    val outputRoot = remember { Paths.get("merged-output").toAbsolutePath().normalize() }
    val processor = remember(outputRoot) { TakeoutProcessor(outputRoot) }
    val logFormatter = remember { DateTimeFormatter.ofPattern("HH:mm:ss") }
    val runFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss") }
    val desktopSupported = remember { Desktop.isDesktopSupported() }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val controlsScroll = rememberScrollState()

        Column(
            modifier = Modifier
                .weight(2f)
                .fillMaxHeight()
                .verticalScroll(controlsScroll),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TopAppBar(title = { Text("Google Photos metadata merger") })

            Text("Selected takeout directories", style = MaterialTheme.typography.titleMedium)
            DirectoryList(
                directories = directories,
                canModify = !isProcessing,
                onRemove = { directories.remove(it) }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        pickDirectory()?.let { picked ->
                            if (picked !in directories) {
                                directories.add(picked)
                            }
                        }
                    },
                    enabled = !isProcessing
                ) {
                    Icon(Icons.Default.Folder, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add directory")
                }

                OutlinedButton(
                    onClick = { directories.clear() },
                    enabled = directories.isNotEmpty() && !isProcessing
                ) {
                    Text("Clear list")
                }
            }

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Output root", style = MaterialTheme.typography.titleSmall)
                Text(outputRoot.absolutePathString(), style = MaterialTheme.typography.bodyMedium)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Progress", style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "${progress.processed}/${progress.total} files processed | " +
                            "Merged: ${progress.merged}, Skipped: ${progress.skipped}, Failed: ${progress.failed}"
                )
                progress.currentJson?.let { current ->
                    Text("Current: ${current.fileName}", style = MaterialTheme.typography.bodySmall)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        summary = null
                        progress = ProcessingProgress.Empty
                        logs.add("")
                        logs.add("=== Run started at ${runFormatter.format(LocalDateTime.now())} ===")
                        scope.launch {
                            isProcessing = true
                            try {
                                val runSummary = processor.process(
                                    directories = directories.toList(),
                                    log = { message ->
                                        withContext(Dispatchers.Main) {
                                            logs.add(
                                                "[${
                                                    LocalTime.now().format(logFormatter)
                                                }] $message"
                                            )
                                        }
                                    },
                                    onProgress = { update ->
                                        withContext(Dispatchers.Main) { progress = update }
                                    }
                                )
                                withContext(Dispatchers.Main) {
                                    summary = runSummary
                                    logs.add(
                                        "=== Summary: processed ${runSummary.totalJson}, merged ${runSummary.merged}, skipped ${runSummary.skipped}, failed ${runSummary.failed} ==="
                                    )
                                    if (runSummary.failures.isNotEmpty()) {
                                        runSummary.failures.forEach { failure ->
                                            logs.add("FAILED ${failure.jsonFile.fileName}: ${failure.reason}")
                                        }
                                    }
                                }
                            } catch (ex: Exception) {
                                withContext(Dispatchers.Main) {
                                    logs.add("Error: ${ex.message}")
                                }
                            } finally {
                                withContext(Dispatchers.Main) {
                                    isProcessing = false
                                }
                            }
                        }
                    },
                    enabled = directories.isNotEmpty() && !isProcessing
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Processing...")
                    } else {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Merge metadata")
                    }
                }

                TextButton(onClick = { logs.clear() }, enabled = logs.isNotEmpty()) {
                    Text("Clear logs")
                }
            }

            summary?.let { result ->
                SummaryCard(
                    summary = result,
                    canOpenOutput = desktopSupported,
                    onOpenOutput = {
                        if (desktopSupported) {
                            runCatching { Desktop.getDesktop().open(result.outputRoot.toFile()) }
                        }
                    }
                )
            }
        }

        LogPanel(
            logs = logs,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}
