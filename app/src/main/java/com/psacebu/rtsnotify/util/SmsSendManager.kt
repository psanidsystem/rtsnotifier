package com.psacebu.rtsnotify.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

data class SmsSendEvent(
    val id: Long,
    val clientId: Long,
    val success: Boolean,
    val message: String,
)

data class SmsSendUiState(
    val sendingClientIds: Set<Long> = emptySet(),
    val latestEvent: SmsSendEvent? = null,
)

object SmsSendManager {
    private val _uiState = MutableStateFlow(SmsSendUiState())
    val sendingClientIds = _uiState
        .map { state -> state.sendingClientIds }
        .distinctUntilChanged()
    val latestEvent = _uiState
        .map { state -> state.latestEvent }
        .distinctUntilChanged()

    fun markSending(clientId: Long) {
        _uiState.update { state ->
            state.copy(sendingClientIds = state.sendingClientIds + clientId)
        }
    }

    fun recordResult(clientId: Long, success: Boolean, message: String) {
        _uiState.update { state ->
            state.copy(
                sendingClientIds = state.sendingClientIds - clientId,
                latestEvent = SmsSendEvent(
                    id = System.nanoTime(),
                    clientId = clientId,
                    success = success,
                    message = message,
                ),
            )
        }
    }

    fun consumeEvent(eventId: Long) {
        _uiState.update { state ->
            if (state.latestEvent?.id == eventId) {
                state.copy(latestEvent = null)
            } else {
                state
            }
        }
    }
}
