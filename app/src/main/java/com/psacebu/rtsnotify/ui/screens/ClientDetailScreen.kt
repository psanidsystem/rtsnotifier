package com.psacebu.rtsnotify.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.BorderStroke
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PersonPinCircle
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.psacebu.rtsnotify.data.local.entity.SmsStatus
import com.psacebu.rtsnotify.ui.AppViewModel
import com.psacebu.rtsnotify.ui.CallerProfile
import com.psacebu.rtsnotify.ui.theme.PsaBlue
import com.psacebu.rtsnotify.ui.theme.PsaGreen
import com.psacebu.rtsnotify.ui.theme.PsaOrange
import com.psacebu.rtsnotify.ui.theme.PsaRed
import com.psacebu.rtsnotify.util.callActionLabel
import com.psacebu.rtsnotify.util.renderSmsTemplate
import com.psacebu.rtsnotify.util.renderPersonnelSignature
import com.psacebu.rtsnotify.util.hasCallHistory
import com.psacebu.rtsnotify.util.hasSmsHistory
import com.psacebu.rtsnotify.util.isClaimedRecord
import com.psacebu.rtsnotify.util.messageTemplateIdTypeFor
import com.psacebu.rtsnotify.util.messageTemplateSourceFor
import com.psacebu.rtsnotify.util.sanitizePhoneNumber
import com.psacebu.rtsnotify.util.sendDirectSms
import com.psacebu.rtsnotify.util.SmsSendManager
import com.psacebu.rtsnotify.util.STANDARD_SMS_TEMPLATE_LABEL
import com.psacebu.rtsnotify.util.smsActionLabel
import com.psacebu.rtsnotify.util.templateSourceFromRenderedMessage
import com.psacebu.rtsnotify.util.formatTimestamp

