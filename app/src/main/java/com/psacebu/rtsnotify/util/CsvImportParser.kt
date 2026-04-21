package com.psacebu.rtsnotify.util

import com.psacebu.rtsnotify.data.local.entity.CallStatus
import com.psacebu.rtsnotify.data.local.entity.ClientRecordType
import com.psacebu.rtsnotify.data.local.entity.FinalStatus
import com.psacebu.rtsnotify.data.local.entity.SmsStatus
import java.io.InputStream
import java.security.MessageDigest

object CsvImportParser {
    private const val UNSPECIFIED_CITY = "UNSPECIFIED CITY/MUNICIPALITY"
    private const val UNSPECIFIED_BARANGAY = "UNSPECIFIED BARANGAY"

    private val requiredFields = listOf(
        "trn",
        "mobileNumber",
        "cityMunicipality",
        "barangay",
    )

    private val headerAliases = mapOf(
        "TRN" to "trn",
        "RTS NO" to "rtsNumber",
        "RTSNO" to "rtsNumber",
        "RTS NUMBER" to "rtsNumber",
        "FULL NAME" to "fullName",
        "FULLNAME" to "fullName",
        "FIRST NAME" to "firstName",
        "FIRSTNAME" to "firstName",
        "MIDDLE NAME" to "middleName",
        "MIDDLENAME" to "middleName",
        "LAST NAME" to "lastName",
        "LASTNAME" to "lastName",
        "SUFFIX" to "suffix",
        "ADDRESS" to "address",
        "MUNICIPALITY" to "cityMunicipality",
        "CITY MUNICIPALITY" to "cityMunicipality",
        "CITYMUNICIPALITY" to "cityMunicipality",
        "BARANGAY" to "barangay",
        "CONTACT NUMBER" to "mobileNumber",
        "CONTACT NUMBER S" to "mobileNumber",
        "CONTACT NO" to "mobileNumber",
        "CONTACT NO S" to "mobileNumber",
        "CONTACT NUMBERS" to "mobileNumber",
        "CONTACT" to "mobileNumber",
        "MOBILE NUMBER" to "mobileNumber",
        "MOBILENUMBER" to "mobileNumber",
        "CELLPHONE NUMBER" to "mobileNumber",
        "CELLPHONE NO" to "mobileNumber",
        "PHONE NUMBER" to "mobileNumber",
        "STATUS" to "sourceStatus",
        "IN APP STATUS" to "inAppStatus",
        "DATE CLAIMED" to "dateClaimed",
        "DATE OF RTS" to "rtsDate",
        "DATE RTS" to "rtsDate",
        "RTS DATE" to "rtsDate",
        "RTSDATE" to "rtsDate",
        "REASON FOR NON DELIVERY" to "nonDeliveryReason",
        "REASON FOR NONDELIVERY" to "nonDeliveryReason",
        "REASON FOR NON" to "nonDeliveryReason",
        "PROOF OF CLAIM" to "proofOfClaim",
    )

