package com.psacebu.rtsnotify.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.psacebu.rtsnotify.ui.AppViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportScreen(viewModel: AppViewModel) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var replaceAll by remember { mutableStateOf(false) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.previewImport(context, uri)
        }
    }

    LaunchedEffect(state.importError) {
        state.importError?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Import Client List", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Upload a CSV file, preview the records, then import the rows. Clients without contact numbers are still saved for monitoring.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(onClick = { openDocumentLauncher.launch(arrayOf("text/*", "text/csv", "application/csv")) }) {
                            Text("Choose CSV File")
                        }
                        Button(onClick = { viewModel.clearImportPreview() }) {
                            Text("Clear Preview")
                        }
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = replaceAll, onCheckedChange = { replaceAll = it })
                        Text(text = "Replace all existing clients on import")
                    }
                    Text(
                        text = "Accepted headers include both RTS National ID and Replacement NID files. Claimed rows are skipped automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Use one of the Drive CSV downloads below, preview the rows, then confirm import.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.isBusy) {
                        CircularProgressIndicator()
                    }
                }
            }
        }

        if (state.driveCsvFiles.isNotEmpty()) {
            item {
                Text(text = "Google Drive CSV downloads", style = MaterialTheme.typography.titleMedium)
            }

            items(state.driveCsvFiles) { file ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(text = file.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = file.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = { viewModel.previewDriveImport(file) }) {
                            Text("Download and Preview")
                        }
                    }
                }
            }
        }

        state.importPreview?.let { preview ->
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(text = "Preview Summary", style = MaterialTheme.typography.titleMedium)
                        Text("File: ${preview.fileName}")
                        Text("Total rows: ${preview.totalRows}")
                        Text("Valid rows: ${preview.validCount}")
                        Text("No number: ${preview.noNumberCount}")
                        Text("Claimed skipped: ${preview.claimedSkippedCount}")
                        Text("Invalid rows: ${preview.invalidCount}")
                        Text("Duplicate TRN: ${preview.duplicateCount}")
                        Button(onClick = { viewModel.confirmImport(replaceAll) }) {
                            Text("Confirm Import")
                        }
                    }
                }
            }

            item {
                Text(text = "Preview rows", style = MaterialTheme.typography.titleMedium)
            }

            items(preview.previewRows.take(15)) { row ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(text = row.fullName.ifBlank { "Unnamed record" }, style = MaterialTheme.typography.titleSmall)
                        Text(text = "Type: ${row.recordType}")
                        Text(text = "TRN: ${row.trn.ifBlank { "N/A" }}")
                        if (row.rtsNumber.isNotBlank()) {
                            Text(text = "RTS No.: ${row.rtsNumber}")
                        }
                        Text(text = "Mobile: ${row.mobileNumber.ifBlank { "N/A" }}")
                        if (row.sourceStatus.isNotBlank() || row.inAppStatus.isNotBlank()) {
                            Text(text = "Status: ${row.sourceStatus.ifBlank { "N/A" }} | App: ${row.inAppStatus.ifBlank { "Auto-mapped" }}")
                        }
                        if (row.dateClaimed.isNotBlank()) {
                            Text(text = "Date Claimed: ${row.dateClaimed}")
                        }
                        Text(text = "${row.cityMunicipality} - ${row.barangay}")
                        Text(
                            text = row.reason,
                            color = when {
                                row.reason.startsWith("Valid", ignoreCase = true) -> MaterialTheme.colorScheme.primary
                                row.reason.contains("Imported", ignoreCase = true) -> MaterialTheme.colorScheme.tertiary
                                row.reason.contains("Skipped", ignoreCase = true) -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.error
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        state.lastImportResult?.let { result ->
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(text = "Last Import Result", style = MaterialTheme.typography.titleMedium)
                        Text("Mode: ${if (result.replaceAll) "Replace All" else "Add / Update"}")
                        Text("Imported rows: ${result.importedRows}")
                        Text("Valid rows found: ${result.validRows}")
                        Text("Claimed rows skipped: ${result.claimedSkippedRows}")
                        Text("Invalid rows skipped: ${result.invalidRows}")
                    }
                }
            }
        }
    }
}
