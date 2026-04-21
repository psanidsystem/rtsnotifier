package com.psacebu.rtsnotify.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.psacebu.rtsnotify.BuildConfig
import com.psacebu.rtsnotify.data.local.entity.ActionLogEntity
import com.psacebu.rtsnotify.data.local.entity.CallStatus
import com.psacebu.rtsnotify.data.local.entity.ClientEntity
import com.psacebu.rtsnotify.data.local.entity.SmsStatus
import com.psacebu.rtsnotify.ui.AppViewModel
import com.psacebu.rtsnotify.ui.components.SummaryCard
import com.psacebu.rtsnotify.ui.theme.PsaBlue
import com.psacebu.rtsnotify.ui.theme.PsaGreen
import com.psacebu.rtsnotify.ui.theme.PsaOrange
import com.psacebu.rtsnotify.ui.theme.PsaRed
import com.psacebu.rtsnotify.util.buildGoogleSheetReportPayload
import com.psacebu.rtsnotify.util.hasCallHistory
import com.psacebu.rtsnotify.util.hasSmsHistory
import com.psacebu.rtsnotify.util.syncGoogleSheetReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReportingScreen(viewModel: AppViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val clients by viewModel.clients.collectAsStateWithLifecycle()
    val actionLogs by viewModel.actionLogs.collectAsStateWithLifecycle()
    val reportData by produceState(
        initialValue = ReportingData(),
        clients,
        actionLogs,
    ) {
        value = withContext(Dispatchers.Default) {
            buildReportingData(
                clients = clients,
                actionLogs = actionLogs,
            )
        }
    }
    var isSyncing by remember { mutableStateOf(false) }
    val reportableClients = reportData.reportableClients
    val totalCalled = reportData.totalCalled
    val answered = reportData.answered
    val wrongNumber = reportData.wrongNumber
    val smsSent = reportData.smsSent
    val followUpCalls = reportData.followUpCalls
    val followUpMessages = reportData.followUpMessages
    val perCity = reportData.perCity

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Reports & Monitoring", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Quick view of first contact progress and follow-up workload by city. Clients with no recorded activity are skipped.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Google Sheets sync",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${reportableClients.size} clients with activity are ready. Rows are generated only from call and SMS activity logs.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                isSyncing = true
                                try {
                                    val payload = withContext(Dispatchers.Default) {
                                        buildGoogleSheetReportPayload(
                                            clients = clients,
                                            actionLogs = actionLogs,
                                            syncToken = BuildConfig.GOOGLE_SHEET_SYNC_TOKEN,
                                        )
                                    }

                                    when {
                                        payload.activityRows.isEmpty() -> {
                                            Toast.makeText(
                                                context,
                                                "No activity found. Nothing to sync yet.",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }

                                        BuildConfig.GOOGLE_SHEET_WEB_APP_URL.isBlank() -> {
                                            Toast.makeText(
                                                context,
                                                "Google Sheet web app URL is not configured.",
                                                Toast.LENGTH_LONG,
                                            ).show()
                                        }

                                        else -> {
                                            runCatching {
                                                syncGoogleSheetReport(
                                                    endpointUrl = BuildConfig.GOOGLE_SHEET_WEB_APP_URL,
                                                    payload = payload,
                                                )
                                            }.onSuccess { result ->
                                                Toast.makeText(
                                                    context,
                                                    "Synced ${result.activityRows} activity rows to Google Sheets.",
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                            }.onFailure { throwable ->
                                                Toast.makeText(
                                                    context,
                                                    throwable.message ?: "Google Sheet sync failed.",
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                            }
                                        }
                                    }
                                } finally {
                                    isSyncing = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isSyncing,
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = if (isSyncing) "Syncing..." else "Sync Activity Report",
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryCard(
                    title = "Total Called",
                    value = totalCalled.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaBlue,
                    contentColor = Color.White,
                )
                SummaryCard(
                    title = "Answered",
                    value = answered.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaGreen,
                    contentColor = Color.White,
                )
                SummaryCard(
                    title = "Wrong Number",
                    value = wrongNumber.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaOrange,
                    contentColor = Color.White,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryCard(
                    title = "SMS Sent",
                    value = smsSent.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaBlue.copy(alpha = 0.92f),
                    contentColor = Color.White,
                )
                SummaryCard(
                    title = "Call Follow-ups",
                    value = followUpCalls.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaGreen.copy(alpha = 0.92f),
                    contentColor = Color.White,
                )
                SummaryCard(
                    title = "SMS Follow-ups",
                    value = followUpMessages.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaOrange.copy(alpha = 0.92f),
                    contentColor = Color.White,
                )
            }
        }

        if (perCity.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "No reportable activity yet. Start a call, update a call status, or send an SMS to generate report rows.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(perCity) { row ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(row.city, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Pending ${row.pending}",
                                color = if (row.pending > 0) PsaRed else PsaGreen,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Text(
                            text = "Activity clients ${row.total} | Called ${row.called} | Answered ${row.answered} | SMS ${row.smsSent}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Follow-up calls ${row.followUpCalls} | Follow-up messages ${row.followUpMessages}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        LinearProgressIndicator(
                            progress = if (row.total == 0) 0f else row.called.toFloat() / row.total.toFloat(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

private data class ReportingData(
    val reportableClients: List<ClientEntity> = emptyList(),
    val totalCalled: Int = 0,
    val answered: Int = 0,
    val wrongNumber: Int = 0,
    val smsSent: Int = 0,
    val followUpCalls: Int = 0,
    val followUpMessages: Int = 0,
    val perCity: List<CityFollowUpReportRow> = emptyList(),
)

private data class CityFollowUpReportRow(
    val city: String,
    val total: Int,
    val called: Int,
    val answered: Int,
    val smsSent: Int,
    val followUpCalls: Int,
    val followUpMessages: Int,
    val pending: Int,
)

private fun buildReportingData(
    clients: List<ClientEntity>,
    actionLogs: List<ActionLogEntity>,
): ReportingData {
    val reportableClientIds = actionLogs.map { log -> log.clientId }.toHashSet()
    val reportableClients = clients.filter { client -> client.id in reportableClientIds }
    val perCity = reportableClients
        .groupBy { client -> client.cityMunicipality }
        .map { (city, items) ->
            CityFollowUpReportRow(
                city = city,
                total = items.size,
                called = items.count { client -> client.callStatus != CallStatus.NOT_CALLED || client.callAttempts > 0 },
                answered = items.count { client -> client.callStatus == CallStatus.ANSWERED },
                smsSent = items.count { client -> client.smsStatus == SmsStatus.SENT },
                followUpCalls = items.count { client -> client.isCallFollowUpReady() },
                followUpMessages = items.count { client -> client.isSmsFollowUpReady() },
                pending = items.count { client ->
                    client.callStatus == CallStatus.NOT_CALLED || client.smsStatus == SmsStatus.NOT_SENT
                },
            )
        }
        .sortedByDescending { row -> row.pending }

    return ReportingData(
        reportableClients = reportableClients,
        totalCalled = reportableClients.count { client ->
            client.callStatus != CallStatus.NOT_CALLED || client.callAttempts > 0
        },
        answered = reportableClients.count { client -> client.callStatus == CallStatus.ANSWERED },
        wrongNumber = reportableClients.count { client -> client.callStatus == CallStatus.WRONG_NUMBER },
        smsSent = reportableClients.count { client -> client.smsStatus == SmsStatus.SENT },
        followUpCalls = reportableClients.count { client -> client.isCallFollowUpReady() },
        followUpMessages = reportableClients.count { client -> client.isSmsFollowUpReady() },
        perCity = perCity,
    )
}

private fun ClientEntity.isCallFollowUpReady(): Boolean {
    return mobileNumber.isNotBlank() && hasCallHistory()
}

private fun ClientEntity.isSmsFollowUpReady(): Boolean {
    return mobileNumber.isNotBlank() && hasSmsHistory()
}
