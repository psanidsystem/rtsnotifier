package com.psacebu.rtsnotify.util

import com.psacebu.rtsnotify.data.local.entity.CallStatus
import com.psacebu.rtsnotify.data.local.entity.ClientEntity
import com.psacebu.rtsnotify.data.local.entity.SmsStatus

fun ClientEntity.isClaimedRecord(): Boolean {
    return callStatus == CallStatus.ALREADY_CLAIMED ||
        hasClaimedDate(dateClaimed) ||
        hasClaimedRemark(sourceStatus)
}

fun ClientEntity.hasCallHistory(): Boolean {
    return callAttempts > 0 || lastCalledAt != null || callStatus != CallStatus.NOT_CALLED
}

fun ClientEntity.hasSmsHistory(): Boolean {
    return lastSmsAt != null || smsStatus != SmsStatus.NOT_SENT
}

fun ClientEntity.callActionLabel(): String {
    if (isClaimedRecord()) return "Already Claimed"
    return if (hasCallHistory()) "Follow-up Call" else "Call Client"
}

fun ClientEntity.smsActionLabel(): String {
    if (isClaimedRecord()) return "No Message"
    return if (hasSmsHistory()) "Follow-up Message" else "Send Message"
}

private fun hasClaimedDate(value: String): Boolean {
    val normalized = value.trim().uppercase()
    return normalized.isNotBlank() &&
        normalized !in setOf("-", "--", "N/A", "NA", "NONE", "NULL", "NOT CLAIMED", "UNCLAIMED")
}

private fun hasClaimedRemark(value: String): Boolean {
    val normalized = value.uppercase()
    return normalized.contains("CLAIMED") &&
        !normalized.contains("UNCLAIMED") &&
        !normalized.contains("NOT CLAIMED")
}
