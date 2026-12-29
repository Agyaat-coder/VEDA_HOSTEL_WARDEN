package com.devesh.vedahostelwarden.ui.screens.more

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import com.devesh.vedahostelwarden.data.model.SupportReport
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.SupportViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun ReportDetailsScreen(
    reportId: String,
    supportViewModel: SupportViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val reports by supportViewModel.reports.collectAsState()

    val report = remember(reportId, reports) {
        supportViewModel.getReportById(reportId)
    }

    val studentPhone = remember(report, supportViewModel.students.collectAsState().value) {
        report?.let { supportViewModel.getStudentPhoneForReport(it) } ?: ""
    }

    val dateSdf = remember {
        SimpleDateFormat("d MMMM yyyy • hh:mm a", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
    }

    val submittedTimeText = remember(report?.createdAt) {
        if (report == null) ""
        else when (val cat = report.createdAt) {
            is com.google.firebase.Timestamp -> dateSdf.format(cat.toDate())
            is Date -> dateSdf.format(cat)
            is Long -> if (cat > 0L) dateSdf.format(Date(cat)) else "Submitted"
            is Number -> if (cat.toLong() > 0L) dateSdf.format(Date(cat.toLong())) else "Submitted"
            is String -> cat
            else -> "Submitted"
        }
    }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Report Details",
                subtitle = report?.let { "${it.category} • ${it.status}" } ?: "",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (report == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                VedaEmptyState(
                    title = "Report Not Found",
                    message = "The requested support report could not be found.",
                    icon = Icons.Filled.ErrorOutline
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = VedaSpacing.screenPaddingHorizontal, vertical = VedaSpacing.md),
                verticalArrangement = Arrangement.spacedBy(VedaSpacing.lg)
            ) {
                // 1. STUDENT INFORMATION CARD
                VedaCard(
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outline
                ) {
                    Text(
                        text = "Student Information",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val initials = remember(report.studentName) {
                            val parts = report.studentName.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
                            when {
                                parts.isEmpty() -> "S"
                                parts.size == 1 -> parts[0].take(1).uppercase()
                                else -> "${parts[0].take(1)}${parts.last().take(1)}".uppercase()
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        Spacer(modifier = Modifier.width(VedaSpacing.md))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = report.studentName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            if (report.roomNumber.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Room ${report.roomNumber}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }

                    if (studentPhone.isNotBlank()) {
                        Spacer(modifier = Modifier.height(VedaSpacing.md))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Spacer(modifier = Modifier.height(VedaSpacing.sm))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(VedaShapes.small)
                                .clickable {
                                    try {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$studentPhone")).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Cannot open dialer: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(vertical = VedaSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = "Call Student",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(VedaSpacing.sm))
                            Column {
                                Text(
                                    text = "Phone Number",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                                Text(
                                    text = studentPhone,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(VedaSpacing.sm))
                        Text(
                            text = "Phone Number: Not Available",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                // 2. REPORT OVERVIEW CARD
                VedaCard(
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outline
                ) {
                    Text(
                        text = "Report Overview",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(VedaShapes.small)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = VedaSpacing.md, vertical = VedaSpacing.xs)
                            ) {
                                Text(
                                    text = report.category,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.width(VedaSpacing.sm))
                            VedaStatusChip(
                                statusText = report.status,
                                textColor = when (report.status) {
                                    "RESOLVED" -> MaterialTheme.colorScheme.success
                                    "IN_PROGRESS" -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.warning
                                },
                                backgroundColor = when (report.status) {
                                    "RESOLVED" -> MaterialTheme.colorScheme.successSoft
                                    "IN_PROGRESS" -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.warningSoft
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Submitted: $submittedTimeText",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                // 3. FULL DESCRIPTION CARD
                VedaCard(
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outline
                ) {
                    Text(
                        text = "Problem Description",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    Text(
                        text = report.description.ifBlank { "No detailed description provided." },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.3f
                        )
                    )
                }

                // 4. STATUS UPDATE ACTIONS
                VedaCard(
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outline
                ) {
                    Text(
                        text = "Update Status",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(VedaSpacing.md)
                    ) {
                        if (report.status != "IN_PROGRESS" && report.status != "RESOLVED") {
                            VedaOutlinedButton(
                                modifier = Modifier.weight(1f),
                                text = "In Progress",
                                icon = Icons.Filled.HourglassTop,
                                onClick = {
                                    supportViewModel.updateReportStatus(report.reportId, "IN_PROGRESS", {
                                        Toast.makeText(context, "Report marked In Progress", Toast.LENGTH_SHORT).show()
                                    }, { err ->
                                        Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                    })
                                }
                            )
                        }

                        if (report.status != "RESOLVED") {
                            VedaButton(
                                modifier = Modifier.weight(1f),
                                text = "Mark Resolved",
                                icon = Icons.Filled.CheckCircle,
                                onClick = {
                                    supportViewModel.updateReportStatus(report.reportId, "RESOLVED", {
                                        Toast.makeText(context, "Report marked Resolved", Toast.LENGTH_SHORT).show()
                                    }, { err ->
                                        Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                    })
                                }
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.success,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "This report has been resolved.",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = MaterialTheme.colorScheme.success,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(VedaSpacing.bottomListPadding))
            }
        }
    }
}
