package com.psacebu.rtsnotify.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.psacebu.rtsnotify.ui.CallerIdType
import com.psacebu.rtsnotify.ui.CallerProfile
import com.psacebu.rtsnotify.util.detectPersonnelPhoneNumber
import com.psacebu.rtsnotify.util.formatCallerNameInput
import com.psacebu.rtsnotify.util.normalizeCallerName

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallerDetailsDialog(
    initialProfile: CallerProfile? = null,
    onDismissRequest: () -> Unit,
    onConfirm: (CallerProfile) -> Unit,
) {
    val context = LocalContext.current
    var name by remember(initialProfile) { mutableStateOf(initialProfile?.name.orEmpty()) }
    var callbackNumber by remember(initialProfile) { mutableStateOf(initialProfile?.callbackNumber.orEmpty()) }
    var selectedIdType by remember(initialProfile) {
        mutableStateOf(initialProfile?.idType ?: CallerIdType.RTS_NATIONAL_ID)
    }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    var hasPhonePermission by remember { mutableStateOf(false) }

    val phonePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        hasPhonePermission = permissions.values.any { it }
        if (hasPhonePermission) {
            callbackNumber = detectPersonnelPhoneNumber(context)
        }
    }

    LaunchedEffect(Unit) {
        val readPhoneNumbersGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_NUMBERS,
        ) == PackageManager.PERMISSION_GRANTED
        val readPhoneStateGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
        hasPhonePermission = readPhoneNumbersGranted || readPhoneStateGranted
        if (hasPhonePermission) {
            callbackNumber = detectPersonnelPhoneNumber(context)
        } else {
            phonePermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_PHONE_NUMBERS,
                    Manifest.permission.READ_PHONE_STATE,
                ),
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = if (initialProfile?.isConfigured == true) {
                    "Update Calling Session"
                } else {
                    "Start Calling"
                },
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = formatCallerNameInput(it) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Caller name") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                ExposedDropdownMenuBox(
                    expanded = typeMenuExpanded,
                    onExpandedChange = { typeMenuExpanded = !typeMenuExpanded },
                ) {
                    OutlinedTextField(
                        value = selectedIdType,
                        onValueChange = {},
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        readOnly = true,
                        singleLine = true,
                        label = { Text("ID type") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Badge,
                                contentDescription = null,
                            )
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeMenuExpanded)
                        },
                    )
                    ExposedDropdownMenu(
                        expanded = typeMenuExpanded,
                        onDismissRequest = { typeMenuExpanded = false },
                    ) {
                        CallerIdType.options.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    selectedIdType = option
                                    typeMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = callbackNumber,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    readOnly = true,
                    label = { Text("Callback number") },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        CallerProfile(
                            name = normalizeCallerName(name),
                            callbackNumber = callbackNumber.trim(),
                            idType = selectedIdType,
                        ),
                    )
                },
                enabled = name.isNotBlank(),
            ) {
                Text("Continue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel")
            }
        },
    )
}
