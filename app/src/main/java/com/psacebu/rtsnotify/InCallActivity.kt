package com.psacebu.rtsnotify

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.psacebu.rtsnotify.telecom.CallSessionManager
import com.psacebu.rtsnotify.ui.theme.PsaBlue
import com.psacebu.rtsnotify.ui.theme.PsaGreen
import com.psacebu.rtsnotify.ui.theme.PsaRed
import com.psacebu.rtsnotify.ui.theme.RtsNotifyTheme

class InCallActivity : ComponentActivity() {
    companion object {
        fun launch(context: Context) {
            val intent = Intent(context, InCallActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(intent)
        }
    }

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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        setContent {
            RtsNotifyTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    InCallScreen(onClose = { finish() })
                }
            }
        }
    }
}

@Composable
private fun InCallScreen(onClose: () -> Unit) {
    val uiState = CallSessionManager.uiState

    BackHandler(enabled = uiState.hasActiveCall) {
        // Keep the user on the in-call UI while the call is active.
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .background(PsaBlue.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Outlined.PhoneInTalk,
                    contentDescription = null,
                    tint = PsaBlue,
                    modifier = Modifier.size(42.dp),
                )
            }
            Text(
                text = uiState.displayName,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            if (uiState.phoneNumber.isNotBlank() && uiState.phoneNumber != uiState.displayName) {
                Text(
                    text = uiState.phoneNumber,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            StatusCard(
                title = callStateLabel(uiState.callState),
                subtitle = "Audio route: ${uiState.audioRouteLabel}",
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (uiState.hasActiveCall) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { CallSessionManager.toggleMute() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 14.dp),
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = if (uiState.isMuted) Icons.Outlined.RecordVoiceOver else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                        )
                        Text("  ${if (uiState.isMuted) "Unmute" else "Mute"}")
                    }
                    OutlinedButton(
                        onClick = { CallSessionManager.toggleSpeaker() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 14.dp),
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Outlined.VolumeUp,
                            contentDescription = null,
                        )
                        Text("  ${if (uiState.isSpeakerOn) "Speaker Off" else "Speaker On"}")
                    }
                }
            }

            when {
                uiState.canAnswer -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { CallSessionManager.answerCall() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = PsaGreen),
                            contentPadding = PaddingValues(vertical = 16.dp),
                        ) {
                            androidx.compose.material3.Icon(Icons.Outlined.Call, contentDescription = null)
                            Text("  Answer")
                        }
                        Button(
                            onClick = {
                                CallSessionManager.rejectCall()
                                onClose()
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = PsaRed),
                            contentPadding = PaddingValues(vertical = 16.dp),
                        ) {
                            androidx.compose.material3.Icon(Icons.Outlined.CallEnd, contentDescription = null)
                            Text("  Reject")
                        }
                    }
                }

                uiState.hasActiveCall -> {
                    Button(
                        onClick = {
                            CallSessionManager.disconnectCall()
                            onClose()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = PsaRed),
                        contentPadding = PaddingValues(vertical = 16.dp),
                    ) {
                        androidx.compose.material3.Icon(Icons.Outlined.CallEnd, contentDescription = null)
                        Text("  End Call")
                    }
                }

                else -> {
                    Button(
                        onClick = onClose,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 16.dp),
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(title: String, subtitle: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun callStateLabel(state: Int): String {
    return when (state) {
        Call.STATE_NEW -> "Preparing Call"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling"
        Call.STATE_RINGING -> "Incoming Call"
        Call.STATE_ACTIVE -> "Call in Progress"
        Call.STATE_HOLDING -> "On Hold"
        Call.STATE_DISCONNECTING -> "Ending Call"
        Call.STATE_DISCONNECTED -> "Call Ended"
        else -> "Call"
    }
}