    fun parse(inputStream: InputStream, fileName: String): ImportPreview {
        val text = inputStream.bufferedReader().use { it.readText() }
        val rows = parseDelimitedText(text)
        require(rows.isNotEmpty()) { "The CSV file is empty." }

        val headers = rows.first().map { it.trim() }
        val canonicalHeaders = headers.map { canonicalHeader(it) }
        val recordType = detectRecordType(fileName = fileName, canonicalHeaders = canonicalHeaders)
        requiredFields.forEach { field ->
            require(canonicalHeaders.contains(field)) {
                "Missing required header for: $field"
            }
        }
        require(
            canonicalHeaders.contains("fullName") ||
                (canonicalHeaders.contains("firstName") && canonicalHeaders.contains("lastName")),
        ) {
            "Missing required header for: fullName"
        }

        val headerIndices = canonicalHeaders.withIndex()
            .groupBy(
                keySelector = { it.value },
                valueTransform = { it.index },
            )
        val previewRows = mutableListOf<CsvPreviewRow>()
        val validRows = mutableListOf<ValidCsvRow>()
        val seenTrns = mutableSetOf<String>()
        var noNumberCount = 0
        var invalidCount = 0
        var duplicateCount = 0
        var claimedSkippedCount = 0

        rows.drop(1)
            .filter { row -> row.any { it.isNotBlank() } }
            .forEach { row ->
                fun value(field: String): String {
                    val indices = headerIndices[field] ?: return ""
                    return indices
                        .asReversed()
                        .asSequence()
                        .mapNotNull { index -> row.getOrNull(index)?.trim() }
                        .firstOrNull { it.isNotBlank() }
                        .orEmpty()
                }

                val rawTrn = value("trn")
                val rtsNumber = value("rtsNumber")
                val fullName = value("fullName").ifBlank {
                    listOf(
                        value("firstName"),
                        value("middleName"),
                        value("lastName"),
                        value("suffix"),
                    )
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                }
                val mobileRaw = value("mobileNumber")
                val city = normalizeArea(value("cityMunicipality"), UNSPECIFIED_CITY)
                val barangay = normalizeArea(value("barangay"), UNSPECIFIED_BARANGAY)
                val address = value("address")
                val rawSourceStatus = value("sourceStatus")
                val nonDeliveryReason = value("nonDeliveryReason")
                val proofOfClaim = value("proofOfClaim")
                val sourceStatus = combineSourceStatus(
                    status = rawSourceStatus,
                    nonDeliveryReason = nonDeliveryReason,
                    proofOfClaim = proofOfClaim,
                )
                val inAppStatus = value("inAppStatus")
                val rtsDate = value("rtsDate")
                val dateClaimed = value("dateClaimed")
                val isAlreadyClaimed = isClaimedRecord(
                    inAppStatus = inAppStatus,
                    sourceStatus = rawSourceStatus,
                    nonDeliveryReason = nonDeliveryReason,
                    dateClaimed = dateClaimed,
                )
                val effectiveTrn = stableTrn(
                    rawTrn = rawTrn,
                    rtsNumber = rtsNumber,
                    fullName = fullName,
                    city = city,
                    barangay = barangay,
                    address = address,
                    mobileRaw = mobileRaw,
                )

                val normalizedPhone = normalizePhone(mobileRaw)
                val importedStatus = mapImportedStatuses(
                    inAppStatus = inAppStatus,
                    sourceStatus = sourceStatus,
                    dateClaimed = dateClaimed,
                )

                var isImportable = true
                val reason = when {
                    effectiveTrn.isBlank() -> {
                        isImportable = false
                        "Missing TRN"
                    }
                    fullName.isBlank() -> {
                        isImportable = false
                        "Missing Full Name"
                    }
                    isAlreadyClaimed -> {
                        isImportable = false
                        claimedSkippedCount += 1
                        "Claimed - Skipped"
                    }
                    mobileRaw.isBlank() -> {
                        noNumberCount += 1
                        "No Number - Imported"
                    }
                    normalizedPhone == null -> {
                        isImportable = false
                        invalidCount += 1
                        "Invalid Mobile Number"
                    }
                    !seenTrns.add(effectiveTrn) -> {
                        isImportable = false
                        duplicateCount += 1
                        "Duplicate TRN in file"
                    }
                    else -> "Valid"
                }

                val previewRow = CsvPreviewRow(
                    trn = if (rawTrn.isBlank()) effectiveTrn else rawTrn,
                    recordType = recordType,
                    rtsNumber = rtsNumber,
                    fullName = fullName,
                    mobileNumber = normalizedPhone ?: mobileRaw,
                    cityMunicipality = city,
                    barangay = barangay,
                    address = address,
                    sourceStatus = sourceStatus,
                    inAppStatus = inAppStatus,
                    rtsDate = rtsDate,
                    dateClaimed = dateClaimed,
                    isValid = isImportable,
                    reason = reason,
                )
                previewRows += previewRow

                if (isImportable) {
                    validRows += ValidCsvRow(
                        trn = effectiveTrn,
                        recordType = recordType,
                        rtsNumber = rtsNumber,
                        fullName = fullName,
                        mobileNumber = normalizedPhone ?: "",
                        cityMunicipality = city,
                        barangay = barangay,
                        address = address,
                        sourceStatus = sourceStatus,
                        rtsDate = rtsDate,
                        dateClaimed = dateClaimed,
                        callStatus = importedStatus.callStatus,
                        smsStatus = importedStatus.smsStatus,
                        finalStatus = importedStatus.finalStatus,
                    )
                } else if (
                    reason != "Invalid Mobile Number" &&
                    reason != "Duplicate TRN in file" &&
                    reason != "Claimed - Skipped"
                ) {
                    invalidCount += 1
                }
            }

        return ImportPreview(
            fileName = fileName,
            totalRows = previewRows.size,
            validCount = validRows.size,
            noNumberCount = noNumberCount,
            claimedSkippedCount = claimedSkippedCount,
            invalidCount = invalidCount,
            duplicateCount = duplicateCount,
            previewRows = previewRows,
            validRows = validRows,
        )
    }

    private fun canonicalHeader(header: String): String {
        val normalized = header.trim()
            .uppercase()
            .replace("_", " ")
            .replace("#", " NO")
            .replace(".", "")
            .replace("/", " ")
            .replace("-", " ")
            .replace(Regex("\\s+"), " ")
        return headerAliases[normalized] ?: normalized.replace(" ", "")
    }

