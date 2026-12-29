package com.devesh.vedahostelwarden.ui.screens.students

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devesh.vedahostelwarden.data.model.ActivationStatus
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.StudentViewModel

@Composable
fun StudentDetailsScreen(
    studentId: String,
    studentViewModel: StudentViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val students by studentViewModel.students.collectAsState()
    val student = remember(studentId, students) { students.find { it.studentId == studentId } }
    val currentCode = remember(student) { student?.activationCode ?: "" }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorMessage by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Student Profile",
                subtitle = student?.rollNumber?.takeIf { it.isNotBlank() }
                    ?: student?.roomNumber?.takeIf { it.isNotBlank() }?.let { "Room ${com.devesh.vedahostelwarden.data.util.RoomUtils.formatRoomNumber(it)}" }
                    ?: "",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (student == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                VedaEmptyState(
                    title = "Student Not Found",
                    message = "The requested student record could not be loaded.",
                    icon = Icons.Filled.PersonOff
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = VedaSpacing.screenPaddingHorizontal)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(VedaSpacing.sectionSpacing)
            ) {
                Spacer(modifier = Modifier.height(VedaSpacing.md))

                // Profile Header Card
                VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = student.fullName.take(2).uppercase(),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Spacer(modifier = Modifier.width(VedaSpacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = student.fullName,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            if (student.rollNumber.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Roll No: ${student.rollNumber}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            } else if (student.joinedVia == "HOSTEL_CODE") {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Joined via Hostel Code",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(VedaSpacing.xs))
                            StudentStatusChip(status = student.activationStatus)
                        }
                    }
                }

                // Activation Code / Status Box (hide legacy Activation Code card for ACTIVE or HOSTEL_CODE students)
                when {
                    student.activationStatus == ActivationStatus.PENDING_ACTIVATION && student.joinedVia != "HOSTEL_CODE" -> {
                        VedaCard(
                            backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                            borderColor = MaterialTheme.colorScheme.warning
                        ) {
                            Text(
                                text = "ACTIVATION CODE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.warning,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(VedaSpacing.xs))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (currentCode.isNotBlank()) currentCode else "Activation code unavailable",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        color = if (currentCode.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = if (currentCode.isNotBlank()) 2.sp else 0.sp,
                                        fontSize = if (currentCode.isNotBlank()) 20.sp else 14.sp
                                    )
                                )
                                if (currentCode.isNotBlank()) {
                                    VedaIconButton(
                                        icon = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy Code",
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            val clip = ClipData.newPlainText("Activation Code", currentCode)
                                            clipboard.setPrimaryClip(clip)
                                            Toast.makeText(context, "Activation Code Copied!", Toast.LENGTH_SHORT).show()
                                        },
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(VedaSpacing.xs))
                            Text(
                                text = "Share this code with the student so they can activate their account in the Student app.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Spacer(modifier = Modifier.height(VedaSpacing.md))
                            VedaOutlinedButton(
                                text = "Deactivate Student",
                                icon = Icons.Filled.Block,
                                onClick = {
                                    studentViewModel.setStudentActiveStatus(
                                        studentId = student.studentId,
                                        active = false,
                                        onSuccess = {
                                            isErrorMessage = false
                                            statusMessage = "Student account deactivated."
                                        },
                                        onError = { err ->
                                            isErrorMessage = true
                                            statusMessage = err
                                        }
                                    )
                                }
                            )
                        }
                    }

                    student.activationStatus == ActivationStatus.ACTIVE -> {
                        VedaCard(
                            backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                            borderColor = MaterialTheme.colorScheme.success
                        ) {
                            Text(
                                text = "ACTIVATION STATUS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.success,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(VedaSpacing.xs))
                            Text(
                                text = "Student account is fully activated.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Spacer(modifier = Modifier.height(VedaSpacing.md))
                            VedaOutlinedButton(
                                text = "Deactivate Account",
                                icon = Icons.Filled.Block,
                                onClick = {
                                    studentViewModel.setStudentActiveStatus(
                                        studentId = student.studentId,
                                        active = false,
                                        onSuccess = {
                                            isErrorMessage = false
                                            statusMessage = "Student account deactivated."
                                        },
                                        onError = { err ->
                                            isErrorMessage = true
                                            statusMessage = err
                                        }
                                    )
                                }
                            )
                        }
                    }

                    else -> {
                        VedaCard(
                            backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                            borderColor = MaterialTheme.colorScheme.error
                        ) {
                            Text(
                                text = "ACCOUNT DEACTIVATED",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(VedaSpacing.xs))
                            Text(
                                text = "This student cannot access hostel services until reactivated.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Spacer(modifier = Modifier.height(VedaSpacing.md))
                            VedaButton(
                                text = "Reactivate Account",
                                icon = Icons.Filled.CheckCircle,
                                containerColor = MaterialTheme.colorScheme.primary,
                                onClick = {
                                    studentViewModel.setStudentActiveStatus(
                                        studentId = student.studentId,
                                        active = true,
                                        onSuccess = {
                                            isErrorMessage = false
                                            statusMessage = "Student account reactivated."
                                        },
                                        onError = { err ->
                                            isErrorMessage = true
                                            statusMessage = err
                                        }
                                    )
                                }
                            )
                        }
                    }
                }

                if (statusMessage != null) {
                    Text(
                        text = statusMessage!!,
                        color = if (isErrorMessage) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.success,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Details Grid Card
                VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                    VedaSectionHeader(title = "Academic & Hostel Details")
                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    DetailItem("Hostel Name", student.hostelName, Icons.Filled.Home)
                    if (student.fatherName.isNotBlank()) {
                        DetailItem("Father's Name", student.fatherName, Icons.Filled.Person)
                    }
                    if (student.joinedVia == "HOSTEL_CODE") {
                        DetailItem(
                            "Joined Via",
                            if (student.hostelCode.isNotBlank()) "Hostel Code (${student.hostelCode})" else "Hostel Code",
                            Icons.Filled.Key
                        )
                    }
                    val roomText = if (student.roomNumber.isNotBlank()) "Room ${com.devesh.vedahostelwarden.data.util.RoomUtils.formatRoomNumber(student.roomNumber)}${if (student.floor.isNotBlank()) " • ${student.floor}" else ""}" else "Unassigned"
                    DetailItem("Room & Floor", roomText, Icons.Filled.MeetingRoom)
                    DetailItem("Course & Branch", "${student.course} - ${student.branch}", Icons.Filled.School)
                    DetailItem("Academic Year", student.year, Icons.Filled.CalendarToday)
                    if (student.email.isNotBlank()) {
                        DetailItem("Email Address", student.email, Icons.Filled.Email)
                    }
                    DetailItem("Phone Number", student.phone, Icons.Filled.Phone)
                }

                Spacer(modifier = Modifier.height(VedaSpacing.md))
            }
        }
    }
}

@Composable
private fun DetailItem(label: String, value: String, icon: ImageVector) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(VedaSpacing.md))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}
