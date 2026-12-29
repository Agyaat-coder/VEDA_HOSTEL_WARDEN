package com.devesh.vedahostelwarden.ui.screens.students
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.ActivationStatus
import com.devesh.vedahostelwarden.data.model.Student
import com.devesh.vedahostelwarden.data.util.RoomUtils
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.HostelViewModel
import com.devesh.vedahostelwarden.viewmodel.StudentViewModel

enum class StudentFilterTab {
    ALL,
    ACTIVATED,
    PENDING
}

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun StudentListScreen(
    studentViewModel: StudentViewModel,
    hostelViewModel: HostelViewModel,
    onNavigateToStudentDetails: (String) -> Unit,
    openPending: Boolean = false,
    onPendingOpened: () -> Unit = {}
) {
    val context = LocalContext.current
    val students by studentViewModel.students.collectAsState()
    val directoryError by studentViewModel.directoryError.collectAsState()
    val isStudentsLoading by studentViewModel.isStudentsLoading.collectAsState()
    val hostel by hostelViewModel.hostel.collectAsState()
    val hostelCodeActive by hostelViewModel.hostelCodeActive.collectAsState()
    var isCodeActionRunning by remember { mutableStateOf(false) }

    var selectedTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(StudentFilterTab.ALL) }
    var searchQuery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }

    val activatedCount = remember(students) { students.count { it.activationStatus == ActivationStatus.ACTIVE } }
    val pendingCount = remember(students) { students.count { it.activationStatus == ActivationStatus.PENDING_ACTIVATION && !it.activated } }

    LaunchedEffect(openPending, isStudentsLoading, pendingCount) {
        if (openPending && !isStudentsLoading) {
            searchQuery = ""
            selectedTab = if (pendingCount > 0) StudentFilterTab.PENDING else StudentFilterTab.ALL
            onPendingOpened()
        }
    }

    LaunchedEffect(pendingCount) {
        if (pendingCount == 0 && selectedTab == StudentFilterTab.PENDING) {
            selectedTab = StudentFilterTab.ALL
        }
    }

    LaunchedEffect(hostel?.hostelId, hostel?.hostelCode) {
        if (hostel != null) {
            hostelViewModel.refreshHostelCodeStatus()
        }
    }

    val generateCodeAction: () -> Unit = {
        isCodeActionRunning = true
        hostelViewModel.generateHostelCode(
            onSuccess = { code ->
                isCodeActionRunning = false
                Toast.makeText(context, "Hostel Code generated: $code", Toast.LENGTH_SHORT).show()
            },
            onError = { err ->
                isCodeActionRunning = false
                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            }
        )
    }

    val filteredStudents = remember(students, selectedTab, searchQuery) {
        students.filter { student ->
            val matchesTab = when (selectedTab) {
                StudentFilterTab.ALL -> true
                StudentFilterTab.ACTIVATED -> student.activationStatus == ActivationStatus.ACTIVE
                StudentFilterTab.PENDING -> student.activationStatus == ActivationStatus.PENDING_ACTIVATION && !student.activated
            }
            val matchesSearch = searchQuery.isBlank() ||
                    student.fullName.contains(searchQuery, ignoreCase = true) ||
                    student.rollNumber.contains(searchQuery, ignoreCase = true) ||
                    student.roomNumber.contains(searchQuery, ignoreCase = true) ||
                    student.branch.contains(searchQuery, ignoreCase = true) ||
                    student.phone.contains(searchQuery, ignoreCase = true) ||
                    student.email.contains(searchQuery, ignoreCase = true)
            matchesTab && matchesSearch
        }.sortedWith(
            compareBy<Student>(
                { if (it.rollNumber.isBlank()) 1 else 0 },
                { it.rollNumber.uppercase() },
                { it.fullName.lowercase() }
            )
        )
    }

    val availableTabs = remember(pendingCount) {
        if (pendingCount > 0) {
            listOf(StudentFilterTab.ALL, StudentFilterTab.ACTIVATED, StudentFilterTab.PENDING)
        } else {
            listOf(StudentFilterTab.ALL, StudentFilterTab.ACTIVATED)
        }
    }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Students",
                subtitle = "${students.size} enrolled · $activatedCount active"
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp)
        ) {
            if (hostel != null) {
                Spacer(modifier = Modifier.height(16.dp))
                val h = hostel!!
                HostelJoinCodeBanner(
                    hostel = h,
                    isCodeActive = hostelCodeActive,
                    isBusy = isCodeActionRunning,
                    onGenerateCode = generateCodeAction,
                    onCopyCode = { copyHostelCode(context, h.hostelCode) },
                    onShareCode = { shareHostelCode(context, h.name, h.hostelCode) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Search Field
            VedaSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Name, roll number, room or phone"
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Compact Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableTabs.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val tabCount = when (tab) {
                        StudentFilterTab.ALL -> students.size
                        StudentFilterTab.ACTIVATED -> activatedCount
                        StudentFilterTab.PENDING -> pendingCount
                    }
                    val labelText = when (tab) {
                        StudentFilterTab.ALL -> "All ($tabCount)"
                        StudentFilterTab.ACTIVATED -> "Active ($tabCount)"
                        StudentFilterTab.PENDING -> "Pending ($tabCount)"
                    }

                    VedaFilterChip(
                        text = labelText,
                        selected = isSelected,
                        onClick = { selectedTab = tab }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (directoryError) {
                androidx.compose.material3.TextButton(onClick = studentViewModel::retryDirectory) {
                    Text("Couldn’t refresh students · Retry")
                }
            }
            if (directoryError && students.isEmpty()) return@Column
            if (isStudentsLoading && students.isEmpty()) {
                com.devesh.vedahostelwarden.ui.components.LoadingRows("Loading student directory")
            } else if (students.isEmpty()) {
                // CLEAR FIRST-RUN EMPTY STATE
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                        borderColor = MaterialTheme.colorScheme.primary
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(vertical = 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.People,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No students yet",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Share your hostel code so students can join in the Student app.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                textAlign = TextAlign.Center
                            )
                            if (hostel != null) {
                                val h = hostel!!
                                Spacer(modifier = Modifier.height(16.dp))
                                if (h.hostelCode.isBlank()) {
                                    VedaButton(
                                        text = if (isCodeActionRunning) "Generating..." else "Generate Hostel Code",
                                        icon = Icons.Filled.AutoAwesome,
                                        enabled = !isCodeActionRunning,
                                        onClick = generateCodeAction
                                    )
                                } else {
                                    VedaButton(
                                        text = "Copy Hostel Code",
                                        icon = Icons.Filled.ContentCopy,
                                        onClick = { copyHostelCode(context, h.hostelCode) }
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    VedaOutlinedButton(
                                        text = "Share Hostel Code",
                                        icon = Icons.Filled.Share,
                                        onClick = { shareHostelCode(context, h.name, h.hostelCode) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (filteredStudents.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    VedaEmptyState(
                        title = "No Matching Students",
                        message = "Try adjusting your search query or filter tab.",
                        icon = Icons.Filled.PersonOff
                    )
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = isStudentsLoading,
                    onRefresh = studentViewModel::retryDirectory,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = VedaSpacing.bottomListPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredStudents, key = { it.studentId }) { student ->
                            StudentCard(
                                student = student,
                                onClick = { onNavigateToStudentDetails(student.studentId) }
                            )
                        }
                    }
                }
            }

        }
    }
}

@Composable
fun StudentCard(
    student: Student,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val initials = remember(student.fullName) {
        val parts = student.fullName.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
        when {
            parts.isEmpty() -> "S"
            parts.size == 1 -> parts[0].take(1).uppercase()
            else -> "${parts[0].take(1)}${parts.last().take(1)}".uppercase()
        }
    }

    VedaCard(
        onClick = onClick,
        backgroundColor = MaterialTheme.colorScheme.surface,
        borderColor = MaterialTheme.colorScheme.outline,
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.fullName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                val roomDisplay = if (student.roomNumber.isNotBlank()) "Room ${RoomUtils.formatRoomNumber(student.roomNumber)}" else "Unassigned"
                val subtitleText = if (student.joinedVia == "HOSTEL_CODE" || student.rollNumber.isBlank()) {
                    listOf(roomDisplay, student.branch.takeIf { it.isNotBlank() })
                        .filterNotNull()
                        .joinToString(" • ")
                } else {
                    buildString {
                        append("$roomDisplay • ${student.rollNumber}")
                        if (student.activationStatus == ActivationStatus.PENDING_ACTIVATION && student.activationCode.isNotBlank()) {
                            append(" • ${student.activationCode}")
                        }
                    }
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            val (pipText, pipStatus) = when (student.activationStatus) {
                ActivationStatus.ACTIVE -> "Active" to "ACTIVATED"
                ActivationStatus.INACTIVE -> "Inactive" to "INACTIVE"
                ActivationStatus.PENDING_ACTIVATION -> "Pending" to "PENDING"
            }
            VedaStatusPip(
                statusText = pipText,
                status = pipStatus
            )

            if (student.phone.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                VedaIconButton(
                    icon = Icons.Filled.Phone,
                    contentDescription = "Call Student",
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${student.phone}")).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Cannot open dialer: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
