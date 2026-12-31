package com.devesh.vedahostelwarden.data.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.devesh.vedahostelwarden.data.model.AttendanceRecord
import com.devesh.vedahostelwarden.data.model.AttendanceStatus
import com.devesh.vedahostelwarden.data.model.SessionType
import com.devesh.vedahostelwarden.data.model.Student
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object AttendancePdfGenerator {

    private const val IST_ZONE_ID = "Asia/Kolkata"
    private const val MAX_ROWS_PER_PAGE = 24

    fun generateMonthlyRegister(
        context: Context,
        hostelName: String,
        year: Int,
        month: Int, // 1-12
        students: List<Student>,
        records: List<AttendanceRecord>
    ): File {
        require(month in 1..12) { "Month must be between 1 and 12" }
        val pdfDoc = PdfDocument()

        try {
            // A4 Landscape: width = 842, height = 595 points
            val pageWidth = 842
            val pageHeight = 595

            val istZone = TimeZone.getTimeZone(IST_ZONE_ID)
            val cal = Calendar.getInstance(istZone)
            cal.clear()
            cal.set(year, month - 1, 1, 0, 0, 0)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

            val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.US).apply {
                timeZone = istZone
            }
            val monthTitle = monthFormat.format(cal.time).uppercase(Locale.US)

            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = istZone
            }

            val dateStrs = mutableListOf<String>()
            val dayLabels = mutableListOf<String>()
            for (day in 1..daysInMonth) {
                cal.clear()
                cal.set(year, month - 1, day, 0, 0, 0)
                dateStrs.add(dateFormat.format(cal.time))
                dayLabels.add(String.format(Locale.US, "%02d", day))
            }

            val sortedStudents = students.sortedWith(
                compareBy(
                    { RoomUtils.normalizeRoomNumber(it.roomNumber).ifBlank { "ZZZ" } },
                    { it.fullName.lowercase(Locale.US) }
                )
            )
            // Deterministic lookup by (sessionId, studentId) so duplicate records cannot distort counts.
            val recordMap = records
                .filter { it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.ABSENT }
                .associateBy { Pair(it.sessionId, it.studentId) }

            // Paints
            val paintTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 16f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val paintSubtitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 11f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val paintHeaderCell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 6.5f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val paintCell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 6.5f
                textAlign = Paint.Align.CENTER
            }
            val paintCellLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 7f
                textAlign = Paint.Align.LEFT
            }
            val paintGrid = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 0.5f
                style = Paint.Style.STROKE
            }
            val paintHeaderBg = Paint().apply {
                color = Color.rgb(230, 235, 245)
                style = Paint.Style.FILL
            }
            val paintFooter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 7.5f
            }

            fun fitText(text: String, paint: Paint, width: Float): String {
                if (paint.measureText(text) <= width) return text
                val ellipsis = "…"
                val length = paint.breakText(text, true, (width - paint.measureText(ellipsis)).coerceAtLeast(0f), null)
                return text.take(length) + ellipsis
            }
            val totalPages = 2 * ((sortedStudents.size + MAX_ROWS_PER_PAGE - 1) / MAX_ROWS_PER_PAGE).coerceAtLeast(1)
            var pageNumber = 1
            val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).apply { timeZone = istZone }.format(Date())

            fun drawSessionPages(sessionType: SessionType) {
                val chunks = if (sortedStudents.isEmpty()) {
                    listOf(emptyList())
                } else {
                    sortedStudents.chunked(MAX_ROWS_PER_PAGE)
                }

                val monthSessionIds = dateStrs.map { SessionResolver.generateSessionId(it, sessionType) }.toSet()
                val monthStudentIds = sortedStudents.map { it.studentId }.toSet()
                val monthlyPresentTotal = recordMap.values.count {
                    it.sessionId in monthSessionIds && it.studentId in monthStudentIds && it.status == AttendanceStatus.PRESENT
                }
                val monthlyAbsentTotal = recordMap.values.count {
                    it.sessionId in monthSessionIds && it.studentId in monthStudentIds && it.status == AttendanceStatus.ABSENT
                }

                for ((chunkIdx, studentChunk) in chunks.withIndex()) {
                    val visiblePageNumber = pageNumber++
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, visiblePageNumber).create()
                    val page = pdfDoc.startPage(pageInfo)
                    val canvas: Canvas = page.canvas

                    // Header
                    canvas.drawText(fitText(hostelName.ifBlank { "VEDA HOSTEL" }, paintTitle, pageWidth - 40f), pageWidth / 2f, 26f, paintTitle)
                    canvas.drawText(monthTitle, pageWidth / 2f, 40f, paintSubtitle)
                    val pageSuffix = if (chunks.size > 1) " (Page ${chunkIdx + 1}/${chunks.size})" else ""
                    canvas.drawText("${sessionType.name} ATTENDANCE$pageSuffix", pageWidth / 2f, 54f, paintSubtitle)
                    canvas.drawText("Generated: $generatedAt IST  |  Page $visiblePageNumber of $totalPages", 20f, 68f, paintFooter)

                    // Table dimensions
                    val startX = 20f
                    val startY = 80f
                    val totalWidth = pageWidth - 40f
                    val nameColWidth = 150f
                    val roomColWidth = 40f
                    val summaryColWidth = 22f
                    val summaryTotalWidth = summaryColWidth * 3f // P, A, %
                    val daysWidth = totalWidth - nameColWidth - roomColWidth - summaryTotalWidth
                    val colWidth = daysWidth / daysInMonth.toFloat()

                    val availableHeight = pageHeight - startY - 65f
                    val numRows = studentChunk.size.coerceAtLeast(1) + 1
                    val rowHeight = (availableHeight / numRows.toFloat()).coerceIn(14f, 17.5f)

                    // Header Row
                    canvas.drawRect(startX, startY, startX + totalWidth, startY + rowHeight, paintHeaderBg)
                    canvas.drawRect(startX, startY, startX + totalWidth, startY + rowHeight, paintGrid)

                    canvas.drawText("Student name", startX + 4f, startY + rowHeight * 0.68f, paintCellLeft)
                    canvas.drawLine(startX + nameColWidth, startY, startX + nameColWidth, startY + rowHeight, paintGrid)

                    canvas.drawText("Room", startX + nameColWidth + roomColWidth / 2f, startY + rowHeight * 0.68f, paintHeaderCell)
                    canvas.drawLine(startX + nameColWidth + roomColWidth, startY, startX + nameColWidth + roomColWidth, startY + rowHeight, paintGrid)
                    for (i in 0 until daysInMonth) {
                        val colX = startX + nameColWidth + roomColWidth + (i * colWidth)
                        canvas.drawText(dayLabels[i], colX + colWidth / 2f, startY + rowHeight * 0.68f, paintHeaderCell)
                        canvas.drawLine(colX + colWidth, startY, colX + colWidth, startY + rowHeight, paintGrid)
                    }

                    val summaryStartX = startX + nameColWidth + roomColWidth + daysWidth
                    canvas.drawText("P", summaryStartX + summaryColWidth * 0.5f, startY + rowHeight * 0.68f, paintHeaderCell)
                    canvas.drawLine(summaryStartX + summaryColWidth, startY, summaryStartX + summaryColWidth, startY + rowHeight, paintGrid)
                    canvas.drawText("A", summaryStartX + summaryColWidth * 1.5f, startY + rowHeight * 0.68f, paintHeaderCell)
                    canvas.drawLine(summaryStartX + summaryColWidth * 2f, startY, summaryStartX + summaryColWidth * 2f, startY + rowHeight, paintGrid)
                    canvas.drawText("%", summaryStartX + summaryColWidth * 2.5f, startY + rowHeight * 0.68f, paintHeaderCell)

                    // Student Rows
                    var currentY = startY + rowHeight
                    for (student in studentChunk) {
                        canvas.drawRect(startX, currentY, startX + totalWidth, currentY + rowHeight, paintGrid)

                        val roomLabel = student.roomNumber.ifBlank { "N/A" }
                        canvas.drawText(fitText(student.fullName, paintCellLeft, nameColWidth - 8f), startX + 4f, currentY + rowHeight * 0.68f, paintCellLeft)
                        canvas.drawText(fitText(roomLabel, paintCell, roomColWidth - 4f), startX + nameColWidth + roomColWidth / 2f, currentY + rowHeight * 0.68f, paintCell)
                        canvas.drawLine(startX + nameColWidth + roomColWidth, currentY, startX + nameColWidth + roomColWidth, currentY + rowHeight, paintGrid)
                        canvas.drawLine(startX + nameColWidth, currentY, startX + nameColWidth, currentY + rowHeight, paintGrid)

                        var presentTotal = 0
                        var absentTotal = 0

                        for (i in 0 until daysInMonth) {
                            val sessionId = SessionResolver.generateSessionId(dateStrs[i], sessionType)
                            val record = recordMap[Pair(sessionId, student.studentId)]
                            val symbol = when (record?.status) {
                                AttendanceStatus.PRESENT -> {
                                    presentTotal++
                                    "P"
                                }
                                AttendanceStatus.ABSENT -> {
                                    absentTotal++
                                    "A"
                                }
                                else -> "—"
                            }
                            val colX = startX + nameColWidth + roomColWidth + (i * colWidth)
                            canvas.drawText(symbol, colX + colWidth / 2f, currentY + rowHeight * 0.68f, paintCell)
                            canvas.drawLine(colX + colWidth, currentY, colX + colWidth, currentY + rowHeight, paintGrid)
                        }

                        val markedTotal = presentTotal + absentTotal
                        val pctText = if (markedTotal > 0) "${(presentTotal * 100) / markedTotal}%" else "—"
                        canvas.drawText("$presentTotal", summaryStartX + summaryColWidth * 0.5f, currentY + rowHeight * 0.68f, paintCell)
                        canvas.drawLine(summaryStartX + summaryColWidth, currentY, summaryStartX + summaryColWidth, currentY + rowHeight, paintGrid)
                        canvas.drawText("$absentTotal", summaryStartX + summaryColWidth * 1.5f, currentY + rowHeight * 0.68f, paintCell)
                        canvas.drawLine(summaryStartX + summaryColWidth * 2f, currentY, summaryStartX + summaryColWidth * 2f, currentY + rowHeight, paintGrid)
                        canvas.drawText(pctText, summaryStartX + summaryColWidth * 2.5f, currentY + rowHeight * 0.68f, paintCell)

                        currentY += rowHeight
                    }

                    if (studentChunk.isEmpty()) {
                        canvas.drawText("No students in this register.", startX + 4f, currentY + rowHeight * 0.68f, paintCellLeft)
                    }
                    // Footer and institutional sign-off space
                    val monthlyMarked = monthlyPresentTotal + monthlyAbsentTotal
                    val attendanceRate = if (monthlyMarked > 0) "${(monthlyPresentTotal * 100) / monthlyMarked}%" else "—"
                    canvas.drawText("Monthly summary: Present $monthlyPresentTotal  |  Absent $monthlyAbsentTotal  |  Attendance $attendanceRate", startX, pageHeight - 40f, paintFooter)
                    val legend = "Legend: P = Present | A = Absent | — = Not Marked | Timezone: Asia/Kolkata | % = P / (P + A)"
                    canvas.drawText(legend, startX, pageHeight - 12f, paintFooter)
                    canvas.drawText("VEDA Smart Hostel  •  Monthly Attendance Register", startX, pageHeight - 28f, paintFooter)
                    canvas.drawText("Warden signature: __________________________", pageWidth - 235f, pageHeight - 28f, paintFooter)

                    pdfDoc.finishPage(page)
                }
            }

            drawSessionPages(SessionType.MORNING)
            drawSessionPages(SessionType.EVENING)

            val fileName = String.format(Locale.US, "VEDA_Attendance_%02d_%d.pdf", month, year)
            val file = File(context.cacheDir, fileName)
            FileOutputStream(file).use { out ->
                pdfDoc.writeTo(out)
            }
            return file
        } finally {
            pdfDoc.close()
        }
    }
}
