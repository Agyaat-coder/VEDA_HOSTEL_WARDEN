package com.devesh.vedahostelwarden.data.util

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileOutputStream

object StudentTemplateGenerator {

    fun generateAndShareTemplate(context: Context) {
        try {
            val workbook = XSSFWorkbook()
            val sheet = workbook.createSheet("Students")

            // Headers matching ExcelParser
            val headers = listOf("Student Name", "Roll Number", "Room Number", "Floor", "Phone Number", "Email", "Course", "Branch", "Academic Year")
            val headerRow = sheet.createRow(0)
            for ((idx, header) in headers.withIndex()) {
                val cell = headerRow.createCell(idx)
                cell.setCellValue(header)
            }

            // Example rows
            val examples = listOf(
                listOf("Aarav Sharma", "VEDA1001", "101", "Floor 1", "9876543201", "aarav.sharma@example.com", "B.Tech", "CSE", "1st Year"),
                listOf("Ananya Singh", "VEDA1002", "102", "Floor 1", "9876543202", "ananya.singh@example.com", "B.Tech", "CSE", "1st Year")
            )

            for ((rowIdx, ex) in examples.withIndex()) {
                val row = sheet.createRow(rowIdx + 1)
                for ((colIdx, value) in ex.withIndex()) {
                    row.createCell(colIdx).setCellValue(value)
                }
            }

            for (i in headers.indices) {
                val maxLength = maxOf(headers[i].length, 15)
                sheet.setColumnWidth(i, (maxLength + 4) * 256)
            }

            val file = File(context.cacheDir, "VEDA_Student_Import_Template.xlsx")
            val outputStream = FileOutputStream(file)
            workbook.write(outputStream)
            outputStream.close()
            workbook.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Download / Share Excel Template").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to generate template: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
