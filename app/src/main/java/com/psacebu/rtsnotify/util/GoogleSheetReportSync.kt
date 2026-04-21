package com.psacebu.rtsnotify.util

import com.psacebu.rtsnotify.data.local.entity.ActionLogEntity
import com.psacebu.rtsnotify.data.local.entity.CallStatus
import com.psacebu.rtsnotify.data.local.entity.ClientEntity
import com.psacebu.rtsnotify.data.local.entity.FinalStatus
import com.psacebu.rtsnotify.data.local.entity.SmsStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.time.Instant

data class GoogleSheetReportPayload(
    val syncToken: String,
    val syncBatchId: String,
    val generatedAt: String,
    val activityRows: List<GoogleSheetActivityRow>,
    val citySummaries: List<GoogleSheetCitySummary>,
)

data class GoogleSheetActivityRow(
    val syncBatchId: String,
    val syncedAt: String,
    val latestActivityAt: String,
    val clientId: Long,
    val trn: String,
    val rtsNumber: String,
    val recordType: String,
    val fullName: String,
    val mobileNumber: String,
    val cityMunicipality: String,
    val barangay: String,
    val address: String,
    val sourceStatus: String,
    val callStatus: String,
    val callAttempts: Int,
    val lastCalledAt: String,
    val smsStatus: String,
    val lastSmsAt: String,
    val finalStatus: String,
    val simPreference: String,
    val notes: String,
    val activityType: String,
    val activityCount: Int,
    val latestActionType: String,
    val latestActionValue: String,
    val latestActionRemarks: String,
)

data class GoogleSheetCitySummary(
    val syncBatchId: String,
    val syncedAt: String,
    val recordType: String,
    val cityMunicipality: String,
    val activeClients: Int,
    val callActivities: Int,
    val smsActivities: Int,
    val calledClients: Int,
    val answered: Int,
    val wrongNumber: Int,
    val smsSent: Int,
    val forFollowUp: Int,
    val latestActivityAt: String,
)

data class GoogleSheetSyncResult(
    val activityRows: Int,
    val citySummaries: Int,
    val responseBody: String,
)

fun buildGoogleSheetReportPayload(
    clients: List<ClientEntity>,
    actionLogs: List<ActionLogEntity>,
    syncToken: String,
): GoogleSheetReportPayload {
    val generatedAtMillis = System.currentTimeMillis()
    val generatedAt = generatedAtMillis.toIsoString()
    val syncBatchId = "RTS-$generatedAtMillis"
    val logsByClient = actionLogs.groupBy { it.clientId }

    val activityRows = clients
        .filter { client -> logsByClient[client.id].orEmpty().isNotEmpty() }
        .sortedWith(
            compareBy<ClientEntity> { it.recordType.uppercase() }
                .thenBy { it.cityMunicipality.uppercase() }
                .thenBy { it.barangay.uppercase() }
                .thenBy { it.fullName.uppercase() },
        )
        .map { client ->
            val clientLogs = logsByClient[client.id].orEmpty()
            val latestLog = clientLogs.maxByOrNull { it.createdAt }
            client.toActivityRow(
                syncBatchId = syncBatchId,
                syncedAt = generatedAt,
                clientLogs = clientLogs,
                latestLog = latestLog,
            )
        }

    val citySummaries = activityRows
        .groupBy { row -> row.recordType to row.cityMunicipality }
        .map { (key, rows) ->
            val (recordType, city) = key
            GoogleSheetCitySummary(
                syncBatchId = syncBatchId,
                syncedAt = generatedAt,
                recordType = recordType,
                cityMunicipality = city,
                activeClients = rows.size,
                callActivities = rows.count { it.activityType.contains("CALL") },
                smsActivities = rows.count { it.activityType.contains("SMS") },
                calledClients = rows.count { it.callAttempts > 0 || it.callStatus != CallStatus.NOT_CALLED },
                answered = rows.count { it.callStatus == CallStatus.ANSWERED },
                wrongNumber = rows.count { it.callStatus == CallStatus.WRONG_NUMBER },
                smsSent = rows.count { it.smsStatus == SmsStatus.SENT },
                forFollowUp = rows.count {
                    it.finalStatus == FinalStatus.FOR_FOLLOW_UP ||
                        it.callStatus == CallStatus.CALLBACK_LATER ||
                        it.smsStatus == SmsStatus.FOLLOW_UP
                },
                latestActivityAt = rows.maxOfOrNull { it.latestActivityAt }.orEmpty(),
            )
        }
        .sortedWith(
            compareBy<GoogleSheetCitySummary> { it.recordType.uppercase() }
                .thenBy { it.cityMunicipality.uppercase() },
        )

    return GoogleSheetReportPayload(
        syncToken = syncToken,
        syncBatchId = syncBatchId,
        generatedAt = generatedAt,
        activityRows = activityRows,
        citySummaries = citySummaries,
    )
}

