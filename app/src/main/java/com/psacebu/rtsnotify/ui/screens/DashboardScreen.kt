package com.psacebu.rtsnotify.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.PhoneMissed
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.psacebu.rtsnotify.data.local.entity.CallStatus
import com.psacebu.rtsnotify.data.local.entity.ClientEntity
import com.psacebu.rtsnotify.data.local.entity.ClientRecordType
import com.psacebu.rtsnotify.data.local.entity.FinalStatus
import com.psacebu.rtsnotify.data.local.entity.SmsStatus
import com.psacebu.rtsnotify.ui.AppChromeState
import com.psacebu.rtsnotify.ui.CallerProfile
import com.psacebu.rtsnotify.ui.components.AgencyBrandPanel
import com.psacebu.rtsnotify.ui.components.CallerDetailsDialog
import com.psacebu.rtsnotify.ui.components.SummaryCard
import com.psacebu.rtsnotify.ui.theme.PsaBlue
import com.psacebu.rtsnotify.ui.theme.PsaBlueDeep
import com.psacebu.rtsnotify.ui.theme.PsaGreen
import com.psacebu.rtsnotify.ui.theme.PsaGreenDark
import com.psacebu.rtsnotify.ui.theme.PsaOrange
import com.psacebu.rtsnotify.ui.theme.PsaRed
import com.psacebu.rtsnotify.ui.theme.PsaTeal
import com.psacebu.rtsnotify.util.hasCallHistory
import com.psacebu.rtsnotify.util.hasSmsHistory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun DashboardScreen(
    clientsState: State<List<ClientEntity>>,
    chromeState: State<AppChromeState>,
    onStartCalling: (CallerProfile) -> Unit,
) {
    val allClients by clientsState
    val chrome by chromeState
    var showCallerDialog by rememberSaveable { mutableStateOf(false) }
    var selectedRecordType by rememberSaveable {
        mutableStateOf(chrome.activeCaller?.idType ?: ClientRecordType.RTS_NATIONAL_ID)
    }
    val dashboardData by produceState(
        initialValue = DashboardData(),
        allClients,
        selectedRecordType,
    ) {
        value = withContext(Dispatchers.Default) {
            buildDashboardData(
                allClients = allClients,
                selectedRecordType = selectedRecordType,
            )
        }
    }
    val rtsCount = dashboardData.rtsCount
    val replacementCount = dashboardData.replacementCount
    val totalRecords = dashboardData.totalRecords
    val totalWithNumbers = dashboardData.totalWithNumbers
    val notYetCalled = dashboardData.notYetCalled
    val smsSent = dashboardData.smsSent
    val noAnswer = dashboardData.noAnswer
    val wrongNumber = dashboardData.wrongNumber
    val followUps = dashboardData.followUps
    val completed = dashboardData.completed
    val topAreas = dashboardData.topAreas

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            HeroCard(
                recordType = selectedRecordType,
                total = totalRecords,
                withNumbers = totalWithNumbers,
                notYetCalled = notYetCalled,
            )
        }

        item {
            RecordTypeToggle(
                selectedRecordType = selectedRecordType,
                rtsCount = rtsCount,
                replacementCount = replacementCount,
                onSelect = { selectedRecordType = it },
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryCard(
                    title = "Total Records",
                    value = totalRecords.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaBlue,
                    contentColor = Color.White,
                    icon = Icons.Outlined.Campaign,
                )
                SummaryCard(
                    title = "With Numbers",
                    value = totalWithNumbers.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaGreen,
                    contentColor = Color.White,
                    icon = Icons.Outlined.Call,
                )
                SummaryCard(
                    title = "SMS Sent",
                    value = smsSent.toString(),
                    modifier = Modifier.weight(1f),
                    containerColor = PsaOrange,
                    contentColor = Color.White,
                    icon = Icons.Outlined.Sms,
                )
            }
        }

        item {
            SectionHeading(
                title = "Today at a glance",
                subtitle = "Keep the team focused on the records that still need action.",
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MiniStatusCard(
                        title = "No Answer",
                        value = noAnswer.toString(),
                        accent = PsaRed,
                        icon = Icons.Outlined.PhoneMissed,
                        modifier = Modifier.weight(1f),
                    )
                    MiniStatusCard(
                        title = "Wrong Number",
                        value = wrongNumber.toString(),
                        accent = PsaRed,
                        icon = Icons.Outlined.ReportProblem,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MiniStatusCard(
                        title = "Follow-up Ready",
                        value = followUps.toString(),
                        accent = PsaOrange,
                        icon = Icons.Outlined.Sms,
                        modifier = Modifier.weight(1f),
                    )
                    MiniStatusCard(
                        title = "Completed",
                        value = completed.toString(),
                        accent = PsaTeal,
                        icon = Icons.Outlined.CheckCircle,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            PrimaryActionCard(
                pendingCalls = notYetCalled,
                withNumbers = totalWithNumbers,
                callerProfile = chrome.activeCaller,
                onStartCallingClick = { showCallerDialog = true },
            )
        }

        item {
            SectionHeading(
                title = "Top Priority Areas",
                subtitle = if (topAreas.isEmpty()) {
                    "No ${selectedRecordType.lowercase()} records yet. Open the Import tab to load the CSV file."
                } else {
                    "Cities with the highest remaining contactable call volume."
                },
            )
        }

        items(topAreas) { row ->
            PriorityAreaCard(row = row)
        }
    }

    if (showCallerDialog) {
        CallerDetailsDialog(
            initialProfile = chrome.activeCaller?.copy(idType = selectedRecordType)
                ?: CallerProfile(idType = selectedRecordType),
            onDismissRequest = { showCallerDialog = false },
            onConfirm = { callerProfile ->
                showCallerDialog = false
                onStartCalling(callerProfile)
            },
        )
    }
}

private data class DashboardData(
    val rtsCount: Int = 0,
    val replacementCount: Int = 0,
    val totalRecords: Int = 0,
    val totalWithNumbers: Int = 0,
    val notYetCalled: Int = 0,
    val smsSent: Int = 0,
    val noAnswer: Int = 0,
    val wrongNumber: Int = 0,
    val followUps: Int = 0,
    val completed: Int = 0,
    val topAreas: List<DashboardAreaRow> = emptyList(),
)

private data class DashboardAreaRow(
    val city: String,
    val total: Int,
    val withNumbers: Int,
    val pendingCalls: Int,
    val smsSent: Int,
    val completed: Int,
)

private fun buildDashboardData(
    allClients: List<ClientEntity>,
    selectedRecordType: String,
): DashboardData {
    val rtsCount = allClients.count { client ->
        client.recordType.ifBlank { ClientRecordType.RTS_NATIONAL_ID } == ClientRecordType.RTS_NATIONAL_ID
    }
    val replacementCount = allClients.count { client ->
        client.recordType.ifBlank { ClientRecordType.RTS_NATIONAL_ID } == ClientRecordType.REPLACEMENT_NID
    }
    val clients = allClients.filter { client ->
        client.recordType.ifBlank { ClientRecordType.RTS_NATIONAL_ID } == selectedRecordType
    }
    val contactableClients = clients.filter { client -> client.mobileNumber.isNotBlank() }
    val completedMatcher: (ClientEntity) -> Boolean = { client ->
        client.finalStatus == FinalStatus.RESOLVED ||
            (client.callStatus == CallStatus.ANSWERED && client.smsStatus == SmsStatus.SENT)
    }
    val topAreas = clients
        .groupBy { client -> client.cityMunicipality }
        .map { (city, records) ->
            val contactableRecords = records.filter { client -> client.mobileNumber.isNotBlank() }
            DashboardAreaRow(
                city = city,
                total = records.size,
                withNumbers = contactableRecords.size,
                pendingCalls = contactableRecords.count { client -> client.callStatus == CallStatus.NOT_CALLED },
                smsSent = records.count { client -> client.smsStatus == SmsStatus.SENT },
                completed = records.count(completedMatcher),
            )
        }
        .sortedByDescending { row -> row.pendingCalls }
        .take(5)

    return DashboardData(
        rtsCount = rtsCount,
        replacementCount = replacementCount,
        totalRecords = clients.size,
        totalWithNumbers = contactableClients.size,
        notYetCalled = contactableClients.count { client -> client.callStatus == CallStatus.NOT_CALLED },
        smsSent = clients.count { client -> client.smsStatus == SmsStatus.SENT },
        noAnswer = contactableClients.count { client ->
            client.callStatus == CallStatus.NO_ANSWER || client.callStatus == CallStatus.MISSED
        },
        wrongNumber = contactableClients.count { client -> client.callStatus == CallStatus.WRONG_NUMBER },
        followUps = contactableClients.count { client -> client.hasCallHistory() || client.hasSmsHistory() },
        completed = clients.count(completedMatcher),
        topAreas = topAreas,
    )
}

@Composable
private fun HeroCard(
    recordType: String,
    total: Int,
    withNumbers: Int,
    notYetCalled: Int,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(PsaBlue, PsaBlueDeep),
                    ),
                )
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AgencyBrandPanel(
                        modifier = Modifier.widthIn(max = 184.dp),
                        compact = true,
                        containerColor = Color.White.copy(alpha = 0.96f),
                    )
                }
                Text(
                    text = "PSA Cebu Provincial Statistical Office",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.9f),
                )
                Text(
                    text = "$recordType Notification",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
                Text(
                    text = "Monitor calls, send SMS updates, and keep barangay follow-ups moving from one place.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.86f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HeroPill(label = "Total records", value = total.toString())
                    HeroPill(label = "With numbers", value = withNumbers.toString())
                    HeroPill(label = "Queue", value = notYetCalled.toString())
                }
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Box(modifier = Modifier.padding(8.dp)) {
                                Icon(
                                    imageVector = Icons.Outlined.Call,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Phone-first queue",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                            )
                            Text(
                                text = "Clients with contact numbers stay prioritized for faster action.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.84f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordTypeToggle(
    selectedRecordType: String,
    rtsCount: Int,
    replacementCount: Int,
    onSelect: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RecordTypeOption(
                label = "RTS",
                count = rtsCount,
                selected = selectedRecordType == ClientRecordType.RTS_NATIONAL_ID,
                tint = PsaBlue,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(ClientRecordType.RTS_NATIONAL_ID) },
            )
            RecordTypeOption(
                label = "Replacement",
                count = replacementCount,
                selected = selectedRecordType == ClientRecordType.REPLACEMENT_NID,
                tint = PsaGreen,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(ClientRecordType.REPLACEMENT_NID) },
            )
        }
    }
}

