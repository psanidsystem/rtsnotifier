package com.psacebu.rtsnotify.data.repository

import com.psacebu.rtsnotify.data.local.ActionLogDao
import com.psacebu.rtsnotify.data.local.ClientDao
import com.psacebu.rtsnotify.data.local.entity.ActionLogEntity
import com.psacebu.rtsnotify.data.local.entity.CallStatus
import com.psacebu.rtsnotify.data.local.entity.ClientEntity
import com.psacebu.rtsnotify.data.local.entity.FinalStatus
import com.psacebu.rtsnotify.data.local.entity.SimOption
import com.psacebu.rtsnotify.data.local.entity.SmsStatus
import com.psacebu.rtsnotify.util.ImportPreview
import com.psacebu.rtsnotify.util.ValidCsvRow
import kotlinx.coroutines.flow.Flow

class ClientRepository(
    private val clientDao: ClientDao,
    private val actionLogDao: ActionLogDao,
) {
    fun observeAllClients(): Flow<List<ClientEntity>> = clientDao.observeAllClients()

    fun observeClient(clientId: Long): Flow<ClientEntity?> = clientDao.observeClient(clientId)

    fun observeLogs(clientId: Long): Flow<List<ActionLogEntity>> = actionLogDao.observeLogsForClient(clientId)

    fun observeAllLogs(): Flow<List<ActionLogEntity>> = actionLogDao.observeAllLogs()

    suspend fun clientCount(): Int = clientDao.getClientCount()

    suspend fun hasClients(): Boolean = clientDao.getClientCount() > 0

    suspend fun seedDemoClientsIfEmpty() {
        if (clientDao.getClientCount() > 0) return

        val now = System.currentTimeMillis()
        clientDao.insertAll(
            listOf(
                ClientEntity(
                    trn = "RTS-2026-0001",
                    rtsNumber = "RTS-001",
                    fullName = "Juan Dela Cruz",
                    mobileNumber = "09171234567",
                    cityMunicipality = "CEBU CITY",
                    barangay = "Mabolo",
                    address = "Mabolo, Cebu City",
                    sourceStatus = "FOR DELIVERY",
                    rtsDate = "2026-03-20",
                    callStatus = CallStatus.NOT_CALLED,
                    smsStatus = SmsStatus.NOT_SENT,
                    finalStatus = FinalStatus.PENDING,
                    createdAt = now,
                    updatedAt = now,
                ),
                ClientEntity(
                    trn = "RTS-2026-0002",
                    rtsNumber = "RTS-002",
                    fullName = "Maria Santos",
                    mobileNumber = "09187654321",
                    cityMunicipality = "CEBU CITY",
                    barangay = "Mabolo",
                    address = "Mabolo, Cebu City",
                    sourceStatus = "FOR FOLLOW-UP",
                    rtsDate = "2026-03-18",
                    callStatus = CallStatus.CALLBACK_LATER,
                    smsStatus = SmsStatus.FOLLOW_UP,
                    finalStatus = FinalStatus.FOR_FOLLOW_UP,
                    notes = "Requested callback after lunch.",
                    callAttempts = 1,
                    createdAt = now,
                    updatedAt = now,
                ),
                ClientEntity(
                    trn = "RTS-2026-0003",
                    rtsNumber = "RTS-003",
                    fullName = "Pedro Reyes",
                    mobileNumber = "09194567891",
                    cityMunicipality = "CEBU CITY",
                    barangay = "Lahug",
                    address = "Lahug, Cebu City",
                    sourceStatus = "UNSUCCESSFUL CONTACT",
                    rtsDate = "2026-03-16",
                    callStatus = CallStatus.NO_ANSWER,
                    smsStatus = SmsStatus.NOT_SENT_AFTER_ATTEMPT,
                    finalStatus = FinalStatus.PENDING,
                    callAttempts = 2,
                    createdAt = now,
                    updatedAt = now,
                ),
                ClientEntity(
                    trn = "RTS-2026-0004",
                    rtsNumber = "RTS-004",
                    fullName = "Ana Villanueva",
                    mobileNumber = "09182345678",
                    cityMunicipality = "TALISAY CITY",
                    barangay = "Dumlog",
                    address = "Dumlog, Talisay City",
                    sourceStatus = "CLAIMED",
                    rtsDate = "2026-03-15",
                    dateClaimed = "2026-03-25",
                    callStatus = CallStatus.ANSWERED,
                    smsStatus = SmsStatus.SENT,
                    finalStatus = FinalStatus.INFORMED,
                    notes = "Confirmed aware and will follow up.",
                    callAttempts = 1,
                    createdAt = now,
                    updatedAt = now,
                ),
                ClientEntity(
                    trn = "RTS-2026-0005",
                    rtsNumber = "RTS-005",
                    fullName = "Rogelio Gomez",
                    mobileNumber = "09193456789",
                    cityMunicipality = "MANDAUE CITY",
                    barangay = "Centro",
                    address = "Centro, Mandaue City",
                    sourceStatus = "FOR DELIVERY",
                    rtsDate = "2026-03-19",
                    callStatus = CallStatus.NOT_CALLED,
                    smsStatus = SmsStatus.NOT_SENT,
                    finalStatus = FinalStatus.PENDING,
                    createdAt = now,
                    updatedAt = now,
                ),
            ),
        )
    }

    suspend fun importValidatedRows(preview: ImportPreview, replaceAll: Boolean): ImportResult {
        val now = System.currentTimeMillis()
        val validRows = preview.validRows

        val clientsToInsert = if (replaceAll) {
            validRows.map { row -> row.toEntity(now) }
        } else {
            val existingKeys = clientDao.getAllImportKeys().toHashSet()
            validRows
                .filter { row -> existingKeys.add(row.importKey()) }
                .map { row -> row.toEntity(now) }
        }

        if (replaceAll) {
            clientDao.clearAll()
        }
        if (clientsToInsert.isNotEmpty()) {
            clientDao.insertAll(clientsToInsert)
        }

        return ImportResult(
            totalRows = preview.totalRows,
            validRows = preview.validCount,
            importedRows = clientsToInsert.size,
            noNumberRows = preview.noNumberCount,
            claimedSkippedRows = preview.claimedSkippedCount,
            invalidRows = preview.invalidCount,
            duplicateRows = preview.duplicateCount,
            replaceAll = replaceAll,
        )
    }

    suspend fun updateCallOutcome(clientId: Long, callStatus: String, notes: String) {
        val now = System.currentTimeMillis()
        val current = clientDao.getClientById(clientId) ?: return
        val nextFinalStatus = nextFinalStatusForCall(callStatus = callStatus, currentFinalStatus = current.finalStatus)

        clientDao.updateCallOutcome(
            clientId = clientId,
            callStatus = callStatus,
            finalStatus = nextFinalStatus,
            notes = notes,
            lastCalledAt = now,
            callAttempts = current.callAttempts + 1,
            updatedAt = now,
        )

        actionLogDao.insert(
            ActionLogEntity(
                clientId = clientId,
                actionType = "CALL",
                actionValue = callStatus,
                remarks = notes,
                createdAt = now,
            ),
        )
    }

    suspend fun recordAutomaticCallOutcome(
        clientId: Long,
        callStatus: String,
        notes: String,
    ) {
        val now = System.currentTimeMillis()
        val current = clientDao.getClientById(clientId) ?: return
        val nextFinalStatus = nextFinalStatusForCall(callStatus = callStatus, currentFinalStatus = current.finalStatus)

        clientDao.updateCallOutcome(
            clientId = clientId,
            callStatus = callStatus,
            finalStatus = nextFinalStatus,
            notes = notes,
            lastCalledAt = now,
            callAttempts = current.callAttempts + 1,
            updatedAt = now,
        )

        actionLogDao.insert(
            ActionLogEntity(
                clientId = clientId,
                actionType = "CALL",
                actionValue = callStatus,
                remarks = notes,
                createdAt = now,
            ),
        )
    }

    suspend fun recordCallAttempt(
        clientId: Long,
        remarks: String = "Direct call started from the app.",
    ) {
        val now = System.currentTimeMillis()
        val current = clientDao.getClientById(clientId) ?: return

        clientDao.recordCallAttempt(
            clientId = clientId,
            lastCalledAt = now,
            callAttempts = current.callAttempts + 1,
            updatedAt = now,
        )

        actionLogDao.insert(
            ActionLogEntity(
                clientId = clientId,
                actionType = "CALL",
                actionValue = "ATTEMPTED",
                remarks = remarks,
                createdAt = now,
            ),
        )
    }

    private fun nextFinalStatusForCall(callStatus: String, currentFinalStatus: String): String {
        return when (callStatus) {
            CallStatus.ANSWERED, CallStatus.ALREADY_CLAIMED -> FinalStatus.INFORMED
            CallStatus.WRONG_NUMBER -> FinalStatus.INVALID_NUMBER
            CallStatus.CALLBACK_LATER -> FinalStatus.FOR_FOLLOW_UP
            else -> currentFinalStatus.ifBlank { FinalStatus.PENDING }
        }
    }

    suspend fun updateSmsStatus(
        clientId: Long,
        smsStatus: String,
        simPreference: String = SimOption.DEVICE_DEFAULT,
        notes: String,
    ) {
        val now = System.currentTimeMillis()
        val current = clientDao.getClientById(clientId) ?: return
        val nextFinalStatus = when (smsStatus) {
            SmsStatus.SENT -> FinalStatus.INFORMED
            SmsStatus.FOLLOW_UP -> FinalStatus.FOR_FOLLOW_UP
            else -> current.finalStatus
        }

        clientDao.updateSmsStatus(
            clientId = clientId,
            smsStatus = smsStatus,
            simPreference = simPreference,
            notes = notes,
            lastSmsAt = now,
            updatedAt = now,
        )

        if (nextFinalStatus != current.finalStatus) {
            clientDao.updateFinalStatus(
                clientId = clientId,
                finalStatus = nextFinalStatus,
                notes = notes,
                updatedAt = now,
            )
        }

        actionLogDao.insert(
            ActionLogEntity(
                clientId = clientId,
                actionType = "SMS",
                actionValue = smsStatus,
                remarks = notes,
                simUsed = simPreference,
                createdAt = now,
            ),
        )
    }

    suspend fun updateClientNotes(
        clientId: Long,
        notes: String,
    ) {
        clientDao.updateNotes(
            clientId = clientId,
            notes = notes,
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun ValidCsvRow.toEntity(now: Long): ClientEntity {
        return ClientEntity(
            trn = trn,
            recordType = recordType,
            rtsNumber = rtsNumber,
            fullName = fullName,
            mobileNumber = mobileNumber,
            cityMunicipality = cityMunicipality,
            barangay = barangay,
            address = address,
            sourceStatus = sourceStatus,
            rtsDate = rtsDate,
            dateClaimed = dateClaimed,
            callStatus = callStatus,
            smsStatus = smsStatus,
            finalStatus = finalStatus,
            createdAt = now,
            updatedAt = now,
        )
    }

    private fun ValidCsvRow.importKey(): String = "$recordType|$trn"
}

data class ImportResult(
    val totalRows: Int,
    val validRows: Int,
    val importedRows: Int,
    val noNumberRows: Int,
    val claimedSkippedRows: Int,
    val invalidRows: Int,
    val duplicateRows: Int,
    val replaceAll: Boolean,
)
