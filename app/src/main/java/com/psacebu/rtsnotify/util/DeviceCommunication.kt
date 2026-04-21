package com.psacebu.rtsnotify.util

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.TelecomManager
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import java.util.UUID

fun sanitizePhoneNumber(value: String): String {
    val trimmed = value.trim()
    return buildString {
        trimmed.forEachIndexed { index, character ->
            when {
                character.isDigit() || character == '*' || character == '#' -> append(character)
                character == '+' && index == 0 -> append(character)
            }
        }
    }
}

fun placeDirectCall(context: Context, phoneNumber: String) {
    val normalizedNumber = sanitizePhoneNumber(phoneNumber)
    require(normalizedNumber.isNotBlank()) { "Phone number is blank." }

    val handle = Uri.fromParts("tel", normalizedNumber, null)
    val telecomManager = context.getSystemService(TelecomManager::class.java)

    if (telecomManager != null && isAppDefaultDialer(context)) {
        telecomManager.placeCall(handle, Bundle())
        return
    }

    val intent = Intent(Intent.ACTION_CALL, handle)
    context.startActivity(intent)
}

fun sendDirectSms(
    context: Context,
    clientId: Long,
    phoneNumber: String,
    message: String,
    notes: String = "",
) {
    val normalizedNumber = sanitizePhoneNumber(phoneNumber)
    require(normalizedNumber.isNotBlank()) { "Phone number is blank." }
    require(message.isNotBlank()) { "Message body is blank." }

    val smsManager = resolveSmsManager(context)
    val messageParts = smsManager.divideMessage(message).takeIf { it.isNotEmpty() }
        ?: arrayListOf(message)
    val messageId = UUID.randomUUID().toString()
    val sentIntents = ArrayList<PendingIntent>(messageParts.size)

    repeat(messageParts.size) { partIndex ->
        val sentIntent = Intent(context, SmsSendStatusReceiver::class.java).apply {
            action = SmsSendStatusReceiver.ACTION_SMS_SENT
            putExtra(SmsSendStatusReceiver.EXTRA_CLIENT_ID, clientId)
            putExtra(SmsSendStatusReceiver.EXTRA_MESSAGE_ID, messageId)
            putExtra(SmsSendStatusReceiver.EXTRA_TOTAL_PARTS, messageParts.size)
            putExtra(SmsSendStatusReceiver.EXTRA_NOTES, notes)
        }
        val requestCode = ((messageId.hashCode() and Int.MAX_VALUE) + partIndex)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        sentIntents.add(PendingIntent.getBroadcast(context, requestCode, sentIntent, flags))
    }

    SmsSendManager.markSending(clientId)
    try {
        if (messageParts.size > 1) {
            smsManager.sendMultipartTextMessage(normalizedNumber, null, messageParts, sentIntents, null)
        } else {
            smsManager.sendTextMessage(normalizedNumber, null, message, sentIntents.first(), null)
        }
    } catch (throwable: Throwable) {
        SmsSendManager.recordResult(clientId, success = false, message = "Unable to start message sending.")
        throw throwable
    }
}

private fun resolveSmsManager(context: Context): SmsManager {
    val defaultSmsSubscriptionId = runCatching {
        SubscriptionManager.getDefaultSmsSubscriptionId()
    }.getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)

    if (defaultSmsSubscriptionId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
        return SmsManager.getSmsManagerForSubscriptionId(defaultSmsSubscriptionId)
    }

    val defaultSubscriptionId = runCatching {
        SubscriptionManager.getDefaultSubscriptionId()
    }.getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)

    if (defaultSubscriptionId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
        return SmsManager.getSmsManagerForSubscriptionId(defaultSubscriptionId)
    }

    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(SmsManager::class.java) ?: SmsManager.getDefault()
    } else {
        SmsManager.getDefault()
    }
}
