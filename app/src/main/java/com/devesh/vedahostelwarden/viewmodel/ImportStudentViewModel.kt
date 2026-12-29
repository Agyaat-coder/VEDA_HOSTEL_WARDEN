package com.devesh.vedahostelwarden.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devesh.vedahostelwarden.data.model.ActivationKeyInfo
import com.devesh.vedahostelwarden.data.repository.LocalFirstStudentRepository
import com.devesh.vedahostelwarden.data.repository.RepositoryProvider
import com.devesh.vedahostelwarden.data.util.ExcelParseResult
import com.devesh.vedahostelwarden.data.util.ExcelParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ImportStudentViewModel(
    private val studentRepo: LocalFirstStudentRepository = RepositoryProvider.studentRepository
) : ViewModel() {

    private val _selectedFileUri = MutableStateFlow<Uri?>(null)
    val selectedFileUri: StateFlow<Uri?> = _selectedFileUri.asStateFlow()

    private val _selectedFileName = MutableStateFlow<String?>(null)
    val selectedFileName: StateFlow<String?> = _selectedFileName.asStateFlow()

    private val _parseResult = MutableStateFlow<ExcelParseResult?>(null)
    val parseResult: StateFlow<ExcelParseResult?> = _parseResult.asStateFlow()

    private val _isParsing = MutableStateFlow(false)
    val isParsing: StateFlow<Boolean> = _isParsing.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _importProgressText = MutableStateFlow("")
    val importProgressText: StateFlow<String> = _importProgressText.asStateFlow()

    private val _importSuccessKeys = MutableStateFlow<List<ActivationKeyInfo>?>(null)
    val importSuccessKeys: StateFlow<List<ActivationKeyInfo>?> = _importSuccessKeys.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun selectAndParseExcelFile(context: Context, uri: Uri, fileName: String? = null) {
        _selectedFileUri.value = uri
        _selectedFileName.value = fileName ?: "selected_file.xlsx"
        _errorMessage.value = null
        _parseResult.value = null
        _isParsing.value = true

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ExcelParser.parseExcelFile(context, uri)
            }
            val configuredRooms = RepositoryProvider.hostelRepository.rooms.value
            val validatedRows = result.rows.map { row ->
                if (row.isValid) {
                    val norm = com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(row.roomNumber)
                    val matchedRoom = configuredRooms.find { com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(it.roomNumber) == norm }
                    if (matchedRoom == null) {
                        row.copy(
                            isValid = false,
                            errorMessage = "Room '${row.roomNumber}' is not configured for this hostel."
                        )
                    } else {
                        row.copy(roomNumber = matchedRoom.roomNumber, floor = matchedRoom.floor)
                    }
                } else row
            }
            val validCount = validatedRows.count { it.isValid }
            val invalidCount = validatedRows.size - validCount
            val finalResult = result.copy(rows = validatedRows, totalValidRows = validCount, totalInvalidRows = invalidCount)

            _isParsing.value = false
            _parseResult.value = finalResult
            if (!finalResult.isSuccess || finalResult.totalInvalidRows > 0) {
                _errorMessage.value = finalResult.globalError ?: "Excel file contains ${finalResult.totalInvalidRows} invalid row(s)."
            }
        }
    }

    fun confirmAndImportStudents(
        context: Context,
        onSuccess: (List<ActivationKeyInfo>) -> Unit,
        onError: (String) -> Unit
    ) {
        val result = _parseResult.value
        if (result == null || !result.isSuccess || result.rows.isEmpty()) {
            onError("No valid student rows to import.")
            return
        }

        if (result.totalInvalidRows > 0) {
            onError("Please fix all invalid rows in Excel before importing.")
            return
        }

        val validRows = result.rows.filter { it.isValid }
        if (validRows.isEmpty()) {
            onError("No valid student rows found.")
            return
        }

        _isImporting.value = true
        _importProgressText.value = "Checking student roll numbers in database..."
        _errorMessage.value = null

        viewModelScope.launch {
            _importProgressText.value = "Creating student records and activation keys for ${validRows.size} students..."
            val importRes = withContext(Dispatchers.IO) {
                studentRepo.importStudentsFromExcel(context, validRows)
            }
            _isImporting.value = false

            importRes.onSuccess { generatedKeys ->
                _importSuccessKeys.value = generatedKeys
                onSuccess(generatedKeys)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to import students."
                _errorMessage.value = msg
                onError(msg)
            }
        }
    }

    fun clearImportState() {
        _selectedFileUri.value = null
        _selectedFileName.value = null
        _parseResult.value = null
        _isParsing.value = false
        _isImporting.value = false
        _importProgressText.value = ""
        _importSuccessKeys.value = null
        _errorMessage.value = null
    }
}
