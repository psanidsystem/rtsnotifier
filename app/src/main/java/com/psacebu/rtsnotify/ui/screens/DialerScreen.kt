package com.psacebu.rtsnotify.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.psacebu.rtsnotify.telecom.CallSessionManager
import com.psacebu.rtsnotify.ui.AppViewModel
import com.psacebu.rtsnotify.ui.CallerProfile
import com.psacebu.rtsnotify.ui.components.CallerDetailsDialog
import com.psacebu.rtsnotify.ui.theme.PsaBlue
import com.psacebu.rtsnotify.ui.theme.PsaGreen
import com.psacebu.rtsnotify.util.createDefaultDialerRequestIntent
import com.psacebu.rtsnotify.util.isAppDefaultDialer
import com.psacebu.rtsnotify.util.placeDirectCall
import com.psacebu.rtsnotify.util.sanitizePhoneNumber

private data class DialPadKey(
    val value: String,
    val caption: String = "",
)

@Composable
fun DialerScreen(
    viewModel: AppViewModel,
    clientId: Long,
    onBack: () -> Unit,
    onOpenClient: (Long) -> Unit,
) {
    val context = LocalContext.current
    val communicationState by viewModel.communicationState.collectAsStateWithLifecycle()
    val client by viewModel.clientFlow(clientId).collectAsStateWithLifecycle(initialValue = null)

    var dialInput by rememberSaveable(clientId) { mutableStateOf("") }
    var showCallerDialog by rememberSaveable { mutableStateOf(false) }
    var pendingCallNumber by remember { mutableStateOf<String?>(null) }
    var isDefaultDialer by remember { mutableStateOf(isAppDefaultDialer(context)) }

    fun handleCallStarted() {
        onBack()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val queuedNumber = pendingCallNumber
        pendingCallNumber = null
        if (granted && !queuedNumber.isNullOrBlank()) {
            CallSessionManager.prepareOutgoingCall(clientId = clientId, phoneNumber = queuedNumber)
            runCatching { placeDirectCall(context, queuedNumber) }
                .onSuccess {
                    handleCallStarted()
                }
                .onFailure {
                    CallSessionManager.clearPreparedOutgoingCall()
                    Toast.makeText(context, "Unable to place the call.", Toast.LENGTH_SHORT).show()
                }
        } else if (!granted) {
            Toast.makeText(
                context,
                "Call permission is required to place calls from inside the app.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val defaultDialerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        isDefaultDialer = isAppDefaultDialer(context)
        if (isDefaultDialer) {
            val queuedNumber = pendingCallNumber
            if (!queuedNumber.isNullOrBlank()) {
                if (
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CALL_PHONE,
                ) == PackageManager.PERMISSION_GRANTED
                ) {
                    pendingCallNumber = null
                    CallSessionManager.prepareOutgoingCall(clientId = clientId, phoneNumber = queuedNumber)
                    runCatching { placeDirectCall(context, queuedNumber) }
                        .onSuccess {
                            handleCallStarted()
                        }
                        .onFailure {
                            CallSessionManager.clearPreparedOutgoingCall()
                            Toast.makeText(context, "Unable to place the call.", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    permissionLauncher.launch(Manifest.permission.CALL_PHONE)
                }
            } else {
                Toast.makeText(context, "Calling is ready.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun launchDialerSetup() {
        val requestIntent = createDefaultDialerRequestIntent(context)
        if (requestIntent != null) {
            defaultDialerLauncher.launch(requestIntent)
        } else {
            Toast.makeText(
                context,
                "Open Android default apps and choose RTS Notify as the phone app.",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    fun requestOrPlaceCall(number: String) {
        if (!isDefaultDialer) {
            pendingCallNumber = number
            launchDialerSetup()
            return
        }

        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CALL_PHONE,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            pendingCallNumber = null
            CallSessionManager.prepareOutgoingCall(clientId = clientId, phoneNumber = number)
            runCatching { placeDirectCall(context, number) }
                .onSuccess {
                    handleCallStarted()
                }
                .onFailure {
                    CallSessionManager.clearPreparedOutgoingCall()
                    Toast.makeText(context, "Unable to place the call.", Toast.LENGTH_SHORT).show()
                }
        } else {
            pendingCallNumber = number
            permissionLauncher.launch(Manifest.permission.CALL_PHONE)
        }
    }

    LaunchedEffect(client?.mobileNumber) {
        dialInput = client?.mobileNumber.orEmpty()
    }

    LaunchedEffect(Unit) {
        isDefaultDialer = isAppDefaultDialer(context)
    }

    if (showCallerDialog) {
        CallerDetailsDialog(
            initialProfile = communicationState.activeCaller,
            onDismissRequest = {
                showCallerDialog = false
                pendingCallNumber = null
            },
            onConfirm = { callerProfile ->
                viewModel.updateActiveCaller(callerProfile)
                showCallerDialog = false
                val queuedNumber = pendingCallNumber
                if (!queuedNumber.isNullOrBlank()) {
                    requestOrPlaceCall(queuedNumber)
                }
            },
        )
    }

    if (client == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Client not found.")
            Button(onClick = onBack) { Text("Back") }
        }
        return
    }

    val currentClient = client!!
    val dialPadRows = listOf(
        listOf(DialPadKey("1"), DialPadKey("2", "ABC"), DialPadKey("3", "DEF")),
        listOf(DialPadKey("4", "GHI"), DialPadKey("5", "JKL"), DialPadKey("6", "MNO")),
        listOf(DialPadKey("7", "PQRS"), DialPadKey("8", "TUV"), DialPadKey("9", "WXYZ")),
        listOf(DialPadKey("*"), DialPadKey("0", "+"), DialPadKey("#")),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(
                        text = "Call Client",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isDefaultDialer) "Ready for calling." else "Android needs a one-time call setup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            CallerSessionCard(
                callerProfile = communicationState.activeCaller,
                onEditCaller = { showCallerDialog = true },
            )
        }

        if (!isDefaultDialer) {
            item {
                CallReadinessNotice()
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = currentClient.fullName,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "TRN: ${currentClient.trn}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${currentClient.barangay}, ${currentClient.cityMunicipality}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    OutlinedTextField(
                        value = dialInput,
                        onValueChange = { dialInput = filterDialInput(it) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Phone number") },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Check the number before placing the call.",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { dialInput = "" },
                                enabled = dialInput.isNotBlank(),
                            ) {
                                Text("Clear")
                            }
                            IconButton(
                                onClick = { dialInput = dialInput.dropLast(1) },
                                enabled = dialInput.isNotBlank(),
                            ) {
                                Icon(Icons.Outlined.Backspace, contentDescription = "Delete last digit")
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        dialPadRows.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { key ->
                                    DialPadButton(
                                        key = key,
                                        modifier = Modifier.weight(1f),
                                        onClick = { dialInput += key.value },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = {
                        val normalizedNumber = normalizeDialNumber(dialInput)
                        when {
                            normalizedNumber.isBlank() -> {
                                Toast.makeText(context, "Enter a valid number first.", Toast.LENGTH_SHORT).show()
                            }
                            communicationState.activeCaller == null -> {
                                pendingCallNumber = normalizedNumber
                                showCallerDialog = true
                            }
                            else -> requestOrPlaceCall(normalizedNumber)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = PsaGreen),
                    contentPadding = PaddingValues(vertical = 16.dp),
                ) {
                    Icon(Icons.Outlined.Call, contentDescription = null)
                    Text("  Start Call")
                }
                OutlinedButton(
                    onClick = { onOpenClient(currentClient.id) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 16.dp),
                ) {
                    Text("Client Details")
                }
            }
        }
    }
}

@Composable
private fun CallReadinessNotice() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = PsaBlue,
            )
            Text(
                text = "When Android asks which app should handle calls, choose RTS Notify.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CallerSessionCard(
    callerProfile: CallerProfile?,
    onEditCaller: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                        .size(42.dp)
                        .background(PsaBlue.copy(alpha = 0.12f), MaterialTheme.shapes.medium),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = PsaBlue,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (callerProfile?.isConfigured == true) "Caller details" else "Caller details needed",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = when {
                            callerProfile == null -> "Add the caller name before placing the call."
                            callerProfile.secondaryLine().isBlank() -> callerProfile.name
                            else -> "${callerProfile.name} | ${callerProfile.secondaryLine()}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(onClick = onEditCaller) {
                Icon(Icons.Outlined.Edit, contentDescription = null)
                Text("  ${if (callerProfile == null) "Add" else "Edit"}")
            }
        }
    }
}

@Composable
private fun DialPadButton(
    key: DialPadKey,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier
            .height(88.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = key.value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Box(modifier = Modifier.height(18.dp), contentAlignment = Alignment.Center) {
                if (key.caption.isNotBlank()) {
                    Text(
                        text = key.caption,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun filterDialInput(value: String): String {
    return value.filter { character ->
        character.isDigit() || character in setOf('+', '*', '#', '-', ' ', '(', ')')
    }
}

private fun normalizeDialNumber(value: String): String {
    return sanitizePhoneNumber(value)
}
