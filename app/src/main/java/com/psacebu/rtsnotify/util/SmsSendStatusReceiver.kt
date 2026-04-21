package com.psacebu.rtsnotify.util

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import com.psacebu.rtsnotify.data.local.AppDatabase
import com.psacebu.rtsnotify.data.local.entity.SmsStatus
import com.psacebu.rtsnotify.data.repository.ClientRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsSendStatusReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_SMS_SENT = "com.psacebu.rtsnotify.action.SMS_SENT"
        const val EXTRA_CLIENT_ID = "extra_client_id"
        const val EXTRA_MESSAGE_ID = "extra_message_id"
        const val EXTRA_TOTAL_PARTS = "extra_total_parts"
        const val EXTRA_NOTES = "extra_notes"

        private const val PREFS_NAME = "sms_send_tracker"
        private val trackerLock = Any()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SMS_SENT) return

        val clientId = intent.getLongExtra(EXTRA_CLIENT_ID, -1L)
        val messageId = intent.getStringExtra(EXTRA_MESSAGE_ID).orEmpty()
        val totalParts = intent.getIntExtra(EXTRA_TOTAL_PARTS, 1).coerceAtLeast(1)
        val notes = intent.getStringExtra(EXTRA_NOTES).orEmpty()
        val smsResultCode = resultCode
        if (clientId <= 0L || messageId.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val completion = registerPartResult(
                    context = context.applicationContext,
                    messageId = messageId,
                    totalParts = totalParts,
                    resultCode = smsResultCode,
                ) ?: return@launch

                val repository = repository(context.applicationContext)
                if (completion.success) {
                    repository.updateSmsStatus(
                        clientId = clientId,
                        smsStatus = SmsStatus.SENT,
                        notes = notes.ifBlank { "SMS sent from the app." },
                    )
                    SmsSendManager.recordResult(
                        clientId = clientId,
                        success = true,
                        message = "Message sent successfully.",
                    )
                } else {
                    val failureReason = failureReason(completion.failureCode)
                    repository.updateSmsStatus(
                        clientId = clientId,
                        smsStatus = SmsStatus.NOT_SENT_AFTER_ATTEMPT,
                        notes = joinNotes(notes, "SMS sending failed: $failureReason."),
                    )
                    SmsSendManager.recordResult(
                        clientId = clientId,
                        success = false,
                        message = "Message failed: $failureReason.",
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun registerPartResult(
        context: Context,
        messageId: String,
        totalParts: Int,
        resultCode: Int,
    ): SmsCompletion? {
        synchronized(trackerLock) {
            val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val keyPrefix = "message_$messageId"
            val receivedCount = preferences.getInt("${keyPrefix}_received", 0) + 1
            val existingFailureCode = preferences.getInt("${keyPrefix}_failure_code", Int.MIN_VALUE)
            val resolvedFailureCode = when {
                resultCode == Activity.RESULT_OK -> existingFailureCode
                existingFailureCode != Int.MIN_VALUE -> existingFailureCode
                else -> resultCode
            }

            preferences.edit()
                .putInt("${keyPrefix}_received", receivedCount)
                .putInt("${keyPrefix}_failure_code", resolvedFailureCode)
                .commit()

            if (receivedCount < totalParts) {
                return null
            }

            preferences.edit()
                .remove("${keyPrefix}_received")
                .remove("${keyPrefix}_failure_code")
                .commit()

            return if (resolvedFailureCode == Int.MIN_VALUE) {
                SmsCompletion(success = true)
            } else {
                SmsCompletion(success = false, failureCode = resolvedFailureCode)
            }
        }
    }

    private fun repository(context: Context): ClientRepository {
        val database = AppDatabase.getDatabase(context)
        return ClientRepository(
            clientDao = database.clientDao(),
            actionLogDao = database.actionLogDao(),
        )
    }

    private fun failureReason(resultCode: Int?): String {
        return when (resultCode) {
            SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "generic failure"
            SmsManager.RESULT_ERROR_NO_SERVICE -> "no mobile service"
            SmsManager.RESULT_ERROR_NULL_PDU -> "invalid message data"
            SmsManager.RESULT_ERROR_RADIO_OFF -> "radio is off"
            else -> "unable to send"
        }
    }

    private fun joinNotes(existing: String, appended: String): String {
        return listOf(existing.trim(), appended.trim())
            .filter { it.isNotBlank() }
            .joinToString(separator = "\n")
    }
}

private data class SmsCompletion(
    val success: Boolean,
    val failureCode: Int? = null,
)