suspend fun syncGoogleSheetReport(
    endpointUrl: String,
    payload: GoogleSheetReportPayload,
): GoogleSheetSyncResult = withContext(Dispatchers.IO) {
    val trimmedEndpoint = endpointUrl.trim()
    require(trimmedEndpoint.isNotBlank()) { "Google Sheet web app URL is not configured." }

    val bodyBytes = payload.toJson().toString().toByteArray(StandardCharsets.UTF_8)
    val connection = (URL(trimmedEndpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15_000
        readTimeout = 30_000
        doOutput = true
        instanceFollowRedirects = true
        setRequestProperty("Accept", "application/json")
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
    }

    try {
        connection.outputStream.use { output ->
            output.write(bodyBytes)
        }

        val responseCode = connection.responseCode
        val responseBody = if (responseCode in 200..299) {
            connection.inputStream.bufferedReader().use { it.readText() }
        } else {
            connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        }

        if (responseCode !in 200..299) {
            error("Sheet sync failed ($responseCode): ${responseBody.take(240)}")
        }

        val responseJson = runCatching {
            responseBody.takeIf { it.trim().startsWith("{") }?.let(::JSONObject)
        }.getOrNull()
        if (responseJson?.optBoolean("ok", true) == false) {
            error(responseJson.optString("error", "Google Sheet rejected the sync."))
        }

        GoogleSheetSyncResult(
            activityRows = payload.activityRows.size,
            citySummaries = payload.citySummaries.size,
            responseBody = responseBody,
        )
    } finally {
        connection.disconnect()
    }
}

private fun ClientEntity.toActivityRow(
    syncBatchId: String,
    syncedAt: String,
    clientLogs: List<ActionLogEntity>,
    latestLog: ActionLogEntity?,
): GoogleSheetActivityRow {
    val actionTypes = clientLogs.map { it.actionType.uppercase() }.toSet()
    val activityType = when {
        "CALL" in actionTypes && "SMS" in actionTypes -> "CALL + SMS"
        "CALL" in actionTypes -> "CALL"
        "SMS" in actionTypes -> "SMS"
        else -> latestLog?.actionType.orEmpty()
    }

    return GoogleSheetActivityRow(
        syncBatchId = syncBatchId,
        syncedAt = syncedAt,
        latestActivityAt = latestLog?.createdAt.toIsoString(),
        clientId = id,
        trn = trn,
        rtsNumber = rtsNumber,
        recordType = recordType,
        fullName = fullName,
        mobileNumber = mobileNumber,
        cityMunicipality = cityMunicipality,
        barangay = barangay,
        address = address,
        sourceStatus = sourceStatus,
        callStatus = callStatus,
        callAttempts = callAttempts,
        lastCalledAt = lastCalledAt.toIsoString(),
        smsStatus = smsStatus,
        lastSmsAt = lastSmsAt.toIsoString(),
        finalStatus = finalStatus,
        simPreference = simPreference,
        notes = notes,
        activityType = activityType,
        activityCount = clientLogs.size,
        latestActionType = latestLog?.actionType.orEmpty(),
        latestActionValue = latestLog?.actionValue.orEmpty(),
        latestActionRemarks = latestLog?.remarks.orEmpty(),
    )
}

private fun GoogleSheetReportPayload.toJson(): JSONObject {
    return JSONObject()
        .put("syncToken", syncToken)
        .put("syncBatchId", syncBatchId)
        .put("generatedAt", generatedAt)
        .put("activityRows", JSONArray().also { rows ->
            activityRows.forEach { rows.put(it.toJson()) }
        })
        .put("citySummaries", JSONArray().also { rows ->
            citySummaries.forEach { rows.put(it.toJson()) }
        })
}

private fun GoogleSheetActivityRow.toJson(): JSONObject {
    return JSONObject()
        .put("syncBatchId", syncBatchId)
        .put("syncedAt", syncedAt)
        .put("latestActivityAt", latestActivityAt)
        .put("clientId", clientId)
        .put("trn", trn)
        .put("rtsNumber", rtsNumber)
        .put("recordType", recordType)
        .put("fullName", fullName)
        .put("mobileNumber", mobileNumber)
        .put("cityMunicipality", cityMunicipality)
        .put("barangay", barangay)
        .put("address", address)
        .put("sourceStatus", sourceStatus)
        .put("callStatus", callStatus)
        .put("callAttempts", callAttempts)
        .put("lastCalledAt", lastCalledAt)
        .put("smsStatus", smsStatus)
        .put("lastSmsAt", lastSmsAt)
        .put("finalStatus", finalStatus)
        .put("simPreference", simPreference)
        .put("notes", notes)
        .put("activityType", activityType)
        .put("activityCount", activityCount)
        .put("latestActionType", latestActionType)
        .put("latestActionValue", latestActionValue)
        .put("latestActionRemarks", latestActionRemarks)
}

private fun GoogleSheetCitySummary.toJson(): JSONObject {
    return JSONObject()
        .put("syncBatchId", syncBatchId)
        .put("syncedAt", syncedAt)
        .put("recordType", recordType)
        .put("cityMunicipality", cityMunicipality)
        .put("activeClients", activeClients)
        .put("callActivities", callActivities)
        .put("smsActivities", smsActivities)
        .put("calledClients", calledClients)
        .put("answered", answered)
        .put("wrongNumber", wrongNumber)
        .put("smsSent", smsSent)
        .put("forFollowUp", forFollowUp)
        .put("latestActivityAt", latestActivityAt)
}

private fun Long?.toIsoString(): String {
    return this?.let { Instant.ofEpochMilli(it).toString() }.orEmpty()
}
