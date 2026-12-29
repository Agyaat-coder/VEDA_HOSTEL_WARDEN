package com.devesh.vedahostelwarden.ui.screens.more
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.StudentFeedback
import com.devesh.vedahostelwarden.data.model.SupportReport
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.SupportViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class SupportFilterTab {
    ALL,
    PROBLEMS,
    FEEDBACK
}

@Composable
fun ReportsScreen(
    requestedFeedback: String? = null,
    supportViewModel: SupportViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onNavigateBack: () -> Unit,
    onNavigateToReportDetails: (String) -> Unit = {}
) {
    val reports by supportViewModel.reports.collectAsState()
    val feedbackList by supportViewModel.feedbackList.collectAsState()

    var selectedTab by androidx.compose.runtime.saveable.rememberSaveable(requestedFeedback) { mutableStateOf(if (requestedFeedback == null) SupportFilterTab.ALL else SupportFilterTab.FEEDBACK) }
    var searchQuery by androidx.compose.runtime.saveable.rememberSaveable(requestedFeedback) { mutableStateOf("") }

    val filteredReports = remember(reports, searchQuery) {
        reports.filter { rep ->
            searchQuery.isBlank() ||
                    rep.studentName.contains(searchQuery, ignoreCase = true) ||
                    rep.roomNumber.contains(searchQuery, ignoreCase = true) ||
                    rep.category.contains(searchQuery, ignoreCase = true) ||
                    rep.description.contains(searchQuery, ignoreCase = true)
        }.sortedByDescending { it.createdAtMillis }
    }

    val filteredFeedback = remember(feedbackList, searchQuery, requestedFeedback) {
        feedbackList.filter { fb ->
            searchQuery.isBlank() ||
                    fb.studentName.contains(searchQuery, ignoreCase = true) ||
                    fb.roomNumber.contains(searchQuery, ignoreCase = true) ||
                    fb.message.contains(searchQuery, ignoreCase = true)
        }.sortedWith(compareByDescending<StudentFeedback> { it.feedbackId == requestedFeedback }
            .thenByDescending { it.createdAtMillis })
    }

    val openCount = remember(reports) { reports.count { it.status == "OPEN" } }
    val inProgressCount = remember(reports) { reports.count { it.status == "IN_PROGRESS" } }
    val resolvedCount = remember(reports) { reports.count { it.status == "RESOLVED" } }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Reports & feedback",
                subtitle = "${reports.size} Reports • ${feedbackList.size} Feedback",
                showBackButton = true,
                onBackClick = onNavigateBack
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

            // Filter Tabs
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                SupportFilterTab.values().forEach { tab ->
                    val isSelected = selectedTab == tab
                    val tabCount = when (tab) {
                        SupportFilterTab.ALL -> reports.size + feedbackList.size
                        SupportFilterTab.PROBLEMS -> reports.size
                        SupportFilterTab.FEEDBACK -> feedbackList.size
                    }
                    val labelText = when (tab) {
                        SupportFilterTab.ALL -> "All ($tabCount)"
                        SupportFilterTab.PROBLEMS -> "Problems ($tabCount)"
                        SupportFilterTab.FEEDBACK -> "Feedback ($tabCount)"
                    }

                    Box(
                        modifier = Modifier
                            .clip(VedaShapes.small)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { selectedTab = tab }
                            .padding(horizontal = VedaSpacing.md, vertical = VedaSpacing.sm),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            // Search Bar
            VedaTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "",
                placeholder = "Student, room or message",
                leadingIcon = Icons.Filled.Search
            )

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            if ((selectedTab == SupportFilterTab.PROBLEMS || selectedTab == SupportFilterTab.ALL) && filteredReports.isNotEmpty()) {
                Text("$openCount open · $inProgressCount in progress · $resolvedCount resolved",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(VedaSpacing.xs))
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = VedaSpacing.bottomListPadding),
                verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                if (selectedTab == SupportFilterTab.ALL || selectedTab == SupportFilterTab.PROBLEMS) {
                    items(filteredReports, key = { "rep_${it.reportId}" }) { report ->
                        ReportItemCard(
                            report = report,
                            onClick = { onNavigateToReportDetails(report.reportId) },
                            onUpdateStatus = { newStatus ->
                                supportViewModel.updateReportStatus(report.reportId, newStatus, {}, {})
                            }
                        )
                    }
                }

                if (selectedTab == SupportFilterTab.ALL || selectedTab == SupportFilterTab.FEEDBACK) {
                    if (filteredFeedback.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(VedaSpacing.md))
                            VedaSectionHeader(title = "Student Feedback (${feedbackList.size} Total)")
                            Spacer(modifier = Modifier.height(VedaSpacing.xs))
                        }

                        items(filteredFeedback, key = { "fb_${it.feedbackId}" }) { fb ->
                            if (fb.feedbackId == requestedFeedback) Text("From your notification",
                                color = MaterialTheme.colorScheme.primary)
                            FeedbackItemCard(feedback = fb)
                        }
                    }
                }

                if ((selectedTab == SupportFilterTab.FEEDBACK || filteredReports.isEmpty()) && (selectedTab == SupportFilterTab.PROBLEMS || filteredFeedback.isEmpty())) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = VedaSpacing.xxl),
                            contentAlignment = Alignment.Center
                        ) {
                            VedaEmptyState(
                                title = if (reports.isEmpty() && feedbackList.isEmpty()) "No Submissions Yet" else "No Matching Items",
                                message = if (reports.isEmpty() && feedbackList.isEmpty()) "Student support reports and feedback will appear here." else "Try adjusting your search query or filter tab.",
                                icon = Icons.Filled.Inbox
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReportItemCard(
    report: SupportReport,
    onClick: () -> Unit = {},
    onUpdateStatus: (String) -> Unit
) {
    val dateSdf = remember {
        SimpleDateFormat("d MMM yyyy • hh:mm a", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
    }
    val dateText = remember(report.createdAt) {
        when (val cat = report.createdAt) {
            is com.google.firebase.Timestamp -> dateSdf.format(cat.toDate())
            is Date -> dateSdf.format(cat)
            is Long -> if (cat > 0L) dateSdf.format(Date(cat)) else "Recent"
            is Number -> if (cat.toLong() > 0L) dateSdf.format(Date(cat.toLong())) else "Recent"
            is String -> cat
            else -> "Recent"
        }
    }

    VedaCard(
        onClick = onClick,
        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
        borderColor = MaterialTheme.colorScheme.outline
    ) {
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
                        .padding(horizontal = VedaSpacing.sm, vertical = VedaSpacing.xs)
                ) {
                    Text(
                        text = report.category,
                        style = MaterialTheme.typography.labelSmall.copy(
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

            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }

        Spacer(modifier = Modifier.height(VedaSpacing.md))

        Text(
            text = "${report.studentName}${if (report.roomNumber.isNotBlank()) " • Room ${report.roomNumber}" else ""}",
            style = MaterialTheme.typography.titleMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(modifier = Modifier.height(VedaSpacing.xs))

        Text(
            text = report.description,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )

        Spacer(modifier = Modifier.height(VedaSpacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (report.status != "IN_PROGRESS") {
                TextButton(onClick = { onUpdateStatus("IN_PROGRESS") }) {
                    Text(
                        text = "In Progress",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
            if (report.status != "RESOLVED") {
                Button(
                    onClick = { onUpdateStatus("RESOLVED") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = VedaSpacing.md, vertical = VedaSpacing.xs),
                    shape = VedaShapes.medium
                ) {
                    Text(
                        text = "Resolve",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun FeedbackItemCard(feedback: StudentFeedback) {
    val dateSdf = remember {
        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
    }
    val dateText = remember(feedback.createdAt) {
        when (val cat = feedback.createdAt) {
            is com.google.firebase.Timestamp -> dateSdf.format(cat.toDate())
            is Date -> dateSdf.format(cat)
            is Long -> if (cat > 0L) dateSdf.format(Date(cat)) else "Recent"
            is Number -> if (cat.toLong() > 0L) dateSdf.format(Date(cat.toLong())) else "Recent"
            is String -> cat
            else -> "Recent"
        }
    }

    val starsText = "★".repeat(feedback.rating.coerceIn(1, 5)) + "☆".repeat(5 - feedback.rating.coerceIn(1, 5))

    VedaCard(
        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
        borderColor = MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$starsText (${feedback.rating}/5)",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.warning,
                    fontWeight = FontWeight.Bold
                )
            )

            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }

        Spacer(modifier = Modifier.height(VedaSpacing.sm))

        Text(
            text = "${feedback.studentName}${if (feedback.roomNumber.isNotBlank()) " • Room ${feedback.roomNumber}" else ""}",
            style = MaterialTheme.typography.titleMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(modifier = Modifier.height(VedaSpacing.xs))

        Text(
            text = feedback.message,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}
