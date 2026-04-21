package com.psacebu.rtsnotify.ui

object CallerIdType {
    const val RTS_NATIONAL_ID = "RTS National ID"
    const val REPLACEMENT_NID = "Replacement NID"

    val options = listOf(RTS_NATIONAL_ID, REPLACEMENT_NID)
}

data class CallerProfile(
    val name: String = "",
    val callbackNumber: String = "",
    val idType: String = CallerIdType.RTS_NATIONAL_ID,
) {
    val isConfigured: Boolean
        get() = name.isNotBlank() && idType.isNotBlank()

    fun secondaryLine(): String {
        return listOf(idType, callbackNumber)
            .filter { it.isNotBlank() }
            .joinToString(" | ")
    }
}