private data class PendingSmsRequest(
    val clientId: Long,
    val phoneNumber: String,
    val message: String,
    val notes: String,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ClientDetailScreen(
    viewModel: AppViewModel,
    clientId: Long,
    onOpenDialer: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val communicationState by viewModel.communicationState.collectAsStateWithLifecycle()
    val sendingClientIds by SmsSendManager.sendingClientIds.collectAsStateWithLifecycle(initialValue = emptySet())
    val client by viewModel.clientFlow(clientId).collectAsStateWithLifecycle(initialValue = null)
    val logs by viewModel.clientLogsFlow(clientId).collectAsStateWithLifecycle(initialValue = emptyList())

    var callStatus by rememberSaveable { mutableStateOf(CallStatus.NOT_CALLED) }
    var smsStatus by rememberSaveable { mutableStateOf(SmsStatus.NOT_SENT) }
    var notes by rememberSaveable { mutableStateOf("") }
    var messageBody by rememberSaveable { mutableStateOf("") }
    var templateExpanded by remember { mutableStateOf(false) }
    var selectedTemplate by rememberSaveable { mutableStateOf(STANDARD_SMS_TEMPLATE_LABEL) }
    var pendingSmsRequest by remember { mutableStateOf<PendingSmsRequest?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val pendingSms = pendingSmsRequest
        pendingSmsRequest = null
        if (granted && pendingSms != null) {
            runCatching {
                sendDirectSms(
                    context = context,
                    clientId = pendingSms.clientId,
                    phoneNumber = pendingSms.phoneNumber,
                    message = pendingSms.message,
                    notes = pendingSms.notes,
                )
            }.onSuccess {
                client?.let { currentClient ->
                    viewModel.updateDefaultMessageTemplate(
                        idType = messageTemplateIdTypeFor(currentClient, communicationState.activeCaller),
                        value = templateSourceFromRenderedMessage(
                            message = pendingSms.message,
                            client = currentClient,
                            callerProfile = communicationState.activeCaller,
                        ),
                    )
                }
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

    LaunchedEffect(client, communicationState, selectedTemplate) {
        client?.let {
            callStatus = it.callStatus
            smsStatus = it.smsStatus
            notes = it.notes
            messageBody = buildTemplate(
                template = selectedTemplate,
                client = it,
                rtsTemplate = communicationState.defaultRtsMessageTemplate,
                replacementTemplate = communicationState.defaultReplacementMessageTemplate,
                callerProfile = communicationState.activeCaller,
            )
        }
    }

    if (client == null) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
            Text("Client not found.")
            Button(onClick = onBack) { Text("Back") }
        }
        return
    }

    val currentClient = client!!
    val hasContactNumber = currentClient.mobileNumber.isNotBlank()
    val isClaimed = currentClient.isClaimedRecord()
    val isSendingSms = currentClient.id in sendingClientIds
    val callActionLabel = currentClient.callActionLabel()
    val smsActionLabel = currentClient.smsActionLabel()
    val isCallFollowUp = currentClient.hasCallHistory()
    val isSmsFollowUp = currentClient.hasSmsHistory()
    val hasPendingChanges = callStatus != currentClient.callStatus ||
        smsStatus != currentClient.smsStatus ||
        notes != currentClient.notes
    val canMarkSmsAsSent = !isClaimed &&
        !isSendingSms &&
        smsStatus != SmsStatus.SENT &&
        currentClient.smsStatus != SmsStatus.SENT

    BackHandler(onBack = onBack)

    fun sendClientSms(message: String) {
        val normalizedNumber = sanitizePhoneNumber(currentClient.mobileNumber)
        if (normalizedNumber.isBlank()) {
            Toast.makeText(context, "No valid phone number found.", Toast.LENGTH_SHORT).show()
            return
        }
        if (message.isBlank()) {
            Toast.makeText(context, "Message body is empty.", Toast.LENGTH_SHORT).show()
            return
        }

        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            runCatching {
                sendDirectSms(
                    context = context,
                    clientId = clientId,
                    phoneNumber = normalizedNumber,
                    message = message,
                    notes = notes,
                )
            }.onSuccess {
                viewModel.updateDefaultMessageTemplate(
                    idType = messageTemplateIdTypeFor(currentClient, communicationState.activeCaller),
                    value = templateSourceFromRenderedMessage(
                        message = message,
                        client = currentClient,
                        callerProfile = communicationState.activeCaller,
                    ),
                )
                Toast.makeText(context, "Sending message...", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Unit
            }
        } else {
            pendingSmsRequest = PendingSmsRequest(
                clientId = currentClient.id,
                phoneNumber = normalizedNumber,
                message = message,
                notes = notes,
            )
            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Client Details",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Update outcome, SMS, and notes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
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
                        .background(profileCardBrush())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClientAvatar(currentClient.fullName)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                currentClient.fullName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "TRN: ${currentClient.trn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (currentClient.rtsNumber.isNotBlank()) {
                                Text(
                                    "RTS No.: ${currentClient.rtsNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusTag(
                                text = if (hasContactNumber) currentClient.mobileNumber else "No contact number",
                                color = if (hasContactNumber) PsaGreen else PsaRed,
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfoPill(
                            icon = Icons.Outlined.Info,
                            text = currentClient.recordType.ifBlank { "RTS National ID" },
                        )
                        InfoPill(
                            icon = Icons.Outlined.PersonPinCircle,
                            text = "${currentClient.barangay}, ${currentClient.cityMunicipality}",
                        )
                        if (currentClient.rtsDate.isNotBlank()) {
                            InfoPill(
                                icon = Icons.Outlined.CalendarMonth,
                                text = "RTS Date ${currentClient.rtsDate}",
                            )
                        }
                        if (currentClient.dateClaimed.isNotBlank()) {
                            InfoPill(
                                icon = Icons.Outlined.CalendarMonth,
                                text = "Claimed ${currentClient.dateClaimed}",
                            )
                        }
                        if (currentClient.sourceStatus.isNotBlank()) {
                            InfoPill(
                                icon = Icons.Outlined.Info,
                                text = currentClient.sourceStatus,
                            )
                        }
                    }
                }
            }
        }

        item {
            communicationState.activeCaller?.let { caller ->
                ActiveCallerNotice(caller = caller)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onOpenDialer(currentClient.id) },
                    enabled = hasContactNumber && !isClaimed,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(containerColor = PsaBlue),
                    contentPadding = PaddingValues(vertical = 14.dp),
                ) {
                    Icon(Icons.Outlined.Call, contentDescription = null)
                    Text("  $callActionLabel")
                }
                if (isCallFollowUp) {
                    Text(
                        text = "This client already has call history, so the next call is treated as a follow-up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            DetailCard(tint = PsaBlue) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionHeader(
                        title = "Recent Activity",
                        subtitle = "Latest contact progress for this client.",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ActivityMetric(label = "Last call", value = formatTimestamp(currentClient.lastCalledAt), tint = PsaBlue)
                        ActivityMetric(label = "Last SMS", value = formatTimestamp(currentClient.lastSmsAt), tint = PsaGreen)
                        ActivityMetric(label = "Attempts", value = currentClient.callAttempts.toString(), tint = PsaOrange)
                    }
                    NextActionSummary(
                        callAction = callActionLabel,
                        smsAction = smsActionLabel,
                    )
                }
            }
        }

        item {
            DetailCard(tint = PsaOrange) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionHeader(
                        title = "Call Result",
                        subtitle = "Select the most recent outcome from the call attempt.",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        listOf(
                            CallStatus.ANSWERED,
                            CallStatus.MISSED,
                            CallStatus.DROPPED,
                            CallStatus.NO_ANSWER,
                            CallStatus.WRONG_NUMBER,
                            CallStatus.UNREACHABLE,
                            CallStatus.CALLBACK_LATER,
                            CallStatus.ALREADY_CLAIMED,
                        ).forEach { status ->
                            CallResultOption(
                                label = status,
                                selected = callStatus == status,
                                onClick = { callStatus = status },
                            )
                        }
                    }
                }
            }
        }

        item {
            DetailCard(tint = PsaGreen) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SectionHeader(
                        title = "Send SMS",
                        subtitle = if (isSmsFollowUp) {
                            "Review the updated message below, then send a follow-up directly from the app."
                        } else {
                            "Review the message below, then use the send button to send it from the app."
                        },
                    )

                    ExposedDropdownMenuBox(
                        expanded = templateExpanded,
                        onExpandedChange = { templateExpanded = !templateExpanded },
                    ) {
                        OutlinedTextField(
                            value = selectedTemplate,
                            onValueChange = {},
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth(),
                            readOnly = true,
                            label = { Text("Message Template") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = templateExpanded)
                            },
                        )
                        ExposedDropdownMenu(
                            expanded = templateExpanded,
                            onDismissRequest = { templateExpanded = false },
                        ) {
                            listOf(STANDARD_SMS_TEMPLATE_LABEL).forEach { template ->
                                DropdownMenuItem(
                                    text = { Text(template) },
                                    onClick = {
                                        selectedTemplate = template
                                        messageBody = buildTemplate(
                                            template = template,
                                            client = currentClient,
                                            rtsTemplate = communicationState.defaultRtsMessageTemplate,
                                            replacementTemplate = communicationState.defaultReplacementMessageTemplate,
                                            callerProfile = communicationState.activeCaller,
                                        )
                                        templateExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = messageBody,
                        onValueChange = { messageBody = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        label = { Text("Message body") },
                        leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                    )
                    Button(
                        onClick = { sendClientSms(messageBody) },
                        enabled = hasContactNumber && !isSendingSms && !isClaimed,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(containerColor = PsaGreen),
                        contentPadding = PaddingValues(vertical = 14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Send,
                            contentDescription = null,
                        )
                        Text(if (isSendingSms) "  Sending Message..." else "  $smsActionLabel")
                    }
                    SmsDeliveryStatusCard(
                        isSendingSms = isSendingSms,
                        smsStatus = currentClient.smsStatus,
                        lastSmsAt = currentClient.lastSmsAt,
                        senderSignature = renderPersonnelSignature(communicationState.activeCaller),
                    )
                    Button(
                        onClick = { smsStatus = SmsStatus.SENT },
                        enabled = canMarkSmsAsSent,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("  Mark as Already Sent", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    StatusSummary(
                        callStatus = callStatus,
                        smsStatus = smsStatus,
                    )
                }
            }
        }

        item {
            DetailCard(tint = PsaBlue) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SectionHeader(
                        title = "Notes and Saving",
                        subtitle = "Add remarks if needed, then save the update.",
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        label = { Text("Notes / remarks") },
                    )

                    Button(
                        onClick = {
                            if (callStatus != currentClient.callStatus) {
                                viewModel.updateCallStatus(clientId = clientId, callStatus = callStatus, notes = notes)
                            }
                            if (smsStatus != currentClient.smsStatus) {
                                viewModel.updateSmsStatus(
                                    clientId = clientId,
                                    smsStatus = smsStatus,
                                    notes = notes,
                                )
                            }
                            if (
                                callStatus == currentClient.callStatus &&
                                smsStatus == currentClient.smsStatus &&
                                notes != currentClient.notes
                            ) {
                                viewModel.updateClientNotes(clientId = clientId, notes = notes)
                            }
                            viewModel.updateDefaultMessageTemplate(
                                idType = messageTemplateIdTypeFor(currentClient, communicationState.activeCaller),
                                value = templateSourceFromRenderedMessage(
                                    message = messageBody,
                                    client = currentClient,
                                    callerProfile = communicationState.activeCaller,
                                ),
                            )
                            Toast.makeText(context, "Client update saved.", Toast.LENGTH_SHORT).show()
                        },
                        enabled = hasPendingChanges,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(containerColor = PsaGreen),
                        contentPadding = PaddingValues(vertical = 14.dp),
                    ) {
                        Text(if (hasPendingChanges) "Save Update" else "No Changes to Save")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Activity Log",
                subtitle = "Recent updates for this client are listed below.",
            )
        }

        items(logs) { log ->
            DetailCard(tint = PsaBlue) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${log.actionType}: ${log.actionValue}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (log.remarks.isNotBlank()) {
                        Text(text = log.remarks)
                    }
                    Text(
                        text = formatTimestamp(log.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SmsDeliveryStatusCard(
    isSendingSms: Boolean,
    smsStatus: String,
    lastSmsAt: Long?,
    senderSignature: String,
) {
    val (icon, title, detail, tint) = when {
        isSendingSms -> Quadruple(
            Icons.Outlined.Send,
            "Sending message",
            "The SMS will end with \"$senderSignature\" after Android confirms the send.",
            PsaOrange,
        )

        smsStatus == SmsStatus.SENT && lastSmsAt != null -> Quadruple(
            Icons.Outlined.CheckCircle,
            "Message sent",
            "Confirmed as sent on ${formatTimestamp(lastSmsAt)}. The SMS signature is \"$senderSignature\".",
            PsaGreen,
        )

        smsStatus == SmsStatus.NOT_SENT_AFTER_ATTEMPT && lastSmsAt != null -> Quadruple(
            Icons.Outlined.ErrorOutline,
            "Message not sent",
            "Last send attempt failed on ${formatTimestamp(lastSmsAt)}. Check signal, SIM service, or try again.",
            PsaRed,
        )

        else -> Quadruple(
            Icons.Outlined.Info,
            "Ready to send",
            "Sent messages will use the signature \"$senderSignature\".",
            PsaBlue,
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = tint.copy(alpha = 0.10f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ActiveCallerNotice(caller: CallerProfile) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        tonalElevation = 1.dp,
        border = BorderStroke(0.5.dp, PsaBlue.copy(alpha = 0.12f)),
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            PsaBlue.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.surface,
                        ),
                    ),
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.PersonPinCircle,
                contentDescription = null,
                tint = PsaBlue,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Active caller",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (caller.secondaryLine().isBlank()) {
                        caller.name
                    } else {
                        "${caller.name} | ${caller.secondaryLine()}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)

@Composable
private fun profileCardBrush(): Brush {
    return Brush.linearGradient(
        colors = listOf(
            PsaBlue.copy(alpha = 0.12f),
            PsaGreen.copy(alpha = 0.06f),
            MaterialTheme.colorScheme.surface,
        ),
    )
}

@Composable
private fun DetailCard(
    tint: Color,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(0.5.dp, tint.copy(alpha = 0.12f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            tint.copy(alpha = 0.06f),
                            MaterialTheme.colorScheme.surface,
                        ),
                    ),
                )
                .padding(16.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun ClientAvatar(name: String) {
    val initials = name.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }

    Box(
        modifier = Modifier
            .size(64.dp)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(PsaBlue, PsaGreen.copy(alpha = 0.78f)),
                ),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun CallResultOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tint = callStatusTint(label)
    Surface(
        modifier = Modifier
            .fillMaxWidth(0.48f),
        color = if (selected) tint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (selected) 1.dp else 0.5.dp,
            color = if (selected) tint.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) tint else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun callStatusTint(label: String): Color = when (label) {
    CallStatus.WRONG_NUMBER -> PsaRed
    CallStatus.MISSED,
    CallStatus.NO_ANSWER,
    CallStatus.DROPPED,
    CallStatus.UNREACHABLE,
    CallStatus.CALLBACK_LATER -> PsaOrange
    CallStatus.ANSWERED,
    CallStatus.ALREADY_CLAIMED -> PsaGreen
    else -> PsaBlue
}

@Composable
private fun ActivityMetric(label: String, value: String, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.10f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        SectionLabel(title)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Surface(
        color = PsaBlue.copy(alpha = 0.08f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(0.5.dp, PsaBlue.copy(alpha = 0.10f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PsaBlue,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusSummary(callStatus: String, smsStatus: String) {
    Surface(
        color = PsaBlue.copy(alpha = 0.08f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = PsaBlue,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Current record summary",
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusTag("Call: $callStatus", when (callStatus) {
                    CallStatus.WRONG_NUMBER -> PsaRed
                    CallStatus.MISSED, CallStatus.NO_ANSWER, CallStatus.DROPPED, CallStatus.UNREACHABLE, CallStatus.CALLBACK_LATER -> PsaOrange
                    CallStatus.ANSWERED, CallStatus.ALREADY_CLAIMED -> PsaGreen
                    else -> PsaBlue
                })
                StatusTag("SMS: $smsStatus", if (smsStatus == SmsStatus.SENT) PsaGreen else PsaBlue)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NextActionSummary(callAction: String, smsAction: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Recommended next action",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusTag("Call: $callAction", PsaBlue)
                StatusTag("SMS: $smsAction", PsaGreen)
            }
        }
    }
}

@Composable
private fun StatusTag(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun buildTemplate(
    template: String,
    client: ClientEntity,
    rtsTemplate: String,
    replacementTemplate: String,
    callerProfile: CallerProfile?,
): String {
    return when (template) {
        STANDARD_SMS_TEMPLATE_LABEL -> renderSmsTemplate(
            template = messageTemplateSourceFor(
                client = client,
                callerProfile = callerProfile,
                rtsTemplate = rtsTemplate,
                replacementTemplate = replacementTemplate,
            ),
            client = client,
            callerProfile = callerProfile,
        )
        else -> renderSmsTemplate(
            template = messageTemplateSourceFor(
                client = client,
                callerProfile = callerProfile,
                rtsTemplate = rtsTemplate,
                replacementTemplate = replacementTemplate,
            ),
            client = client,
            callerProfile = callerProfile,
        )
    }
}
