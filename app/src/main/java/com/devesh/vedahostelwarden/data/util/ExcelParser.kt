package com.devesh.vedahostelwarden.data.util

import android.content.Context
import android.net.Uri
import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.Row
import org.apache.poi.ss.usermodel.WorkbookFactory
import java.io.InputStream

data class StudentImportRow(
    val excelRowNumber: Int,
    val name: String,
    val rollNumber: String,
    val roomNumber: String,
    val floor: String,
    val phone: String = "",
    val email: String = "",
    val course: String = "B.Tech",
    val year: String = "1st Year",
    val branch: String = "General",
    val isValid: Boolean = true,
    val errorMessage: String? = null
)

data class ExcelParseResult(
    val isSuccess: Boolean,
    val rows: List<StudentImportRow>,
    val totalValidRows: Int,
    val totalInvalidRows: Int,
    val missingColumns: List<String> = emptyList(),
    val globalError: String? = null
)

object ExcelParser {

    private fun normalizeHeader(header: String): String {
        return header.trim().lowercase().replace(Regex("\\s+"), " ")
    }

    fun parseExcelFile(context: Context, fileUri: Uri): ExcelParseResult {
        val formatter = DataFormatter()
        val rowsList = mutableListOf<StudentImportRow>()

        val inputStream: InputStream? = try {
            context.contentResolver.openInputStream(fileUri)
        } catch (e: Exception) {
            return ExcelParseResult(
                isSuccess = false,
                rows = emptyList(),
                totalValidRows = 0,
                totalInvalidRows = 0,
                globalError = "Failed to open Excel file: ${e.localizedMessage}"
            )
        }

        if (inputStream == null) {
            return ExcelParseResult(
                isSuccess = false,
                rows = emptyList(),
                totalValidRows = 0,
                totalInvalidRows = 0,
                globalError = "Could not open selected file."
            )
        }

        return try {
            val workbook = WorkbookFactory.create(inputStream)
            val sheet = workbook.getSheetAt(0)
                ?: return ExcelParseResult(
                    isSuccess = false,
                    rows = emptyList(),
                    totalValidRows = 0,
                    totalInvalidRows = 0,
                    globalError = "Excel spreadsheet is empty."
                )

            val rowIterator = sheet.iterator()
            if (!rowIterator.hasNext()) {
                return ExcelParseResult(
                    isSuccess = false,
                    rows = emptyList(),
                    totalValidRows = 0,
                    totalInvalidRows = 0,
                    globalError = "Excel file is empty."
                )
            }

            // Parse Header Row
            val headerRow = rowIterator.next()
            var nameColIdx = -1
            var rollColIdx = -1
            var roomColIdx = -1
            var floorColIdx = -1
            var phoneColIdx = -1
            var emailColIdx = -1
            var courseColIdx = -1
            var yearColIdx = -1
            var branchColIdx = -1

            for (cellIdx in 0 until headerRow.lastCellNum) {
                val cell = headerRow.getCell(cellIdx) ?: continue
                val headerVal = normalizeHeader(formatter.formatCellValue(cell))

                when {
                    headerVal in listOf("name", "student name", "full name", "studentname", "fullname") -> nameColIdx = cellIdx
                    headerVal in listOf("roll number", "roll no", "rollno", "roll_number", "roll") -> rollColIdx = cellIdx
                    headerVal in listOf("room number", "room no", "roomno", "room_number", "room") -> roomColIdx = cellIdx
                    headerVal in listOf("floor", "floor number", "floor no", "floorno") -> floorColIdx = cellIdx
                    headerVal in listOf("phone", "phone number", "mobile", "mobile number", "contact") -> phoneColIdx = cellIdx
                    headerVal in listOf("email", "email address", "mail") -> emailColIdx = cellIdx
                    headerVal in listOf("course", "program", "degree") -> courseColIdx = cellIdx
                    headerVal in listOf("year", "academic year") -> yearColIdx = cellIdx
                    headerVal in listOf("branch", "department", "dept") -> branchColIdx = cellIdx
                }
            }

            val missingCols = mutableListOf<String>()
            if (nameColIdx == -1) missingCols.add("Name")
            if (rollColIdx == -1) missingCols.add("Roll Number")
            if (roomColIdx == -1) missingCols.add("Room Number")
            if (floorColIdx == -1) missingCols.add("Floor")

            if (missingCols.isNotEmpty()) {
                return ExcelParseResult(
                    isSuccess = false,
                    rows = emptyList(),
                    totalValidRows = 0,
                    totalInvalidRows = 0,
                    missingColumns = missingCols,
                    globalError = "Missing required column(s): ${missingCols.joinToString(", ")}"
                )
            }

            // Parse Data Rows
            val rollNumberOccurrences = mutableMapOf<String, Int>()

            while (rowIterator.hasNext()) {
                val row = rowIterator.next()
                val excelRowNumber = row.rowNum + 1

                if (isRowEmpty(row, formatter)) continue

                val nameVal = getCellString(row, nameColIdx, formatter)
                val rollVal = getCellString(row, rollColIdx, formatter)
                val roomVal = getCellString(row, roomColIdx, formatter)
                val floorVal = getCellString(row, floorColIdx, formatter)
                val phoneVal = getCellString(row, phoneColIdx, formatter)
                val emailVal = getCellString(row, emailColIdx, formatter)
                val courseVal = getCellString(row, courseColIdx, formatter).ifBlank { "B.Tech" }
                val yearVal = getCellString(row, yearColIdx, formatter).ifBlank { "1st Year" }
                val branchVal = getCellString(row, branchColIdx, formatter).ifBlank { "General" }

                // Row validation
                var rowError: String? = null
                if (nameVal.isBlank()) {
                    rowError = "Student Name cannot be empty"
                } else if (rollVal.isBlank()) {
                    rowError = "Roll Number cannot be empty"
                } else if (roomVal.isBlank()) {
                    rowError = "Room Number cannot be empty"
                } else if (floorVal.isBlank()) {
                    rowError = "Floor cannot be empty"
                }

                val normalizedRoll = rollVal.trim().uppercase()
                if (normalizedRoll.isNotBlank()) {
                    rollNumberOccurrences[normalizedRoll] = (rollNumberOccurrences[normalizedRoll] ?: 0) + 1
                }

                rowsList.add(
                    StudentImportRow(
                        excelRowNumber = excelRowNumber,
                        name = nameVal,
                        rollNumber = rollVal,
                        roomNumber = roomVal,
                        floor = floorVal,
                        phone = phoneVal,
                        email = emailVal,
                        course = courseVal,
                        year = yearVal,
                        branch = branchVal,
                        isValid = rowError == null,
                        errorMessage = rowError
                    )
                )
            }

            // Check duplicate roll numbers within Excel
            val finalRows = rowsList.map { row ->
                val normRoll = row.rollNumber.trim().uppercase()
                if (row.isValid && normRoll.isNotBlank() && (rollNumberOccurrences[normRoll] ?: 0) > 1) {
                    row.copy(
                        isValid = false,
                        errorMessage = "Duplicate Roll Number '$normRoll' in Excel file"
                    )
                } else row
            }

            val validCount = finalRows.count { it.isValid }
            val invalidCount = finalRows.size - validCount

            ExcelParseResult(
                isSuccess = true,
                rows = finalRows,
                totalValidRows = validCount,
                totalInvalidRows = invalidCount
            )
        } catch (e: Exception) {
            ExcelParseResult(
                isSuccess = false,
                rows = emptyList(),
                totalValidRows = 0,
                totalInvalidRows = 0,
                globalError = "Failed to parse Excel file: ${e.localizedMessage}"
            )
        } finally {
            try {
                inputStream.close()
            } catch (_: Exception) {}
        }
    }

    private fun isRowEmpty(row: Row, formatter: DataFormatter): Boolean {
        for (c in 0 until row.lastCellNum) {
            val cell = row.getCell(c) ?: continue
            val valStr = formatter.formatCellValue(cell).trim()
            if (valStr.isNotBlank()) return false
        }
        return true
    }

    private fun getCellString(row: Row, colIdx: Int, formatter: DataFormatter): String {
        if (colIdx < 0) return ""
        val cell = row.getCell(colIdx) ?: return ""
        val str = formatter.formatCellValue(cell).trim()
        return if (str.endsWith(".0")) str.substringBefore(".0") else str
    }
}
