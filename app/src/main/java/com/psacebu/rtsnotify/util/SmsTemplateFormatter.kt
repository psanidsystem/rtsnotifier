package com.psacebu.rtsnotify.util

import com.psacebu.rtsnotify.data.local.entity.ClientEntity
import com.psacebu.rtsnotify.data.local.entity.ClientRecordType
import com.psacebu.rtsnotify.ui.CallerIdType
import com.psacebu.rtsnotify.ui.CallerProfile

const val STANDARD_SMS_TEMPLATE_LABEL = "Standard Claim Notice"
const val CLIENT_FACING_ORGANIZATION_NAME = "PSA Cebu"

const val DEFAULT_CLAIM_SMS_TEMPLATE = """
Good day {name}!
This is to inform you that your National ID, which was returned to the PSA Cebu Office, is now available for claiming at the 3rd Floor, Gaisano Capital South, Colon Street, Cebu City, from Monday to Friday, 8:00 AM to 5:00 PM. No appointment is required.

Please present this message upon claiming, as it shall serve as the basis for release. If your National ID will be claimed by an authorized representative, a signed authorization letter together with a valid ID or any supporting document must be presented.

Reference Number: {referenceNumber}

If you have already claimed or received your National ID, please disregard this message. Thank you.

{personnelSignature}
"""

const val DEFAULT_REPLACEMENT_SMS_TEMPLATE = """
Good day {name}!
This is to inform you that your National ID replacement is now available for pickup at the PSA Cebu National ID Fixed Registration Center, 3rd Floor, Gaisano Capital South, Colon Street, Cebu City, from Monday to Friday, 8:00 AM to 5:00 PM. No appointment is required.

Please present this message upon claiming, as it shall serve as the basis for release. If your National ID replacement will be claimed by an authorized representative, a signed authorization letter together with a valid ID or any supporting document must be presented.

Reference Number: {referenceNumber}

If you have already claimed or received your National ID replacement, please disregard this message. Thank you.

{personnelSignature}
"""

fun renderPersonnelSignature(callerProfile: CallerProfile?): String {
    val personnelName = callerProfile?.name?.trim().orEmpty()
    return if (personnelName.isNotBlank()) {
        "-$personnelName of $CLIENT_FACING_ORGANIZATION_NAME"
    } else {
        "-$CLIENT_FACING_ORGANIZATION_NAME"
    }
}

fun renderSmsTemplate(
    template: String,
    client: ClientEntity,
    callerProfile: CallerProfile?,
): String {
    val idType = messageTemplateIdTypeFor(client, callerProfile)
    val referenceNumber = renderReferenceNumber(client, idType)
    val personnelSignature = renderPersonnelSignature(callerProfile)
    val normalizedTemplate = normalizeTemplateSource(template)

    return normalizedTemplate
        .replace("{name}", client.fullName)
        .replace("{barangay}", client.barangay)
        .replace("{cityMunicipality}", client.cityMunicipality)
        .replace("{city}", client.cityMunicipality)
        .replace("{referenceNumber}", referenceNumber)
        .replace("{rtsNumber}", client.rtsNumber.ifBlank { client.trn })
        .replace("{personnelSignature}", personnelSignature)
        .replace("{personnel}", personnelSignature)
        .trim()
}

fun templateSourceFromRenderedMessage(
    message: String,
    client: ClientEntity,
    callerProfile: CallerProfile?,
): String {
    val idType = messageTemplateIdTypeFor(client, callerProfile)
    val referenceNumber = renderReferenceNumber(client, idType)
    val personnelSignature = renderPersonnelSignature(callerProfile)

    return normalizeTemplateSource(message)
        .replace(client.fullName, "{name}")
        .replace(referenceNumber, "{referenceNumber}")
        .replace(client.barangay, "{barangay}")
        .replace(client.cityMunicipality, "{cityMunicipality}")
        .replace(client.rtsNumber.ifBlank { client.trn }, "{rtsNumber}")
        .replace(personnelSignature, "{personnelSignature}")
        .trim()
}

private fun renderReferenceNumber(client: ClientEntity, idType: String): String {
    return when (idType) {
        CallerIdType.REPLACEMENT_NID -> client.trn.trim()
        else -> {
            val referenceCode = client.rtsNumber.ifBlank { client.trn }.trim()
            val barangay = client.barangay.trim()
            val cityMunicipality = client.cityMunicipality.trim()
            "${barangay}${referenceCode} , ${cityMunicipality}".trim()
        }
    }
}

fun messageTemplateIdTypeFor(
    client: ClientEntity,
    callerProfile: CallerProfile?,
): String {
    val activeIdType = callerProfile?.idType.orEmpty()
    return when {
        activeIdType == CallerIdType.REPLACEMENT_NID -> CallerIdType.REPLACEMENT_NID
        activeIdType == CallerIdType.RTS_NATIONAL_ID -> CallerIdType.RTS_NATIONAL_ID
        client.recordType == ClientRecordType.REPLACEMENT_NID -> CallerIdType.REPLACEMENT_NID
        else -> CallerIdType.RTS_NATIONAL_ID
    }
}

fun messageTemplateSourceFor(
    client: ClientEntity,
    callerProfile: CallerProfile?,
    rtsTemplate: String,
    replacementTemplate: String,
): String {
    return when (messageTemplateIdTypeFor(client, callerProfile)) {
        CallerIdType.REPLACEMENT_NID -> replacementTemplate.trim().ifBlank { DEFAULT_REPLACEMENT_SMS_TEMPLATE.trim() }
        else -> rtsTemplate.trim().ifBlank { DEFAULT_CLAIM_SMS_TEMPLATE.trim() }
    }
}

private fun normalizeTemplateSource(template: String): String {
    return template.trim()
}