    private fun detectRecordType(fileName: String, canonicalHeaders: List<String>): String {
        val lowerName = fileName.lowercase()
        if (lowerName.contains("replacement")) {
            return ClientRecordType.REPLACEMENT_NID
        }
        if (lowerName.contains("rts") || lowerName.contains("philid") || lowerName.contains("national")) {
            return ClientRecordType.RTS_NATIONAL_ID
        }

        val replacementOnlyHeaders = setOf(
            "firstName",
            "middleName",
            "lastName",
            "suffix",
            "nonDeliveryReason",
            "proofOfClaim",
        )
        return if (canonicalHeaders.any { it in replacementOnlyHeaders }) {
            ClientRecordType.REPLACEMENT_NID
        } else {
            ClientRecordType.RTS_NATIONAL_ID
        }
    }

    private fun normalizeArea(value: String, fallback: String): String {
        return value.trim()
            .replace(Regex("\\s+"), " ")
            .ifBlank { fallback }
            .uppercase()
    }

    private fun combineSourceStatus(
        status: String,
        nonDeliveryReason: String,
        proofOfClaim: String,
    ): String {
        return buildList {
            status.trim().takeIf { it.isNotBlank() }?.let { add(it) }
            nonDeliveryReason.trim()
                .takeIf { it.isNotBlank() && !it.equals(status.trim(), ignoreCase = true) }
                ?.let { add("Reason: $it") }
            proofOfClaim.trim()
                .takeIf { it.isNotBlank() }
                ?.let { add("Proof: $it") }
        }.joinToString(" | ")
    }

    private fun stableTrn(
        rawTrn: String,
        rtsNumber: String,
        fullName: String,
        city: String,
        barangay: String,
        address: String,
        mobileRaw: String,
    ): String {
        val trimmed = rawTrn.trim()
        return when {
            trimmed.isBlank() || looksScientificNotation(trimmed) -> syntheticTrn(
                rawTrn = trimmed,
                rtsNumber = rtsNumber,
                fullName = fullName,
                city = city,
                barangay = barangay,
                address = address,
                mobileRaw = mobileRaw,
            )
            else -> trimmed
        }
    }

    private fun syntheticTrn(
        rawTrn: String,
        rtsNumber: String,
        fullName: String,
        city: String,
        barangay: String,
        address: String,
        mobileRaw: String,
    ): String {
        val identity = listOf(
            rtsNumber,
            fullName,
            city,
            barangay,
            address,
            mobileRaw,
        ).joinToString(separator = "|") { value ->
            value.trim().uppercase()
        }
        val digest = identity.sha256().take(12)

        return when {
            rawTrn.isNotBlank() -> "$rawTrn#$digest"
            rtsNumber.isNotBlank() -> "RTS-NO-$rtsNumber#$digest"
            else -> "IMPORTED-$digest"
        }
    }

    private fun looksScientificNotation(value: String): Boolean {
        return value.contains("E+", ignoreCase = true) || value.contains("E-", ignoreCase = true)
    }

