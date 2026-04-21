package com.psacebu.rtsnotify.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clients",
    indices = [
        Index(value = ["recordType", "trn"], unique = true),
        Index(value = ["recordType"]),
        Index(value = ["cityMunicipality"]),
        Index(value = ["barangay"]),
    ],
)
data class ClientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trn: String,
    val recordType: String = ClientRecordType.RTS_NATIONAL_ID,
    val rtsNumber: String = "",
    val fullName: String,
    val mobileNumber: String,
    val cityMunicipality: String,
    val barangay: String,
    val address: String = "",
    val sourceStatus: String = "",
    val rtsDate: String = "",
    val dateClaimed: String = "",
    val callStatus: String = CallStatus.NOT_CALLED,
    val smsStatus: String = SmsStatus.NOT_SENT,
    val finalStatus: String = FinalStatus.PENDING,
    val callAttempts: Int = 0,
    val lastCalledAt: Long? = null,
    val lastSmsAt: Long? = null,
    val simPreference: String = SimOption.DEVICE_DEFAULT,
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)

object ClientRecordType {
    const val RTS_NATIONAL_ID = "RTS National ID"
    const val REPLACEMENT_NID = "Replacement NID"
}

object CallStatus {
    const val NOT_CALLED = "NOT CALLED"
    const val ANSWERED = "ANSWERED"
    const val NO_ANSWER = "NO ANSWER"
    const val MISSED = "MISSED"
    const val DROPPED = "DROPPED"
    const val UNREACHABLE = "UNREACHABLE"
    const val WRONG_NUMBER = "WRONG NUMBER"
    const val CALLBACK_LATER = "CALLBACK LATER"
    const val ALREADY_CLAIMED = "ALREADY CLAIMED"
}

object SmsStatus {
    const val NOT_SENT = "NOT SENT"
    const val SENT = "SENT"
    const val NOT_SENT_AFTER_ATTEMPT = "NOT SENT AFTER ATTEMPT"
    const val FOLLOW_UP = "FOLLOW-UP"
}

object FinalStatus {
    const val PENDING = "PENDING"
    const val INFORMED = "INFORMED"
    const val INVALID_NUMBER = "INVALID NUMBER"
    const val RESOLVED = "RESOLVED"
    const val FOR_FOLLOW_UP = "FOR FOLLOW-UP"
}

object SimOption {
    const val DEVICE_DEFAULT = "DEVICE DEFAULT"
    const val SMART = "SMART"
    const val GLOBE = "GLOBE"
}
