package com.psacebu.rtsnotify.telecom

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.psacebu.rtsnotify.AppVisibilityTracker
import com.psacebu.rtsnotify.InCallActivity
import com.psacebu.rtsnotify.data.local.AppDatabase
import com.psacebu.rtsnotify.data.repository.ClientRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class RtsInCallService : InCallService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repository: ClientRepository by lazy {
        val database = AppDatabase.getDatabase(applicationContext)
        ClientRepository(
            clientDao = database.clientDao(),
            actionLogDao = database.actionLogDao(),
        )
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        CallSessionManager.attachService(this)
        CallSessionManager.attachCall(call)
        if (!AppVisibilityTracker.isAppVisible()) {
            InCallActivity.launch(this)
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        val completedCall = CallSessionManager.consumeCompletedOutgoingCall()
        CallSessionManager.removeCall(call)
        if (completedCall != null) {
            serviceScope.launch {
                repository.recordAutomaticCallOutcome(
                    clientId = completedCall.clientId,
                    callStatus = completedCall.callStatus,
                    notes = completedCall.notes,
                )
            }
        }
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        super.onCallAudioStateChanged(audioState)
        CallSessionManager.updateAudioState(audioState)
    }

    override fun onBringToForeground(showDialpad: Boolean) {
        super.onBringToForeground(showDialpad)
        if (!AppVisibilityTracker.isAppVisible()) {
            InCallActivity.launch(this)
        }
    }

    override fun onCreate() {
        super.onCreate()
        CallSessionManager.attachService(this)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        CallSessionManager.detachService(this)
        super.onDestroy()
    }
}