    private fun normalizePhone(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 11 && digits.startsWith("09") -> digits
            digits.length == 12 && digits.startsWith("639") -> "0${digits.drop(2)}"
            digits.length == 10 && digits.startsWith("9") -> "0$digits"
            else -> null
        }
    }

    private fun parseDelimitedText(text: String): List<List<String>> {
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        val delimiter = if (firstLine.contains('\t')) '\t' else ','

        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentCell = StringBuilder()
        var insideQuotes = false
        var index = 0

        while (index < text.length) {
            val char = text[index]
            when {
                char == '"' && insideQuotes && index + 1 < text.length && text[index + 1] == '"' -> {
                    currentCell.append('"')
                    index += 1
                }
                char == '"' -> insideQuotes = !insideQuotes
                char == delimiter && !insideQuotes -> {
                    currentRow += currentCell.toString()
                    currentCell.clear()
                }
                (char == '\n' || char == '\r') && !insideQuotes -> {
                    if (char == '\r' && index + 1 < text.length && text[index + 1] == '\n') {
                        index += 1
                    }
                    currentRow += currentCell.toString()
                    rows += currentRow.toList()
                    currentRow.clear()
                    currentCell.clear()
                }
                else -> currentCell.append(char)
            }
            index += 1
        }

        if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow += currentCell.toString()
            rows += currentRow.toList()
        }
        return rows
    }

    private fun mapImportedStatuses(
        inAppStatus: String,
        sourceStatus: String,
        dateClaimed: String,
    ): ImportedStatus {
        val normalized = sequenceOf(inAppStatus, sourceStatus)
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
            .uppercase()

        if (hasClaimedDate(dateClaimed) || hasClaimedStatus(normalized)) {
            return ImportedStatus(
                callStatus = CallStatus.ALREADY_CLAIMED,
                smsStatus = SmsStatus.SENT,
                finalStatus = FinalStatus.RESOLVED,
            )
        }

        return when {
            normalized.contains("WRONG") ->
                ImportedStatus(CallStatus.WRONG_NUMBER, SmsStatus.NOT_SENT, FinalStatus.INVALID_NUMBER)
            normalized.contains("NO ANSWER") ->
                ImportedStatus(CallStatus.NO_ANSWER, SmsStatus.NOT_SENT_AFTER_ATTEMPT, FinalStatus.PENDING)
            normalized.contains("MISSED") ->
                ImportedStatus(CallStatus.MISSED, SmsStatus.NOT_SENT_AFTER_ATTEMPT, FinalStatus.PENDING)
            normalized.contains("DROPPED") ->
                ImportedStatus(CallStatus.DROPPED, SmsStatus.NOT_SENT_AFTER_ATTEMPT, FinalStatus.PENDING)
            normalized.contains("UNREACHABLE") ->
                ImportedStatus(CallStatus.UNREACHABLE, SmsStatus.NOT_SENT_AFTER_ATTEMPT, FinalStatus.PENDING)
            normalized.contains("FOLLOW") || normalized.contains("CALLBACK") ->
                ImportedStatus(CallStatus.CALLBACK_LATER, SmsStatus.FOLLOW_UP, FinalStatus.FOR_FOLLOW_UP)
            normalized.contains("SMS SENT") || normalized.contains("MESSAGE SENT") ->
                ImportedStatus(CallStatus.NOT_CALLED, SmsStatus.SENT, FinalStatus.INFORMED)
            normalized.contains("ANSWERED") || normalized.contains("INFORMED") ->
                ImportedStatus(CallStatus.ANSWERED, SmsStatus.SENT, FinalStatus.INFORMED)
            normalized.contains("READY") || normalized.contains("PENDING") || normalized.contains("NOT CALLED") || normalized.isBlank() ->
                ImportedStatus(CallStatus.NOT_CALLED, SmsStatus.NOT_SENT, FinalStatus.PENDING)
            else ->
                ImportedStatus(CallStatus.NOT_CALLED, SmsStatus.NOT_SENT, FinalStatus.PENDING)
        }
    }

    private fun hasClaimedStatus(value: String): Boolean {
        return value.contains("CLAIMED") &&
            !value.contains("UNCLAIMED") &&
            !value.contains("NOT CLAIMED")
    }

    private fun isClaimedRecord(
        inAppStatus: String,
        sourceStatus: String,
        nonDeliveryReason: String,
        dateClaimed: String,
    ): Boolean {
        return hasClaimedDate(dateClaimed) ||
            sequenceOf(inAppStatus, sourceStatus, nonDeliveryReason)
                .map { it.uppercase() }
                .any(::hasClaimedStatus)
    }

    private fun hasClaimedDate(value: String): Boolean {
        val normalized = value.trim().uppercase()
        return normalized.isNotBlank() &&
            normalized !in setOf("-", "--", "N/A", "NA", "NONE", "NULL", "NOT CLAIMED", "UNCLAIMED")
    }
}

private fun String.sha256(): String {
    return MessageDigest.getInstance("SHA-256")
        .digest(toByteArray())
        .joinToString(separator = "") { byte -> "%02x".format(byte) }
}

data class CsvPreviewRow(
    val trn: String,
    val recordType: String,
    val rtsNumber: String,
    val fullName: String,
    val mobileNumber: String,
    val cityMunicipality: String,
    val barangay: String,
    val address: String,
    val sourceStatus: String,
    val inAppStatus: String,
    val rtsDate: String,
    val dateClaimed: String,
    val isValid: Boolean,
    val reason: String,
)

data class ValidCsvRow(
    val trn: String,
    val recordType: String,
    val rtsNumber: String,
    val fullName: String,
    val mobileNumber: String,
    val cityMunicipality: String,
    val barangay: String,
    val address: String,
    val sourceStatus: String,
    val rtsDate: String,
    val dateClaimed: String,
    val callStatus: String,
    val smsStatus: String,
    val finalStatus: String,
)

data class ImportPreview(
    val fileName: String,
    val totalRows: Int,
    val validCount: Int,
    val noNumberCount: Int,
    val claimedSkippedCount: Int,
    val invalidCount: Int,
    val duplicateCount: Int,
    val previewRows: List<CsvPreviewRow>,
    val validRows: List<ValidCsvRow>,
)

private data class ImportedStatus(
    val callStatus: String,
    val smsStatus: String,
    val finalStatus: String,
)