@Composable
private fun RecordTypeOption(
    label: String,
    count: Int,
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .height(62.dp)
            .clickable(onClick = onClick),
        color = if (selected) tint.copy(alpha = 0.12f) else Color.Transparent,
        shape = MaterialTheme.shapes.small,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) tint else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun HeroPill(label: String, value: String) {
    Surface(
        color = Color.White.copy(alpha = 0.12f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.78f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PrimaryActionCard(
    pendingCalls: Int,
    withNumbers: Int,
    callerProfile: CallerProfile?,
    onStartCallingClick: () -> Unit,
) {
    Button(
        onClick = onStartCallingClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = PsaBlue),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Box(modifier = Modifier.padding(10.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Start Calling",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Text(
                        text = if (withNumbers == 0) {
                            "Open the queue and prepare your first batch."
                        } else {
                            "$pendingCalls pending first calls across $withNumbers contactable records"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f),
                    )
                    if (callerProfile != null) {
                        Text(
                            text = if (callerProfile.secondaryLine().isBlank()) {
                                "Caller: ${callerProfile.name}"
                            } else {
                                "Caller: ${callerProfile.name} | ${callerProfile.secondaryLine()}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.82f),
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.Outlined.ArrowForward,
                contentDescription = null,
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun MiniStatusCard(
    title: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = accent.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Box(modifier = Modifier.padding(8.dp)) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Needs review",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun PriorityAreaCard(row: DashboardAreaRow) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = row.city,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${row.withNumbers} contactable out of ${row.total} total records",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MetricBadge(label = "SMS", value = row.smsSent.toString(), tint = PsaOrange)
                    MetricBadge(label = "Done", value = row.completed.toString(), tint = PsaTeal)
                }
            }
            ProgressStrip(
                completed = row.completed,
                total = row.withNumbers.coerceAtLeast(1),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${row.pendingCalls} still need first call",
                    style = MaterialTheme.typography.labelLarge,
                    color = PsaBlue,
                )
                MetricBadge(label = "Queue", value = row.pendingCalls.toString(), tint = PsaBlue)
            }
        }
    }
}

@Composable
private fun MetricBadge(label: String, value: String, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.12f),
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = "$label $value",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = tint,
        )
    }
}

@Composable
private fun ProgressStrip(completed: Int, total: Int) {
    val ratio = if (total == 0) 0f else completed.toFloat() / total.toFloat()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(ratio.coerceIn(0f, 1f))
                .height(8.dp)
                .background(
                    color = PsaGreenDark,
                    shape = MaterialTheme.shapes.small,
                ),
        )
    }
}
