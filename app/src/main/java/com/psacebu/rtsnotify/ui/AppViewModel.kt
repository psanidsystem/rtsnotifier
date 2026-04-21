package com.psacebu.rtsnotify.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.psacebu.rtsnotify.data.local.entity.ActionLogEntity
import com.psacebu.rtsnotify.data.local.entity.ClientEntity
import com.psacebu.rtsnotify.data.repository.ClientRepository
import com.psacebu.rtsnotify.data.repository.ImportResult
import com.psacebu.rtsnotify.util.CsvImportParser
import com.psacebu.rtsnotify.util.DEFAULT_CLAIM_SMS_TEMPLATE
import com.psacebu.rtsnotify.util.DEFAULT_REPLACEMENT_SMS_TEMPLATE
import com.psacebu.rtsnotify.util.DriveCsvFile
import com.psacebu.rtsnotify.util.ImportPreview
import com.psacebu.rtsnotify.util.defaultDriveCsvFiles
import com.psacebu.rtsnotify.util.downloadDriveCsvFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

class AppViewModel(
    private val repository: ClientRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()
    private var initialDataRequested = false

    val clients: StateFlow<List<ClientEntity>> = repository.observeAllClients()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val actionLogs: StateFlow<List<ActionLogEntity>> = repository.observeAllLogs()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val chromeState: StateFlow<AppChromeState> = _uiState
        .map { AppChromeState(activeCaller = it.activeCaller) }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppChromeState(),
        )

    val communicationState: StateFlow<CommunicationState> = _uiState
        .map {
            CommunicationState(
                activeCaller = it.activeCaller,
                defaultRtsMessageTemplate = it.defaultRtsMessageTemplate,
                defaultReplacementMessageTemplate = it.defaultReplacementMessageTemplate,
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CommunicationState(),
        )

    val clientListSettings: StateFlow<ClientListSettings> = _uiState
        .map {
            ClientListSettings(
                searchQuery = it.searchQuery,
                selectedCity = it.selectedCity,
                selectedBarangay = it.selectedBarangay,
                selectedCallStatus = it.selectedCallStatus,
                activeCaller = it.activeCaller,
                defaultRtsMessageTemplate = it.defaultRtsMessageTemplate,
                defaultReplacementMessageTemplate = it.defaultReplacementMessageTemplate,
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ClientListSettings(),
        )

    fun ensureInitialData(
        @Suppress("UNUSED_PARAMETER") context: Context,
    ) {
        if (initialDataRequested) return
        initialDataRequested = true
    }

    fun previewImport(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, importError = null) }
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        CsvImportParser.parse(
                            inputStream = inputStream,
                            fileName = uri.lastPathSegment ?: "selected.csv",
                        )
                    } ?: error("Unable to open CSV file.")
                }
            }.onSuccess { preview ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        importPreview = preview,
                        lastImportResult = null,
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        importError = throwable.message ?: "Import preview failed.",
                    )
                }
            }
        }
    }

    fun previewDriveImport(file: DriveCsvFile) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, importError = null) }
            runCatching {
                withContext(Dispatchers.IO) {
                    val csvBytes = downloadDriveCsvFile(file)
                    ByteArrayInputStream(csvBytes).use { inputStream ->
                        CsvImportParser.parse(
                            inputStream = inputStream,
                            fileName = file.name,
                        )
                    }
                }
            }.onSuccess { preview ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        importPreview = preview,
                        lastImportResult = null,
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        importError = throwable.message ?: "Drive import preview failed.",
                    )
                }
            }
        }
    }

    fun confirmImport(replaceAll: Boolean) {
        val preview = _uiState.value.importPreview ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, importError = null) }
            runCatching {
                withContext(Dispatchers.IO) {
                    repository.importValidatedRows(preview, replaceAll)
                }
            }.onSuccess { result ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        lastImportResult = result,
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        importError = throwable.message ?: "Import failed.",
                    )
                }
            }
        }
    }

    fun updateCallStatus(clientId: Long, callStatus: String, notes: String) {
        viewModelScope.launch {
            repository.updateCallOutcome(clientId, callStatus, notes)
        }
    }

    fun recordCallAttempt(
        clientId: Long,
        remarks: String = "Direct call started from the app.",
    ) {
        viewModelScope.launch {
            repository.recordCallAttempt(clientId, remarks)
        }
    }

    fun updateSmsStatus(
        clientId: Long,
        smsStatus: String,
        notes: String,
    ) {
        viewModelScope.launch {
            repository.updateSmsStatus(clientId, smsStatus, notes = notes)
        }
    }

    fun updateClientNotes(
        clientId: Long,
        notes: String,
    ) {
        viewModelScope.launch {
            repository.updateClientNotes(clientId, notes)
        }
    }

    fun updateSearchQuery(value: String) {
        _uiState.update { it.copy(searchQuery = value) }
    }

    fun updateSelectedCity(value: String?) {
        _uiState.update { it.copy(selectedCity = value, selectedBarangay = null) }
    }

    fun updateSelectedBarangay(value: String?) {
        _uiState.update { it.copy(selectedBarangay = value) }
    }

    fun updateSelectedCallStatus(value: String?) {
        _uiState.update { it.copy(selectedCallStatus = value) }
    }

    fun updateDefaultMessageTemplate(idType: String, value: String) {
        _uiState.update {
            if (idType == CallerIdType.REPLACEMENT_NID) {
                it.copy(defaultReplacementMessageTemplate = value)
            } else {
                it.copy(defaultRtsMessageTemplate = value)
            }
        }
    }

    fun updateActiveCaller(value: CallerProfile) {
        _uiState.update { it.copy(activeCaller = value) }
    }

    fun clearImportPreview() {
        _uiState.update {
            it.copy(
                importPreview = null,
                lastImportResult = null,
                importError = null,
            )
        }
    }

    fun clientFlow(clientId: Long) = repository.observeClient(clientId)

    fun clientLogsFlow(clientId: Long) = repository.observeLogs(clientId)
}

data class AppUiState(
    val isBusy: Boolean = false,
    val importPreview: ImportPreview? = null,
    val driveCsvFiles: List<DriveCsvFile> = defaultDriveCsvFiles(),
    val lastImportResult: ImportResult? = null,
    val importError: String? = null,
    val searchQuery: String = "",
    val selectedCity: String? = null,
    val selectedBarangay: String? = null,
    val selectedCallStatus: String? = null,
    val defaultRtsMessageTemplate: String = DEFAULT_CLAIM_SMS_TEMPLATE.trim(),
    val defaultReplacementMessageTemplate: String = DEFAULT_REPLACEMENT_SMS_TEMPLATE.trim(),
    val activeCaller: CallerProfile? = null,
)

data class AppChromeState(
    val activeCaller: CallerProfile? = null,
)

data class CommunicationState(
    val activeCaller: CallerProfile? = null,
    val defaultRtsMessageTemplate: String = DEFAULT_CLAIM_SMS_TEMPLATE.trim(),
    val defaultReplacementMessageTemplate: String = DEFAULT_REPLACEMENT_SMS_TEMPLATE.trim(),
)

data class ClientListSettings(
    val searchQuery: String = "",
    val selectedCity: String? = null,
    val selectedBarangay: String? = null,
    val selectedCallStatus: String? = null,
    val activeCaller: CallerProfile? = null,
    val defaultRtsMessageTemplate: String = DEFAULT_CLAIM_SMS_TEMPLATE.trim(),
    val defaultReplacementMessageTemplate: String = DEFAULT_REPLACEMENT_SMS_TEMPLATE.trim(),
)
