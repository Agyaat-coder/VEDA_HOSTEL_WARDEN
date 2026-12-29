package com.devesh.vedahostelwarden.ui.screens.students

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.Room
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.StudentViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStudentScreen(
    studentViewModel: StudentViewModel,
    onNavigateBack: () -> Unit,
    onStudentCreated: (String) -> Unit
) {
    val rooms by studentViewModel.rooms.collectAsState()

    var fullName by remember { mutableStateOf("") }
    var rollNumber by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("B.Tech") }
    var branch by remember { mutableStateOf("Computer Science") }
    var year by remember { mutableStateOf("1st Year") }

    var selectedRoomId by remember { mutableStateOf(rooms.firstOrNull { !it.isFull }?.roomId ?: "") }
    var showRoomBottomSheet by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val selectedRoom = rooms.find { it.roomId == selectedRoomId } ?: rooms.firstOrNull()

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Add New Student",
                subtitle = "Generate student activation code",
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
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = VedaSpacing.screenPaddingHorizontal)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(VedaSpacing.sectionSpacing)
        ) {
            Spacer(modifier = Modifier.height(VedaSpacing.md))

            // Form Card Container
            VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                // 1. PERSONAL DETAILS SECTION
                VedaSectionHeader(title = "Personal Details")
                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = fullName,
                    onValueChange = { fullName = it; errorMessage = null },
                    label = "Full Name *",
                    placeholder = "e.g. Aarav Sharma",
                    leadingIcon = Icons.Filled.Person
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = email,
                    onValueChange = { email = it; errorMessage = null },
                    label = "Email Address *",
                    placeholder = "e.g. student@veda.edu.in",
                    leadingIcon = Icons.Filled.Email,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = phone,
                    onValueChange = { phone = it; errorMessage = null },
                    label = "Phone Number",
                    placeholder = "e.g. +91 98765 12345",
                    leadingIcon = Icons.Filled.Phone,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )

                Spacer(modifier = Modifier.height(VedaSpacing.lg))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(VedaSpacing.lg))

                // 2. ACADEMIC DETAILS SECTION
                VedaSectionHeader(title = "Academic Details")
                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = rollNumber,
                    onValueChange = { rollNumber = it; errorMessage = null },
                    label = "Roll Number *",
                    placeholder = "e.g. 24A1011",
                    leadingIcon = Icons.Filled.Badge
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    VedaTextField(
                        modifier = Modifier.weight(1f),
                        value = course,
                        onValueChange = { course = it },
                        label = "Course",
                        placeholder = "B.Tech"
                    )
                    VedaTextField(
                        modifier = Modifier.weight(1f),
                        value = year,
                        onValueChange = { year = it },
                        label = "Year",
                        placeholder = "1st Year"
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = branch,
                    onValueChange = { branch = it },
                    label = "Branch / Department",
                    placeholder = "e.g. Computer Science",
                    leadingIcon = Icons.Filled.School
                )

                Spacer(modifier = Modifier.height(VedaSpacing.lg))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(VedaSpacing.lg))

                // 3. ROOM ALLOCATION SECTION
                VedaSectionHeader(title = "Room Allocation")
                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaCard(
                    onClick = { showRoomBottomSheet = true },
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    shape = VedaShapes.medium,
                    contentPadding = VedaSpacing.md
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.MeetingRoom,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(VedaSpacing.sm))
                            Column {
                                Text(
                                    text = "Assigned Room",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                                Text(
                                    text = if (selectedRoom != null) "Room ${selectedRoom.roomNumber} (${selectedRoom.floor})" else "Select Room",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }

                        if (selectedRoom != null) {
                            VedaStatusChip(
                                statusText = if (selectedRoom.isFull) "FULL" else "${selectedRoom.available} LEFT",
                                textColor = if (selectedRoom.isFull) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.success,
                                backgroundColor = if (selectedRoom.isFull) MaterialTheme.colorScheme.errorSoft else MaterialTheme.colorScheme.successSoft
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(VedaSpacing.md))
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.xl))

                VedaButton(
                    text = "Create Student & Code",
                    icon = Icons.Filled.Check,
                    isLoading = isSubmitting,
                    enabled = !isSubmitting,
                    onClick = {
                        if (fullName.isBlank() || rollNumber.isBlank() || email.isBlank() || selectedRoom == null) {
                            errorMessage = "Please fill in all required fields (*)"
                        } else {
                            isSubmitting = true
                            errorMessage = null
                            studentViewModel.addStudent(
                                fullName = fullName,
                                rollNumber = rollNumber,
                                email = email,
                                phone = phone.trim(),
                                course = course,
                                branch = branch,
                                year = year,
                                hostelId = selectedRoom.hostelId,
                                hostelName = "",
                                roomId = selectedRoom.roomId,
                                roomNumber = selectedRoom.roomNumber,
                                floor = selectedRoom.floor,
                                onSuccess = { createdStudent ->
                                    isSubmitting = false
                                    onStudentCreated(createdStudent.studentId)
                                },
                                onError = { err ->
                                    isSubmitting = false
                                    errorMessage = err
                                }
                            )
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.bottomListPadding))
        }
    }

    // Room Selection Bottom Sheet
    if (showRoomBottomSheet) {
        RoomSelectionModalBottomSheet(
            rooms = rooms,
            selectedRoomId = selectedRoomId,
            onDismiss = { showRoomBottomSheet = false },
            onSelectRoom = { room ->
                selectedRoomId = room.roomId
                showRoomBottomSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomSelectionModalBottomSheet(
    rooms: List<Room>,
    selectedRoomId: String,
    onDismiss: () -> Unit,
    onSelectRoom: (Room) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = VedaShapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VedaSpacing.screenPaddingHorizontal)
                .padding(bottom = VedaSpacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select Room",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )

                VedaIconButton(
                    icon = Icons.Filled.Close,
                    contentDescription = "Close",
                    onClick = onDismiss
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(VedaSpacing.md))

            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                items(rooms, key = { it.roomId }) { room ->
                    val isSelected = room.roomId == selectedRoomId

                    VedaCard(
                        onClick = {
                            if (!room.isFull) {
                                onSelectRoom(room)
                            }
                        },
                        backgroundColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.raisedSurface,
                        borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Room ${room.roomNumber}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "Floor: ${room.floor} • Capacity: ${room.capacity}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }

                            VedaStatusChip(
                                statusText = if (room.isFull) "FULL" else "${room.available} LEFT",
                                textColor = if (room.isFull) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.success,
                                backgroundColor = if (room.isFull) MaterialTheme.colorScheme.errorSoft else MaterialTheme.colorScheme.successSoft
                            )
                        }
                    }
                }
            }
        }
    }
}
