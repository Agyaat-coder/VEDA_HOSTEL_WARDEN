package com.devesh.vedahostelwarden.ui.screens.students

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devesh.vedahostelwarden.data.model.ActivationKeyInfo
import com.devesh.vedahostelwarden.data.util.StudentImportRow
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.ImportStudentViewModel

@Composable
fun ImportStudentsScreen(
    importViewModel: ImportStudentViewModel,
    onNavigateBack: () -> Unit,
    onImportDone: () -> Unit
) {
    val context = LocalContext.current

    val selectedFileName by importViewModel.selectedFileName.collectAsState()
    val parseResult by importViewModel.parseResult.collectAsState()
    val isParsing by importViewModel.isParsing.collectAsState()
    val isImporting by importViewModel.isImporting.collectAsState()
    val importProgressText by importViewModel.importProgressText.collectAsState()
    val importSuccessKeys by importViewModel.importSuccessKeys.collectAsState()
    val errorMessage by importViewModel.errorMessage.collectAsState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            var fileName = "students_list.xlsx"
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        fileName = cursor.getString(nameIndex)
                    }
                }
            } catch (_: Exception) {}

            importViewModel.selectAndParseExcelFile(context, uri, fileName)
        }
    }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Import Students",
                subtitle = "Batch import via Excel (.xlsx / .xls)",
                showBackButton = true,
                onBackClick = {
                    importViewModel.clearImportState()
                    onNavigateBack()
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = VedaSpacing.screenPaddingHorizontal)
        ) {
            Spacer(modifier = Modifier.height(VedaSpacing.md))

            if (importSuccessKeys != null) {
                // SUCCESS STATE: SHOW ACTIVATION KEYS LIST
                ImportSuccessView(
                    context = context,
                    keysList = importSuccessKeys!!,
                    onDone = {
                        importViewModel.clearImportState()
                        onImportDone()
                    }
                )
            } else {
                // Guidance & Template Card
                VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                    Text(
                        text = "HOW TO IMPORT STUDENTS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(VedaSpacing.xs))
                    Text(
                        text = "Upload an Excel file (.xlsx / .xls) containing your hostel's student roster. Required columns in Excel:",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "• Required: Student Name | Roll Number | Room Number | Floor\n• Optional: Phone Number | Email | Course | Branch | Academic Year",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(modifier = Modifier.height(VedaSpacing.md))
                    VedaOutlinedButton(
                        text = "Download Excel Template",
                        icon = Icons.Filled.Download,
                        onClick = {
                            com.devesh.vedahostelwarden.data.util.StudentTemplateGenerator.generateAndShareTemplate(context)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                // FILE PICKING & PREVIEW STATE
                VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SELECT EXCEL SPREADSHEET",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = selectedFileName ?: "No file selected",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        VedaButton(
                            text = if (selectedFileName == null) "Select File" else "Change",
                            icon = Icons.Filled.FileOpen,
                            modifier = Modifier.widthIn(max = 140.dp),
                            onClick = { filePickerLauncher.launch("*/*") }
                        )
                    }

                    Spacer(modifier = Modifier.height(VedaSpacing.xs))
                    Text(
                        text = "Required Columns: Name | Roll Number | Room Number | Floor",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                if (isParsing) {
                    VedaLoadingState(message = "Parsing Excel spreadsheet...")
                } else if (errorMessage != null && parseResult == null) {
                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                        borderColor = MaterialTheme.colorScheme.error
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(VedaSpacing.sm))
                            Text(
                                text = errorMessage!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else if (parseResult != null) {
                    val result = parseResult!!

                    // Compact Summary Stats Card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                    ) {
                        VedaStatCard(
                            modifier = Modifier.weight(1f),
                            title = "Valid Rows",
                            value = "${result.totalValidRows}",
                            icon = Icons.Filled.CheckCircle,
                            badgeColor = MaterialTheme.colorScheme.success
                        )
                        VedaStatCard(
                            modifier = Modifier.weight(1f),
                            title = "Invalid Rows",
                            value = "${result.totalInvalidRows}",
                            icon = Icons.Filled.Warning,
                            badgeColor = if (result.totalInvalidRows > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.success
                        )
                    }

                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(bottom = VedaSpacing.xs)
                        )
                    }

                    // Preview Table Header
                    VedaSectionHeader(title = "Student Preview (${result.rows.size} Rows)")
                    Spacer(modifier = Modifier.height(VedaSpacing.xs))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                    ) {
                        itemsIndexed(result.rows, key = { _, item -> item.excelRowNumber }) { index, row ->
                            RowPreviewCard(sNo = index + 1, row = row)
                        }
                    }

                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    if (isImporting) {
                        VedaCard(
                            backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                            borderColor = MaterialTheme.colorScheme.primary
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(VedaSpacing.md))
                                Text(
                                    text = importProgressText.ifBlank { "Importing students to Firebase..." },
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        VedaButton(
                            text = "IMPORT ${result.totalValidRows} STUDENTS",
                            icon = Icons.Filled.Upload,
                            enabled = result.isSuccess && result.totalInvalidRows == 0 && result.totalValidRows > 0,
                            containerColor = if (result.totalInvalidRows == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (result.totalInvalidRows == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = {
                                importViewModel.confirmAndImportStudents(
                                    context = context,
                                    onSuccess = {},
                                    onError = {}
                                )
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(VedaSpacing.lg))
                }
            }
        }
    }
}

@Composable
fun RowPreviewCard(sNo: Int, row: StudentImportRow) {
    val borderColor = if (row.isValid) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error
    val bgColor = if (row.isValid) MaterialTheme.colorScheme.raisedSurface else MaterialTheme.colorScheme.errorSoft

    VedaCard(
        backgroundColor = bgColor,
        borderColor = borderColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$sNo",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(modifier = Modifier.width(VedaSpacing.sm))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.name.ifBlank { "[Missing Name]" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (row.name.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "Roll: ${row.rollNumber.ifBlank { "-" }} • Room: ${row.roomNumber.ifBlank { "-" }} (Fl ${row.floor.ifBlank { "-" }})",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                if (!row.isValid && row.errorMessage != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Row ${row.excelRowNumber}: ${row.errorMessage}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            VedaStatusChip(
                statusText = if (row.isValid) "Valid" else "Error",
                textColor = if (row.isValid) MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.error,
                backgroundColor = if (row.isValid) MaterialTheme.colorScheme.successSoft else MaterialTheme.colorScheme.errorSoft
            )
        }
    }
}

@Composable
fun ImportSuccessView(
    context: Context,
    keysList: List<ActivationKeyInfo>,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(VedaSpacing.sectionSpacing)
    ) {
        VedaCard(
            backgroundColor = MaterialTheme.colorScheme.raisedSurface,
            borderColor = MaterialTheme.colorScheme.success
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.successSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.success)
                }

                Spacer(modifier = Modifier.width(VedaSpacing.md))

                Column {
                    Text(
                        text = "Import Successful!",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = MaterialTheme.colorScheme.success,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "${keysList.size} students created with unique activation keys.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }

        // Action Buttons Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
        ) {
            VedaButton(
                modifier = Modifier.weight(1f),
                text = "Copy All Keys",
                icon = Icons.Filled.ContentCopy,
                onClick = {
                    val formattedText = keysList.joinToString("\n") { keyInfo ->
                        "${keyInfo.excelOrderIndex + 1}. ${keyInfo.studentName} — ${keyInfo.rollNumber} — ${keyInfo.plaintextKey}"
                    }
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = ClipData.newPlainText("Activation Keys", formattedText)
                    clipboard.setPrimaryClip(clip)
                    Toast.makeText(context, "All activation keys copied!", Toast.LENGTH_SHORT).show()
                }
            )

            VedaOutlinedButton(
                modifier = Modifier.weight(1f),
                text = "Share List",
                icon = Icons.Filled.Share,
                onClick = {
                    val shareBody = buildString {
                        append("VEDA Hostel Student Activation List\n\n")
                        keysList.forEach { keyInfo ->
                            append("${keyInfo.excelOrderIndex + 1}. ${keyInfo.studentName}\n")
                            append("Roll Number: ${keyInfo.rollNumber}\n")
                            append("Room: ${keyInfo.roomNumber} (Floor ${keyInfo.floor})\n")
                            append("Activation Key: ${keyInfo.plaintextKey}\n\n")
                        }
                    }
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, shareBody)
                        type = "text/plain"
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val shareIntent = Intent.createChooser(sendIntent, "Share Student Activation Keys").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    try {
                        context.startActivity(shareIntent)
                    } catch (e: Exception) {
                        Toast.makeText(context, "Cannot share list: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        VedaSectionHeader(title = "Generated Activation Keys (${keysList.size})")

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
        ) {
            itemsIndexed(keysList, key = { _, keyInfo -> keyInfo.studentId }) { index, keyInfo ->
                VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${index + 1}. ${keyInfo.studentName}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Roll: ${keyInfo.rollNumber} • Room ${keyInfo.roomNumber}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(VedaShapes.small)
                                .background(MaterialTheme.colorScheme.warningSoft)
                                .border(1.dp, MaterialTheme.colorScheme.warning, VedaShapes.small)
                                .padding(horizontal = VedaSpacing.sm, vertical = VedaSpacing.xs)
                        ) {
                            Text(
                                text = keyInfo.plaintextKey,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = MaterialTheme.colorScheme.warning,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                        }
                    }
                }
            }
        }

        VedaButton(
            text = "Done",
            onClick = onDone
        )
    }
}
