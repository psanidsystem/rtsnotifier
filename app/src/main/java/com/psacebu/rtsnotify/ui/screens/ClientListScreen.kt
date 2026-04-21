package com.psacebu.rtsnotify.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.psacebu.rtsnotify.data.local.entity.CallStatus
import com.psacebu.rtsnotify.data.local.entity.ClientEntity
import com.psacebu.rtsnotify.data.local.entity.FinalStatus
import com.psacebu.rtsnotify.data.local.entity.SmsStatus
import com.psacebu.rtsnotify.ui.AppViewModel
import com.psacebu.rtsnotify.ui.CallerIdType
import com.psacebu.rtsnotify.ui.theme.PsaBlue
import com.psacebu.rtsnotify.ui.theme.PsaGreen
import com.psacebu.rtsnotify.ui.theme.PsaOrange
import com.psacebu.rtsnotify.ui.theme.PsaRed
import com.psacebu.rtsnotify.util.hasCallHistory
import com.psacebu.rtsnotify.util.hasSmsHistory
import com.psacebu.rtsnotify.util.isClaimedRecord
import com.psacebu.rtsnotify.util.messageTemplateSourceFor
import com.psacebu.rtsnotify.util.renderSmsTemplate
import com.psacebu.rtsnotify.util.sanitizePhoneNumber
import com.psacebu.rtsnotify.util.sendDirectSms
import com.psacebu.rtsnotify.util.SmsSendManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class BarangayGroup(
    val barangay: String,
    val clients: List<ClientEntity>,
    val totalClients: Int,
    val withNumbers: Int,
    val callReady: Int,
    val pendingCalls: Int,
    val followUps: Int,
    val smsReady: Int,
    val blocked: Int,
)

private data class CityGroup(
    val city: String,
    val clients: List<ClientEntity>,
    val barangays: List<BarangayGroup>,
    val totalClients: Int,
    val withNumbers: Int,
    val callReady: Int,
    val pendingCalls: Int,
    val followUps: Int,
    val smsReady: Int,
    val blocked: Int,
)

private data class BarangayDisplayGroup(
    val group: BarangayGroup,
    val visibleClients: List<ClientEntity>,
)

private data class CityDisplayGroup(
    val group: CityGroup,
    val visibleClients: List<ClientEntity>,
    val barangays: List<BarangayDisplayGroup>,
)

private data class PendingSmsAction(
    val clientId: Long,
    val phoneNumber: String,
    val message: String,
    val notes: String = "",
)

private data class ClientListData(
    val scopedClients: List<ClientEntity> = emptyList(),
    val visibleCityCount: Int = 0,
    val callReadyCount: Int = 0,
    val firstCallCount: Int = 0,
    val followUpReadyCount: Int = 0,
    val smsReadyCount: Int = 0,
    val noContactCount: Int = 0,
    val doneCount: Int = 0,
    val displayedGroups: List<CityDisplayGroup> = emptyList(),
)

private enum class TaskFilter(val label: String, val tint: Color) {
    ALL("All tasks", PsaBlue),
    FIRST_CALL("First call", PsaBlue),
    FOLLOW_UP("Follow-up", PsaOrange),
    SMS_NEXT("Send SMS", PsaGreen),
    BLOCKED("No Contact", PsaRed),
    DONE("Completed", Color(0xFF5E6B80)),
}

