package com.psacebu.rtsnotify.telecom

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.DisconnectCause
import android.telecom.InCallService
import android.telecom.VideoProfile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.psacebu.rtsnotify.data.local.entity.CallStatus
import com.psacebu.rtsnotify.util.sanitizePhoneNumber

data class InAppCallUiState(
    val displayName: String = "No Active Call",
    val phoneNumber: String = "",
    val callState: Int = Call.STATE_DISCONNECTED,
    val hasActiveCall: Boolean = false,
    val canAnswer: Boolean = false,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val audioRouteLabel: String = "Phone",
)

data class CompletedCallOutcome(
    val clientId: Long,
    val callStatus: String,
    val notes: String,
)

object CallSessionManager {
    var uiState by mutableStateOf(InAppCallUiState())
        private set

    private var currentCall: Call? = null
    private var currentService: InCallService? = null
    private var callCallback: Call.Callback? = null
    private var activeClientId: Long? = null
    private var activePhoneNumber: String = ""
    private var callReachedActiveState: Boolean = false
    private var lastDisconnectCauseCode: Int = DisconnectCause.UNKNOWN

    fun prepareOutgoingCall(clientId: Long, phoneNumber: String) {
        activeClientId = clientId
        activePhoneNumber = sanitizePhoneNumber(phoneNumber)
        callReachedActiveState = false
        lastDisconnectCauseCode = DisconnectCause.UNKNOWN
    }

    fun clearPreparedOutgoingCall() {
        activeClientId = null
        activePhoneNumber = ""
        callReachedActiveState = false
        lastDisconnectCauseCode = DisconnectCause.UNKNOWN
    }

    fun attachService(service: InCallService) {
        currentService = service
        updateAudioState(service.callAudioState)
    }

    fun detachService(service: InCallService) {
        if (currentService === service) {
            currentService = null
        }
    }

    fun attachCall(call: Call) {
        if (currentCall === call) {
            updateFromCall(call)
            return
        }

        detachCurrentCall()
        currentCall = call
        callCallback = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                updateFromCall(call)
            }

            override fun onDetailsChanged(call: Call, details: Call.Details) {
                updateFromCall(call)
            }
        }
        call.registerCallback(checkNotNull(callCallback))
        updateFromCall(call)
    }

    fun removeCall(call: Call) {
        if (currentCall !== call) return
        detachCurrentCall()
        uiState = InAppCallUiState()
    }

    fun consumeCompletedOutgoingCall(): CompletedCallOutcome? {
        val clientId = activeClientId ?: return null
        val callStatus = resolveAutomaticCallStatus()
        val notes = buildAutomaticCallNotes(callStatus)
        clearPreparedOutgoingCall()
        return CompletedCallOutcome(
            clientId = clientId,
            callStatus = callStatus,
            notes = notes,
        )
    }

    fun answerCall() {
        currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun rejectCall() {
        currentCall?.reject(false, null)
    }

    fun disconnectCall() {
        currentCall?.disconnect()
    }

    fun toggleMute() {
        val nextMuted = !uiState.isMuted
        currentService?.setMuted(nextMuted)
        uiState = uiState.copy(isMuted = nextMuted)
    }

    fun toggleSpeaker() {
        val nextRoute = if (uiState.isSpeakerOn) {
            CallAudioState.ROUTE_EARPIECE
        } else {
            CallAudioState.ROUTE_SPEAKER
        }
        currentService?.setAudioRoute(nextRoute)
        updateAudioState(currentService?.callAudioState)
    }

    fun updateAudioState(audioState: CallAudioState?) {
        if (audioState == null) return
        uiState = uiState.copy(
            isMuted = audioState.isMuted,
            isSpeakerOn = audioState.route and CallAudioState.ROUTE_SPEAKER == CallAudioState.ROUTE_SPEAKER,
            audioRouteLabel = audioRouteLabel(audioState.route),
        )
    }

    private fun updateFromCall(call: Call) {
        val details = call.details
        val phoneNumber = details.handle?.schemeSpecificPart.orEmpty()
        if (call.state == Call.STATE_ACTIVE) {
            callReachedActiveState = true
        }
        if (call.state == Call.STATE_DISCONNECTED) {
            lastDisconnectCauseCode = details.disconnectCause.code
        }
        val displayName = when {
            !details.contactDisplayName.isNullOrBlank() -> details.contactDisplayName.toString()
            !details.callerDisplayName.isNullOrBlank() -> details.callerDisplayName.toString()
            phoneNumber.isNotBlank() -> phoneNumber
            else -> "Unknown Number"
        }

        uiState = uiState.copy(
            displayName = displayName,
            phoneNumber = phoneNumber,
            callState = call.state,
            hasActiveCall = call.state != Call.STATE_DISCONNECTED,
            canAnswer = call.state == Call.STATE_RINGING,
        )
        updateAudioState(currentService?.callAudioState)
    }

    private fun detachCurrentCall() {
        val activeCall = currentCall
        val callback = callCallback
        if (activeCall != null && callback != null) {
            activeCall.unregisterCallback(callback)
        }
        currentCall = null
        callCallback = null
    }

    private fun audioRouteLabel(route: Int): String {
        return when {
            route and CallAudioState.ROUTE_BLUETOOTH == CallAudioState.ROUTE_BLUETOOTH -> "Bluetooth"
            route and CallAudioState.ROUTE_WIRED_HEADSET == CallAudioState.ROUTE_WIRED_HEADSET -> "Headset"
            route and CallAudioState.ROUTE_SPEAKER == CallAudioState.ROUTE_SPEAKER -> "Speaker"
            else -> "Phone"
        }
    }

    private fun resolveAutomaticCallStatus(): String {
        return when {
            callReachedActiveState && lastDisconnectCauseCode in setOf(
                DisconnectCause.ERROR,
                DisconnectCause.OTHER,
                DisconnectCause.CONNECTION_MANAGER_NOT_SUPPORTED,
            ) -> CallStatus.DROPPED

            callReachedActiveState -> CallStatus.ANSWERED

            lastDisconnectCauseCode in setOf(
                DisconnectCause.BUSY,
                DisconnectCause.CANCELED,
                DisconnectCause.MISSED,
                DisconnectCause.REJECTED,
            ) -> CallStatus.MISSED

            lastDisconnectCauseCode in setOf(
                DisconnectCause.ERROR,
                DisconnectCause.OTHER,
                DisconnectCause.RESTRICTED,
                DisconnectCause.CONNECTION_MANAGER_NOT_SUPPORTED,
            ) -> CallStatus.UNREACHABLE

            else -> CallStatus.MISSED
        }
    }

    private fun buildAutomaticCallNotes(callStatus: String): String {
        val normalizedNumber = activePhoneNumber.takeIf { it.isNotBlank() }?.let { " for $it" }.orEmpty()
        return when (callStatus) {
            CallStatus.ANSWERED -> "Answered call$normalizedNumber."
            CallStatus.DROPPED -> "Call dropped after connection$normalizedNumber."
            CallStatus.UNREACHABLE -> "Call could not be completed$normalizedNumber."
            else -> "Call was not answered$normalizedNumber."
        }
    }
}
