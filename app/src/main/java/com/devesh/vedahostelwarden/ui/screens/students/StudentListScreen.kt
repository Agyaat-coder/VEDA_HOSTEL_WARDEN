package com.devesh.vedahostelwarden.ui.screens.students

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.ActivationStatus
import com.devesh.vedahostelwarden.data.model.Student
import com.devesh.vedahostelwarden.data.util.RoomUtils
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.StudentViewModel

enum class StudentFilterTab {
    ALL,
    ACTIVATED,
    PENDING
}

@Composable
fun StudentListScreen(
    studentViewModel: StudentViewModel,
    onNavigateToAddStudent: () -> Unit,
    onNavigateToImportStudents: () -> Unit,
    onNavigateToStudentDetails: (String) -> Unit
) {
    val students by studentViewModel.students.collectAsState()
    val isStudentsLoading by studentViewModel.isStudentsLoading.collectAsState()
    var selectedTab by remember { mutableStateOf(StudentFilterTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val activatedCount = remember(students) { students.count { it.activationStatus == ActivationStatus.ACTIVE } }

    val filteredStudents = remember(students, selectedTab, searchQuery) {
        students.filter { student ->
            val matchesTab = when (selectedTab) {
                StudentFilterTab.ALL -> true
                StudentFilterTab.ACTIVATED -> student.activationStatus == ActivationStatus.ACTIVE
                StudentFilterTab.PENDING -> student.activationStatus == ActivationStatus.PENDING_ACTIVATION
            }
            val matchesSearch = searchQuery.isBlank() ||
                    student.fullName.contains(searchQuery, ignoreCase = true) ||
                    student.rollNumber.contains(searchQuery, ignoreCase = true) ||
                    student.roomNumber.contains(searchQuery, ignoreCase = true) ||
                    student.phone.contains(searchQuery, ignoreCase = true) ||
                    student.email.contains(searchQuery, ignoreCase = true)
            matchesTab && matchesSearch
        }.sortedBy { it.rollNumber }
    }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Student Directory",
                subtitle = "${students.size} Enrolled Students • $activatedCount Activated",
                actions = {
                    VedaIconButton(
                        icon = Icons.Filled.FileUpload,
                        contentDescription = "Import Students",
                        onClick = onNavigateToImportStudents,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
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
            Spacer(modifier = Modifier.height(16.dp))

            // PROMINENT STUDENT ACTIONS BAR
            VedaCard(
                backgroundColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        VedaButton(
                            text = "Import Students",
                            icon = Icons.Filled.FileUpload,
                            onClick = onNavigateToImportStudents
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Recommended for full Excel list",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        VedaOutlinedButton(
                            text = "+ Add Student",
                            icon = Icons.Filled.PersonAdd,
                            onClick = onNavigateToAddStudent
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Add single student manually",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Search Field
            VedaSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Search by name, roll, room, or phone..."
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Compact Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudentFilterTab.values().forEach { tab ->
                    val isSelected = selectedTab == tab
                    val tabCount = when (tab) {
                        StudentFilterTab.ALL -> students.size
                        StudentFilterTab.ACTIVATED -> students.count { it.activationStatus == ActivationStatus.ACTIVE }
                        StudentFilterTab.PENDING -> students.count { it.activationStatus == ActivationStatus.PENDING_ACTIVATION }
                    }
                    val labelText = when (tab) {
                        StudentFilterTab.ALL -> "All ($tabCount)"
                        StudentFilterTab.ACTIVATED -> "Activated ($tabCount)"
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

            if (isStudentsLoading && students.isEmpty()) {
                VedaLoadingState(message = "Loading student directory...")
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
                                text = "No Students Enrolled Yet",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Import your student list from Excel to generate account activation codes and start taking attendance.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            VedaButton(
                                text = "Import Students (Excel)",
                                icon = Icons.Filled.FileUpload,
                                onClick = onNavigateToImportStudents
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            VedaOutlinedButton(
                                text = "+ Add Student Manually",
                                icon = Icons.Filled.PersonAdd,
                                onClick = onNavigateToAddStudent
                            )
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
                LazyColumn(
                    modifier = Modifier.weight(1f),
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
                Text(
                    text = "$roomDisplay • ${student.rollNumber}" +
                            if (student.activationStatus == ActivationStatus.PENDING_ACTIVATION && student.activationCode.isNotBlank())
                                " • ${student.activationCode}" else "",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            VedaStatusPip(
                statusText = if (student.activationStatus == ActivationStatus.ACTIVE) "Activated" else "Pending",
                status = if (student.activationStatus == ActivationStatus.ACTIVE) "ACTIVATED" else "PENDING"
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