@Composable
fun ClientListScreen(
    viewModel: AppViewModel,
    onOpenClient: (Long) -> Unit,
    onOpenDialer: (Long) -> Unit,
) {
    val context = LocalContext.current
    val clients by viewModel.clients.collectAsStateWithLifecycle()
    val state by viewModel.clientListSettings.collectAsStateWithLifecycle()
    val sendingClientIds by SmsSendManager.sendingClientIds.collectAsStateWithLifecycle(initialValue = emptySet())
    val cityExpanded = remember { mutableStateMapOf<String, Boolean>() }
    val barangayExpanded = remember { mutableStateMapOf<String, Boolean>() }
    var selectedTaskFilter by remember { mutableStateOf(TaskFilter.ALL) }
    var pendingSmsAction by remember { mutableStateOf<PendingSmsAction?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val pendingAction = pendingSmsAction
        pendingSmsAction = null
        if (granted && pendingAction != null) {
            runCatching {
                sendDirectSms(
                    context = context,
                    clientId = pendingAction.clientId,
                    phoneNumber = pendingAction.phoneNumber,
                    message = pendingAction.message,
                    notes = pendingAction.notes,
                )
            }.onSuccess {
                Toast.makeText(context, "Sending message...", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Unit
            }
        } else if (!granted) {
            Toast.makeText(
                context,
                "SMS permission is required to send messages from the app.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val listData by produceState(
        initialValue = ClientListData(),
        clients,
        state.searchQuery,
        state.selectedCity,
        state.selectedBarangay,
        state.selectedCallStatus,
        state.activeCaller?.idType,
        selectedTaskFilter,
    ) {
        value = withContext(Dispatchers.Default) {
            buildClientListData(
                clients = clients,
                searchQuery = state.searchQuery,
                selectedCity = state.selectedCity,
                selectedBarangay = state.selectedBarangay,
                selectedCallStatus = state.selectedCallStatus,
                activeRecordType = state.activeCaller?.idType,
                selectedTaskFilter = selectedTaskFilter,
            )
        }
    }
    val scopedClients = listData.scopedClients
    val visibleCityCount = listData.visibleCityCount
    val callReadyCount = listData.callReadyCount
    val firstCallCount = listData.firstCallCount
    val followUpReadyCount = listData.followUpReadyCount
    val smsReadyCount = listData.smsReadyCount
    val blockedCount = listData.noContactCount
    val doneCount = listData.doneCount
    val displayedGroups = listData.displayedGroups

    fun sendSms(clientId: Long, phoneNumber: String, message: String) {
        val normalizedNumber = sanitizePhoneNumber(phoneNumber)
        if (normalizedNumber.isBlank()) {
            Toast.makeText(context, "No valid phone number found.", Toast.LENGTH_SHORT).show()
            return
        }
        if (message.isBlank()) {
            Toast.makeText(context, "Message body is empty.", Toast.LENGTH_SHORT).show()
            return
        }

        val action = PendingSmsAction(
            clientId = clientId,
            phoneNumber = normalizedNumber,
            message = message,
            notes = "",
        )

        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            runCatching {
                sendDirectSms(
                    context = context,
                    clientId = action.clientId,
                    phoneNumber = action.phoneNumber,
                    message = action.message,
                    notes = action.notes,
                )
            }.onSuccess {
                Toast.makeText(context, "Sending message...", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Unit
            }
        } else {
            pendingSmsAction = action
            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
    ) {
        item {
            Column(
                modifier = Modifier.padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SearchField(
                    value = state.searchQuery,
                    onValueChange = viewModel::updateSearchQuery,
                )
                ClientOverviewCard(
                    visibleClients = scopedClients.size,
                    cityCount = visibleCityCount,
                    callReadyCount = callReadyCount,
                    selectedTaskFilter = selectedTaskFilter,
                    onTaskFilterSelected = { selectedTaskFilter = it },
                    pendingFirstCalls = firstCallCount,
                    followUpReady = followUpReadyCount,
                    smsReadyCount = smsReadyCount,
                    blockedCount = blockedCount,
                    doneCount = doneCount,
                    activeCallerName = state.activeCaller?.name,
                    activeCallerDetail = state.activeCaller?.secondaryLine(),
                )
                SectionHeader(
                    title = selectedTaskFilter.sectionTitle(),
                    subtitle = if (scopedClients.isEmpty()) {
                        "No records"
                    } else if (displayedGroups.isEmpty()) {
                        "No results"
                    } else {
                        "${displayedGroups.size} ${if (displayedGroups.size == 1) "area" else "areas"}"
                    },
                )
            }
        }

        if (displayedGroups.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (scopedClients.isEmpty()) "No clients found" else "No matching clients",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (scopedClients.isEmpty()) {
                                "Try importing records or clearing the search."
                            } else {
                                "Try another filter or search keyword."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        displayedGroups.forEach { cityDisplay ->
            val cityGroup = cityDisplay.group
            val city = cityGroup.city
            item(key = "city_$city") {
                val expanded = cityExpanded[city] ?: false
                AccordionHeader(
                    title = city,
                    count = cityGroup.totalClients,
                    pendingCalls = cityGroup.pendingCalls,
                    followUps = cityGroup.followUps,
                    smsReady = cityGroup.smsReady,
                    blocked = cityGroup.blocked,
                    withNumbers = cityGroup.withNumbers,
                    callReady = cityGroup.callReady,
                    visibleCount = cityDisplay.visibleClients.size,
                    activeFilter = selectedTaskFilter,
                    expanded = expanded,
                    onClick = { cityExpanded[city] = !expanded },
                )
            }

            if (cityExpanded[city] == true) {
                cityDisplay.barangays.forEach { barangayDisplay ->
                    val barangayGroup = barangayDisplay.group
                    val barangay = barangayGroup.barangay
                    item(key = "brgy_${city}_$barangay") {
                        val key = "$city|$barangay"
                        val expanded = barangayExpanded[key] ?: false
                        BarangayHeader(
                            title = barangay,
                            count = barangayGroup.totalClients,
                            pendingCalls = barangayGroup.pendingCalls,
                            followUps = barangayGroup.followUps,
                            smsReady = barangayGroup.smsReady,
                            blocked = barangayGroup.blocked,
                            withNumbers = barangayGroup.withNumbers,
                            callReady = barangayGroup.callReady,
                            visibleCount = barangayDisplay.visibleClients.size,
                            activeFilter = selectedTaskFilter,
                            expanded = expanded,
                            onClick = { barangayExpanded[key] = !expanded },
                        )
                    }

                    if (barangayExpanded["$city|$barangay"] == true) {
                        items(barangayDisplay.visibleClients, key = { it.id }) { client ->
                            ClientRowCard(
                                client = client,
                                isSendingSms = client.id in sendingClientIds,
                                onCall = { onOpenDialer(client.id) },
                                onSms = {
                                    sendSms(
                                        clientId = client.id,
                                        phoneNumber = client.mobileNumber,
                                        message = renderSmsTemplate(
                                            template = messageTemplateSourceFor(
                                                client = client,
                                                callerProfile = state.activeCaller,
                                                rtsTemplate = state.defaultRtsMessageTemplate,
                                                replacementTemplate = state.defaultReplacementMessageTemplate,
                                            ),
                                            client = client,
                                            callerProfile = state.activeCaller,
                                        ),
                                    )
                                },
                                onOpenClient = { onOpenClient(client.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildClientListData(
    clients: List<ClientEntity>,
    searchQuery: String,
    selectedCity: String?,
    selectedBarangay: String?,
    selectedCallStatus: String?,
    activeRecordType: String?,
    selectedTaskFilter: TaskFilter,
): ClientListData {
    val normalizedSearch = searchQuery.trim()
    val scopedClients = clients
        .asSequence()
        .filter { client ->
            val matchesSearch = normalizedSearch.isBlank() ||
                client.fullName.contains(normalizedSearch, ignoreCase = true) ||
                client.trn.contains(normalizedSearch, ignoreCase = true) ||
                client.recordType.contains(normalizedSearch, ignoreCase = true) ||
                client.mobileNumber.contains(normalizedSearch, ignoreCase = true) ||
                client.cityMunicipality.contains(normalizedSearch, ignoreCase = true) ||
                client.barangay.contains(normalizedSearch, ignoreCase = true)

            val matchesCity = selectedCity == null || client.cityMunicipality == selectedCity
            val matchesBarangay = selectedBarangay == null || client.barangay == selectedBarangay
            val matchesStatus = selectedCallStatus == null || client.callStatus == selectedCallStatus
            val matchesRecordType = activeRecordType.isNullOrBlank() ||
                client.recordType.ifBlank { CallerIdType.RTS_NATIONAL_ID } == activeRecordType
            matchesSearch && matchesCity && matchesBarangay && matchesStatus && matchesRecordType
        }
        .sortedWith(
            compareBy<ClientEntity> { it.cityMunicipality.uppercase() }
                .thenBy { it.barangay.uppercase() }
                .thenBy { it.taskBucket().sortOrder() }
                .thenBy { it.taskStatusOrder() }
                .thenByDescending { it.lastCalledAt ?: 0L }
                .thenBy { it.fullName.uppercase() },
        )
        .toList()

    val groupedClients = scopedClients
        .groupBy { it.cityMunicipality }
        .map { (city, clientsInCity) ->
            CityGroup(
                city = city,
                clients = clientsInCity,
                barangays = clientsInCity
                    .groupBy { it.barangay }
                    .map { (barangay, clientsInBarangay) ->
                        BarangayGroup(
                            barangay = barangay,
                            clients = clientsInBarangay,
                            totalClients = clientsInBarangay.size,
                            withNumbers = clientsInBarangay.count { it.mobileNumber.isNotBlank() },
                            callReady = clientsInBarangay.phoneCallWorkCount(),
                            pendingCalls = clientsInBarangay.count { it.matchesTaskFilter(TaskFilter.FIRST_CALL) },
                            followUps = clientsInBarangay.count { it.matchesTaskFilter(TaskFilter.FOLLOW_UP) },
                            smsReady = clientsInBarangay.count { it.matchesTaskFilter(TaskFilter.SMS_NEXT) },
                            blocked = clientsInBarangay.count { it.matchesTaskFilter(TaskFilter.BLOCKED) },
                        )
                    }
                    .sortedWith(
                        compareByDescending<BarangayGroup> { it.callReady }
                            .thenByDescending { it.withNumbers }
                            .thenByDescending { it.totalClients }
                            .thenBy { it.barangay.uppercase() },
                    ),
                totalClients = clientsInCity.size,
                withNumbers = clientsInCity.count { it.mobileNumber.isNotBlank() },
                callReady = clientsInCity.phoneCallWorkCount(),
                pendingCalls = clientsInCity.count { it.matchesTaskFilter(TaskFilter.FIRST_CALL) },
                followUps = clientsInCity.count { it.matchesTaskFilter(TaskFilter.FOLLOW_UP) },
                smsReady = clientsInCity.count { it.matchesTaskFilter(TaskFilter.SMS_NEXT) },
                blocked = clientsInCity.count { it.matchesTaskFilter(TaskFilter.BLOCKED) },
            )
        }
        .sortedWith(
            compareByDescending<CityGroup> { it.callReady }
                .thenByDescending { it.withNumbers }
                .thenByDescending { it.totalClients }
                .thenBy { it.city.uppercase() },
        )

    val displayedGroups = groupedClients
        .mapNotNull { cityGroup ->
            val visibleBarangays = cityGroup.barangays.mapNotNull { barangayGroup ->
                val visibleClients = barangayGroup.clients.filterByTask(selectedTaskFilter)
                if (visibleClients.isEmpty()) {
                    null
                } else {
                    BarangayDisplayGroup(
                        group = barangayGroup,
                        visibleClients = visibleClients,
                    )
                }
            }
            if (visibleBarangays.isEmpty()) {
                null
            } else {
                CityDisplayGroup(
                    group = cityGroup,
                    visibleClients = visibleBarangays.flatMap { it.visibleClients },
                    barangays = visibleBarangays.sortedWith(
                        compareByDescending<BarangayDisplayGroup> { it.visibleClients.areaSortCount(selectedTaskFilter) }
                            .thenByDescending { it.group.callReady }
                            .thenByDescending { it.visibleClients.size }
                            .thenBy { it.group.barangay.uppercase() },
                    ),
                )
            }
        }
        .sortedWith(
            compareByDescending<CityDisplayGroup> { it.visibleClients.areaSortCount(selectedTaskFilter) }
                .thenByDescending { it.group.callReady }
                .thenByDescending { it.visibleClients.size }
                .thenBy { it.group.city.uppercase() },
        )

    return ClientListData(
        scopedClients = scopedClients,
        visibleCityCount = groupedClients.size,
        callReadyCount = scopedClients.phoneCallWorkCount(),
        firstCallCount = scopedClients.count { it.matchesTaskFilter(TaskFilter.FIRST_CALL) },
        followUpReadyCount = scopedClients.count { it.matchesTaskFilter(TaskFilter.FOLLOW_UP) },
        smsReadyCount = scopedClients.count { it.matchesTaskFilter(TaskFilter.SMS_NEXT) },
        noContactCount = scopedClients.count { it.matchesTaskFilter(TaskFilter.BLOCKED) },
        doneCount = scopedClients.count { it.matchesTaskFilter(TaskFilter.DONE) },
        displayedGroups = displayedGroups,
    )
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
            ),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (value.isBlank()) {
                            Text(
                                text = "Search name, TRN, or number",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            )
                        }
                        innerTextField()
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClientOverviewCard(
    visibleClients: Int,
    cityCount: Int,
    callReadyCount: Int,
    selectedTaskFilter: TaskFilter,
    onTaskFilterSelected: (TaskFilter) -> Unit,
    pendingFirstCalls: Int,
    followUpReady: Int,
    smsReadyCount: Int,
    blockedCount: Int,
    doneCount: Int,
    activeCallerName: String?,
    activeCallerDetail: String?,
) {
    val hasActiveCaller = !activeCallerName.isNullOrBlank()
    val callerName = activeCallerName?.ifBlank { "No active caller" } ?: "No active caller"
    val callerDetail = activeCallerDetail?.takeIf { it.isNotBlank() } ?: "Calling session"
    val sessionTint = if (hasActiveCaller) PsaGreen else MaterialTheme.colorScheme.onSurfaceVariant
    val accentBrush = Brush.linearGradient(
        colors = listOf(
            PsaBlue.copy(alpha = 0.14f),
            PsaGreen.copy(alpha = 0.07f),
            MaterialTheme.colorScheme.surface,
        ),
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(accentBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Calling session",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
                Surface(
                    color = sessionTint.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = if (hasActiveCaller) "Live" else "Idle",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = sessionTint,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CallerAvatar(name = callerName)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Assigned caller",
                        style = MaterialTheme.typography.labelMedium,
                        color = PsaBlue,
                    )
                    Text(
                        text = callerName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = callerDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProfileMetric(label = "To call", value = callReadyCount.toString(), tint = PsaBlue)
                ProfileMetric(label = "Areas", value = cityCount.toString(), tint = PsaGreen)
                ProfileMetric(label = "Visible", value = visibleClients.toString(), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Focus",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = selectedTaskFilter.shortLabel(),
                    style = MaterialTheme.typography.labelLarge,
                    color = selectedTaskFilter.tint,
                    fontWeight = FontWeight.Bold,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TaskFilterPill(
                    label = TaskFilter.ALL.shortLabel(),
                    value = visibleClients.toString(),
                    tint = TaskFilter.ALL.tint,
                    selected = selectedTaskFilter == TaskFilter.ALL,
                    onClick = { onTaskFilterSelected(TaskFilter.ALL) },
                )
                TaskFilterPill(
                    label = TaskFilter.FIRST_CALL.shortLabel(),
                    value = pendingFirstCalls.toString(),
                    tint = TaskFilter.FIRST_CALL.tint,
                    selected = selectedTaskFilter == TaskFilter.FIRST_CALL,
                    onClick = { onTaskFilterSelected(TaskFilter.FIRST_CALL) },
                )
                TaskFilterPill(
                    label = TaskFilter.FOLLOW_UP.shortLabel(),
                    value = followUpReady.toString(),
                    tint = TaskFilter.FOLLOW_UP.tint,
                    selected = selectedTaskFilter == TaskFilter.FOLLOW_UP,
                    onClick = { onTaskFilterSelected(TaskFilter.FOLLOW_UP) },
                )
                TaskFilterPill(
                    label = TaskFilter.SMS_NEXT.shortLabel(),
                    value = smsReadyCount.toString(),
                    tint = TaskFilter.SMS_NEXT.tint,
                    selected = selectedTaskFilter == TaskFilter.SMS_NEXT,
                    onClick = { onTaskFilterSelected(TaskFilter.SMS_NEXT) },
                )
                TaskFilterPill(
                    label = TaskFilter.BLOCKED.shortLabel(),
                    value = blockedCount.toString(),
                    tint = TaskFilter.BLOCKED.tint,
                    selected = selectedTaskFilter == TaskFilter.BLOCKED,
                    onClick = { onTaskFilterSelected(TaskFilter.BLOCKED) },
                )
                TaskFilterPill(
                    label = TaskFilter.DONE.shortLabel(),
                    value = doneCount.toString(),
                    tint = TaskFilter.DONE.tint,
                    selected = selectedTaskFilter == TaskFilter.DONE,
                    onClick = { onTaskFilterSelected(TaskFilter.DONE) },
                )
            }
        }
    }
}

@Composable
private fun CallerAvatar(name: String) {
    val initials = name
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "?" }
    Box(
        modifier = Modifier
            .size(54.dp)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(PsaBlue, PsaGreen.copy(alpha = 0.78f)),
                ),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
    }
}

@Composable
private fun ProfileMetric(label: String, value: String, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.10f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tint,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint.copy(alpha = 0.92f),
            )
        }
    }
}

@Composable
private fun TaskFilterPill(
    label: String,
    value: String,
    tint: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) tint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = tint,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) tint else tint.copy(alpha = 0.92f),
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AccordionHeader(
    title: String,
    count: Int,
    pendingCalls: Int,
    followUps: Int,
    smsReady: Int,
    blocked: Int,
    withNumbers: Int,
    callReady: Int,
    visibleCount: Int,
    activeFilter: TaskFilter,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val countTint = when {
        activeFilter != TaskFilter.ALL -> activeFilter.tint
        callReady > 0 -> PsaBlue
        withNumbers > 0 -> PsaGreen
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surface,
        label = "cityAreaColor",
    )
    val borderColor by animateColorAsState(
        targetValue = if (expanded) {
            countTint.copy(alpha = 0.62f)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
        },
        label = "cityAreaBorder",
    )
    val elevation by animateDpAsState(
        targetValue = if (expanded) 3.dp else 1.dp,
        label = "cityAreaElevation",
    )
    val areaBrush = Brush.linearGradient(
        colors = listOf(
            countTint.copy(alpha = if (expanded) 0.13f else 0.06f),
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.surface,
        ),
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .animateContentSize()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        tonalElevation = 1.dp,
        shadowElevation = elevation,
        border = BorderStroke(if (expanded) 1.5.dp else 0.5.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(areaBrush)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 42.dp)
                            .background(
                                color = if (expanded) {
                                    countTint
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                },
                                shape = MaterialTheme.shapes.small,
                            ),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (expanded) countTint else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$callReady ready | $withNumbers phones | $count total",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CountBadge(
                        text = if (activeFilter == TaskFilter.ALL) callReady.toString() else visibleCount.toString(),
                        tint = countTint,
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = countTint,
                    )
                }
            }
            WorkloadBar(
                progress = if (withNumbers == 0) 0f else callReady.toFloat() / withNumbers.toFloat(),
                tint = countTint,
            )
        }
    }
}

@Composable
private fun BarangayHeader(
    title: String,
    count: Int,
    pendingCalls: Int,
    followUps: Int,
    smsReady: Int,
    blocked: Int,
    withNumbers: Int,
    callReady: Int,
    visibleCount: Int,
    activeFilter: TaskFilter,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val countTint = when {
        activeFilter != TaskFilter.ALL -> activeFilter.tint
        callReady > 0 -> PsaBlue
        withNumbers > 0 -> PsaGreen
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val containerColor by animateColorAsState(
        targetValue = if (expanded) {
            countTint.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
        label = "barangayAreaColor",
    )
    val barangayBrush = Brush.linearGradient(
        colors = listOf(
            countTint.copy(alpha = if (expanded) 0.10f else 0.03f),
            containerColor,
        ),
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp)
            .padding(vertical = 3.dp)
            .animateContentSize()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        tonalElevation = if (expanded) 1.dp else 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(barangayBrush)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = countTint,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$callReady ready | $withNumbers phones",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                CountBadge(
                    text = if (activeFilter == TaskFilter.ALL) callReady.toString() else visibleCount.toString(),
                    tint = countTint,
                )
            }
            WorkloadBar(
                progress = if (withNumbers == 0) 0f else callReady.toFloat() / withNumbers.toFloat(),
                tint = countTint,
            )
        }
    }
}

private fun List<ClientEntity>.filterByTask(taskFilter: TaskFilter): List<ClientEntity> {
    return if (taskFilter == TaskFilter.ALL) this else this.filter { it.matchesTaskFilter(taskFilter) }
}

private fun List<ClientEntity>.phoneCallWorkCount(): Int {
    return count { it.hasPhoneCallWork() }
}

private fun List<ClientEntity>.areaSortCount(taskFilter: TaskFilter): Int {
    return if (
        taskFilter == TaskFilter.ALL ||
        taskFilter == TaskFilter.FIRST_CALL ||
        taskFilter == TaskFilter.FOLLOW_UP
    ) {
        phoneCallWorkCount()
    } else {
        size
    }
}

private fun ClientEntity.hasPhoneCallWork(): Boolean {
    if (mobileNumber.isBlank() || isClaimedRecord()) {
        return false
    }
    val bucket = taskBucket()
    return bucket == TaskFilter.FIRST_CALL || bucket == TaskFilter.FOLLOW_UP
}

private fun ClientEntity.matchesTaskFilter(filter: TaskFilter): Boolean {
    return filter == TaskFilter.ALL || taskBucket() == filter
}

private fun ClientEntity.taskBucket(): TaskFilter = when {
    isClaimedRecord() ||
        finalStatus == FinalStatus.RESOLVED -> TaskFilter.DONE
    mobileNumber.isBlank() ||
        callStatus == CallStatus.WRONG_NUMBER ||
        finalStatus == FinalStatus.INVALID_NUMBER -> TaskFilter.BLOCKED
    finalStatus == FinalStatus.INFORMED ||
        smsStatus == SmsStatus.SENT -> TaskFilter.DONE
    callStatus == CallStatus.ANSWERED && smsStatus != SmsStatus.SENT -> TaskFilter.SMS_NEXT
    mobileNumber.isNotBlank() && (
        callStatus == CallStatus.CALLBACK_LATER ||
            callStatus == CallStatus.NO_ANSWER ||
            callStatus == CallStatus.MISSED ||
            callStatus == CallStatus.DROPPED ||
            callStatus == CallStatus.UNREACHABLE ||
            finalStatus == FinalStatus.FOR_FOLLOW_UP ||
            smsStatus == SmsStatus.FOLLOW_UP ||
            hasCallHistory() ||
            hasSmsHistory()
        ) -> TaskFilter.FOLLOW_UP
    mobileNumber.isNotBlank() && callStatus == CallStatus.NOT_CALLED -> TaskFilter.FIRST_CALL
    else -> TaskFilter.DONE
}

private fun TaskFilter.sortOrder(): Int = when (this) {
    TaskFilter.ALL -> 0
    TaskFilter.FIRST_CALL -> 1
    TaskFilter.FOLLOW_UP -> 2
    TaskFilter.SMS_NEXT -> 3
    TaskFilter.BLOCKED -> 4
    TaskFilter.DONE -> 5
}

private fun ClientEntity.taskStatusOrder(): Int = when (callStatus) {
    CallStatus.CALLBACK_LATER -> 0
    CallStatus.ANSWERED -> 1
    CallStatus.NO_ANSWER -> 2
    CallStatus.MISSED -> 3
    CallStatus.DROPPED -> 4
    CallStatus.UNREACHABLE -> 5
    CallStatus.WRONG_NUMBER -> 6
    CallStatus.ALREADY_CLAIMED -> 7
    else -> 8
}

private fun TaskFilter.sectionTitle(): String = when (this) {
    TaskFilter.ALL -> "Calling Areas"
    TaskFilter.FIRST_CALL -> "First Call"
    TaskFilter.FOLLOW_UP -> "Follow-up"
    TaskFilter.SMS_NEXT -> "SMS"
    TaskFilter.BLOCKED -> "No Contact"
    TaskFilter.DONE -> "Completed"
}

private fun TaskFilter.shortLabel(): String = when (this) {
    TaskFilter.ALL -> "All"
    TaskFilter.FIRST_CALL -> "First"
    TaskFilter.FOLLOW_UP -> "Follow-up"
    TaskFilter.SMS_NEXT -> "SMS"
    TaskFilter.BLOCKED -> "No Contact"
    TaskFilter.DONE -> "Done"
}

@Composable
private fun TaskStagePill(taskFilter: TaskFilter) {
    Surface(
        color = taskFilter.tint.copy(alpha = 0.10f),
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = taskFilter.shortLabel(),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = taskFilter.tint,
        )
    }
}

@Composable
private fun ClientRowCard(
    client: ClientEntity,
    isSendingSms: Boolean,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onOpenClient: () -> Unit,
) {
    val canContact = client.mobileNumber.isNotBlank() && !client.isClaimedRecord()
    val taskBucket = client.taskBucket()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 36.dp)
            .padding(vertical = 3.dp)
            .clickable(onClick = onOpenClient),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = client.fullName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TaskStagePill(taskFilter = taskBucket)
                    Text(
                        text = when {
                            client.isClaimedRecord() -> "Claimed record"
                            client.mobileNumber.isBlank() -> "No contact number"
                            else -> client.mobileNumber
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactActionIcon(
                    icon = Icons.Outlined.Call,
                    tint = PsaGreen,
                    enabled = canContact,
                    onClick = onCall,
                )
                CompactActionIcon(
                    icon = Icons.Outlined.Send,
                    tint = PsaOrange,
                    enabled = canContact && !isSendingSms,
                    onClick = onSms,
                )
                CompactActionIcon(
                    icon = Icons.Outlined.ChevronRight,
                    tint = PsaBlue,
                    onClick = onOpenClient,
                )
            }
        }
    }
}

@Composable
private fun CompactActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        color = if (enabled) tint.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = CircleShape,
        modifier = Modifier
            .size(34.dp)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    }
}

@Composable
private fun WorkloadBar(progress: Float, tint: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                shape = MaterialTheme.shapes.small,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(6.dp)
                .background(
                    color = tint.copy(alpha = 0.82f),
                    shape = MaterialTheme.shapes.small,
                ),
        )
    }
}

@Composable
private fun CountBadge(text: String, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.10f),
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = tint,
        )
    }
}
