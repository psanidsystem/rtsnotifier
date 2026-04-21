package com.psacebu.rtsnotify.util

import android.content.Context
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import java.util.Locale

fun normalizeCallerName(value: String): String {
    return value
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .joinToString(" ") { part ->
            part.lowercase(Locale.getDefault())
                .replaceFirstChar { character ->
                    if (character.isLowerCase()) {
                        character.titlecase(Locale.getDefault())
                    } else {
                        character.toString()
                    }
                }
        }
}

fun formatCallerNameInput(value: String): String {
    var capitalizeNext = true
    return buildString {
        value.forEach { character ->
            if (character.isWhitespace()) {
                append(character)
                capitalizeNext = true
            } else {
                append(
                    if (capitalizeNext) {
                        character.titlecase(Locale.getDefault())
                    } else {
                        character.lowercase(Locale.getDefault())
                    },
                )
                capitalizeNext = false
            }
        }
    }
}

fun detectPersonnelPhoneNumber(context: Context): String {
    val subscriptionManager = context.getSystemService(SubscriptionManager::class.java)
    val detectedNumber = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            val defaultSubscriptionId = SubscriptionManager.getDefaultSubscriptionId()
            when {
                subscriptionManager == null -> ""
                defaultSubscriptionId != SubscriptionManager.INVALID_SUBSCRIPTION_ID ->
                    subscriptionManager.getPhoneNumber(defaultSubscriptionId)
                else -> ""
            }
        }
        else -> {
            val telephonyManager = context.getSystemService(TelephonyManager::class.java)
            @Suppress("DEPRECATION")
            telephonyManager?.line1Number.orEmpty()
        }
    }

    return sanitizePhoneNumber(detectedNumber)
}
