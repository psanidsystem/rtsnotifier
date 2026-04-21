package com.psacebu.rtsnotify

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.psacebu.rtsnotify.ui.theme.RtsNotifyTheme
import com.psacebu.rtsnotify.util.createDefaultDialerRequestIntent
import com.psacebu.rtsnotify.util.isAppDefaultDialer
import com.psacebu.rtsnotify.util.placeDirectCall
import com.psacebu.rtsnotify.util.sanitizePhoneNumber

class DialerActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        AppVisibilityTracker.onActivityStarted()
    }

    override fun onStop() {
        AppVisibilityTracker.onActivityStopped()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val initialNumber = intent?.data?.schemeSpecificPart.orEmpty()

        setContent {
            RtsNotifyTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    ExternalDialerScreen(
                        initialNumber = initialNumber,
                        onClose = { finish() },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExternalDialerScreen(
    initialNumber: String,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var dialInput by rememberSaveable { mutableStateOf(initialNumber) }
    var pendingNumber by remember { mutableStateOf<String?>(null) }
    var isDefaultDialer by remember { mutableStateOf(isAppDefaultDialer(context)) }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val number = pendingNumber
        pendingNumber = null
        if (granted && !number.isNullOrBlank()) {
            runCatching { placeDirectCall(context, number) }
                .onFailure {
                    Toast.makeText(context, "Unable to place the call.", Toast.LENGTH_SHORT).show()
                }
        }
    }

    val defaultDialerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        isDefaultDialer = isAppDefaultDialer(context)
        val number = pendingNumber
        if (isDefaultDialer && !number.isNullOrBlank()) {
            if (
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CALL_PHONE,
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                runCatching { placeDirectCall(context, number) }
                    .onSuccess { onClose() }
                    .onFailure {
                        Toast.makeText(context, "Unable to place the call.", Toast.LENGTH_SHORT).show()
                    }
            } else {
                callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
            }
        }
    }

    LaunchedEffect(Unit) {
        isDefaultDialer = isAppDefaultDialer(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Call",
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = if (isDefaultDialer) {
                "Ready for calling."
            } else {
                "When Android asks which app should handle calls, choose RTS Notify."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = dialInput,
            onValueChange = { dialInput = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Phone number") },
            singleLine = true,
        )
        Button(
            onClick = {
                val normalizedNumber = sanitizePhoneNumber(dialInput)
                if (normalizedNumber.isBlank()) {
                    Toast.makeText(context, "Enter a valid number first.", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (!isDefaultDialer) {
                    pendingNumber = normalizedNumber
                    val requestIntent = createDefaultDialerRequestIntent(context)
                    if (requestIntent != null) {
                        defaultDialerLauncher.launch(requestIntent)
                    } else {
                        Toast.makeText(context, "Open Android default apps and choose RTS Notify.", Toast.LENGTH_LONG).show()
                    }
                    return@Button
                }
                if (
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CALL_PHONE,
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    runCatching { placeDirectCall(context, normalizedNumber) }
                        .onSuccess { onClose() }
                        .onFailure {
                            Toast.makeText(context, "Unable to place the call.", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    pendingNumber = normalizedNumber
                    callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 14.dp),
        ) {
            Text("Start Call")
        }
        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 14.dp),
        ) {
            Text("Close")
        }
    }
}
