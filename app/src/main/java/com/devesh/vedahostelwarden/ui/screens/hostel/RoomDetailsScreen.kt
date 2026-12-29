package com.devesh.vedahostelwarden.ui.screens.hostel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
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
import com.devesh.vedahostelwarden.data.model.Student
import com.devesh.vedahostelwarden.data.util.RoomUtils
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.HostelViewModel
import com.devesh.vedahostelwarden.viewmodel.StudentViewModel

@Composable
fun RoomDetailsScreen(
    roomId: String,
    hostelViewModel: HostelViewModel,
    studentViewModel: StudentViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToStudentDetails: (String) -> Unit
) {
    val rooms by hostelViewModel.rooms.collectAsState()
    val allStudents by studentViewModel.students.collectAsState()

    val room = remember(rooms, roomId) {
        rooms.find { it.roomId == roomId } ?: rooms.find { RoomUtils.normalizeRoomNumber(it.roomNumber) == RoomUtils.normalizeRoomNumber(roomId) }
    }

    val roomNorm = remember(room) { room?.let { RoomUtils.normalizeRoomNumber(it.roomNumber) } ?: "" }

    val roomInmates = remember(allStudents, roomNorm) {
        if (roomNorm.isBlank()) emptyList()
        else allStudents.filter { RoomUtils.normalizeRoomNumber(it.roomNumber) == roomNorm }
    }

    var showEditRoomDialog by remember { mutableStateOf(false) }
    var showAssignStudentSheet by remember { mutableStateOf(false) }
    var studentToMove by remember { mutableStateOf<Student?>(null) }
    var studentToRemove by remember { mutableStateOf<Student?>(null) }

    var actionError by remember { mutableStateOf<String?>(null) }
    var actionSuccess by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = if (room != null) "Room ${room.roomNumber}" else "Room Details",
                subtitle = room?.floor ?: "Hostel Room",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (room == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                VedaEmptyState(
                    title = "Room Not Found",
                    message = "The requested room does not exist or has been removed.",
                    icon = Icons.Filled.MeetingRoom
                )
            }
        } else {
            val capacity = room.capacity
            val occupied = roomInmates.size
            val available = (capacity - occupied).coerceAtLeast(0)
            val isFull = occupied >= capacity

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = VedaSpacing.screenPaddingHorizontal)
            ) {
                Spacer(modifier = Modifier.height(VedaSpacing.md))

                // Action Result Banners
                if (actionError != null) {
                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.errorSoft,
                        borderColor = MaterialTheme.colorScheme.error
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = actionError!!,
                                style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { actionError = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(VedaSpacing.sm))
                }

                if (actionSuccess != null) {
                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.successSoft,
                        borderColor = MaterialTheme.colorScheme.success
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = actionSuccess!!,
                                style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.success),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { actionSuccess = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.success)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(VedaSpacing.sm))
                }

                // Room Stats Card
                VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Room ${room.roomNumber}",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = room.floor,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }

                        if (isFull) {
                            VedaStatusChip(
                                statusText = "FULL",
                                textColor = MaterialTheme.colorScheme.error,
                                backgroundColor = MaterialTheme.colorScheme.errorSoft
                            )
                        } else {
                            VedaStatusChip(
                                statusText = "$available Open Slot${if (available > 1) "s" else ""}",
                                textColor = MaterialTheme.colorScheme.success,
                                backgroundColor = MaterialTheme.colorScheme.successSoft
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(VedaSpacing.md))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$capacity",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Capacity",
                                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }

                        VerticalDivider(modifier = Modifier.height(28.dp), color = MaterialTheme.colorScheme.outline)

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$occupied",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Occupied",
                                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }

                        VerticalDivider(modifier = Modifier.height(28.dp), color = MaterialTheme.colorScheme.outline)

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$available",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = if (available > 0) MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Available",
                                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                // Action Buttons Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    VedaButton(
                        modifier = Modifier.weight(1f),
                        text = "Assign Student",
                        icon = Icons.Filled.PersonAdd,
                        enabled = !isFull,
                        onClick = {
                            actionError = null
                            actionSuccess = null
                            showAssignStudentSheet = true
                        }
                    )

                    VedaOutlinedButton(
                        modifier = Modifier.weight(1f),
                        text = "Edit Room",
                        icon = Icons.Filled.Edit,
                        onClick = {
                            actionError = null
                            actionSuccess = null
                            showEditRoomDialog = true
                        }
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.lg))

                // Inmates Section Header
                VedaSectionHeader(title = "Current Inmates ($occupied / $capacity)")
                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                if (roomInmates.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        VedaEmptyState(
                            title = "No Inmates Assigned",
                            message = "This room is currently empty. Tap 'Assign Student' to add students.",
                            icon = Icons.Filled.Person
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = VedaSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                    ) {
                        items(roomInmates, key = { it.studentId }) { student ->
                            InmateCard(
                                student = student,
                                onStudentClick = { onNavigateToStudentDetails(student.studentId) },
                                onMoveClick = {
                                    actionError = null
                                    actionSuccess = null
                                    studentToMove = student
                                },
                                onRemoveClick = {
                                    actionError = null
                                    actionSuccess = null
                                    studentToRemove = student
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Edit Room Dialog
    if (showEditRoomDialog && room != null) {
        EditRoomDialog(
            room = room,
            onDismiss = { showEditRoomDialog = false },
            onSave = { newNum, newFloor, newCap ->
                hostelViewModel.updateRoom(
                    roomId = room.roomId,
                    oldRoomNumber = room.roomNumber,
                    newRoomNumber = newNum,
                    newFloor = newFloor,
                    newCapacity = newCap,
                    onSuccess = {
                        showEditRoomDialog = false
                        actionSuccess = "Room updated successfully!"
                    },
                    onError = { err ->
                        actionError = err
                    }
                )
            }
        )
    }

    // Assign Student Bottom Sheet / Dialog
    if (showAssignStudentSheet && room != null) {
        AssignStudentBottomSheet(
            targetRoom = room,
            allStudents = allStudents,
            onDismiss = { showAssignStudentSheet = false },
            onAssignStudent = { student ->
                studentViewModel.assignStudentToRoom(
                    studentId = student.studentId,
                    roomNumber = room.roomNumber,
                    floor = room.floor,
                    onSuccess = {
                        showAssignStudentSheet = false
                        actionSuccess = "${student.fullName} assigned to Room ${room.roomNumber}!"
                    },
                    onError = { err ->
                        actionError = err
                    }
                )
            }
        )
    }

    // Move Student Modal Sheet
    if (studentToMove != null) {
        MoveStudentBottomSheet(
            student = studentToMove!!,
            allRooms = rooms,
            onDismiss = { studentToMove = null },
            onSelectDestinationRoom = { targetRoom ->
                val targetStudent = studentToMove!!
                studentViewModel.moveStudent(
                    studentId = targetStudent.studentId,
                    newRoomNumber = targetRoom.roomNumber,
                    newFloor = targetRoom.floor,
                    onSuccess = {
                        studentToMove = null
                        actionSuccess = "Moved ${targetStudent.fullName} to Room ${targetRoom.roomNumber}!"
                    },
                    onError = { err ->
                        actionError = err
                    }
                )
            }
        )
    }

    // Remove Student Confirmation Dialog
    if (studentToRemove != null) {
        val targetStudent = studentToRemove!!
        AlertDialog(
            onDismissRequest = { studentToRemove = null },
            title = { Text("Remove from Room?") },
            text = {
                Text("Are you sure you want to remove ${targetStudent.fullName} (${targetStudent.rollNumber}) from Room ${room?.roomNumber}?\n\nThe student will remain in the Student Directory as unassigned.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        studentViewModel.removeStudentFromRoom(
                            studentId = targetStudent.studentId,
                            onSuccess = {
                                studentToRemove = null
                                actionSuccess = "Removed ${targetStudent.fullName} from room."
                            },
                            onError = { err ->
                                studentToRemove = null
                                actionError = err
                            }
                        )
                    }
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.onError)
                }
            },
            dismissButton = {
                TextButton(onClick = { studentToRemove = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun InmateCard(
    student: Student,
    onStudentClick: () -> Unit,
    onMoveClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    VedaCard(
        modifier = Modifier.clickable { onStudentClick() },
        backgroundColor = MaterialTheme.colorScheme.raisedSurface
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(VedaShapes.circle)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = student.fullName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(VedaSpacing.md))

                    Column {
                        Text(
                            text = student.fullName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${student.rollNumber} • ${student.course} (${student.branch})",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(VedaSpacing.sm))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onMoveClick,
                    contentPadding = PaddingValues(horizontal = VedaSpacing.sm, vertical = VedaSpacing.xs)
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Move Room", style = MaterialTheme.typography.labelMedium)
                }

                Spacer(modifier = Modifier.width(VedaSpacing.xs))

                TextButton(
                    onClick = onRemoveClick,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    contentPadding = PaddingValues(horizontal = VedaSpacing.sm, vertical = VedaSpacing.xs)
                ) {
                    Icon(Icons.Filled.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Remove", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun EditRoomDialog(
    room: Room,
    onDismiss: () -> Unit,
    onSave: (newNumber: String, newFloor: String, newCapacity: Int) -> Unit
) {
    var roomNumber by remember { mutableStateOf(room.roomNumber) }
    var floor by remember { mutableStateOf(room.floor) }
    var capacityText by remember { mutableStateOf(room.capacity.toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(roomNumber) {
        val derived = RoomUtils.deriveFloorFromPrefix(roomNumber)
        if (derived != null && floor.isBlank()) {
            floor = derived
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Room ${room.roomNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)) {
                VedaTextField(
                    value = roomNumber,
                    onValueChange = {
                        roomNumber = it
                        errorMsg = null
                        val derived = RoomUtils.deriveFloorFromPrefix(it)
                        if (derived != null) floor = derived
                    },
                    label = "Room Number / Identifier *",
                    placeholder = "e.g. G 26, F 23, S 15"
                )

                VedaTextField(
                    value = floor,
                    onValueChange = { floor = it; errorMsg = null },
                    label = "Floor *",
                    placeholder = "e.g. Ground Floor, First Floor"
                )

                VedaTextField(
                    value = capacityText,
                    onValueChange = { capacityText = it; errorMsg = null },
                    label = "Room Capacity *",
                    placeholder = "4",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val capInt = capacityText.toIntOrNull() ?: 0
                    val valErr = RoomUtils.validateRoomAndFloor(roomNumber, floor)
                    if (valErr != null) {
                        errorMsg = valErr
                    } else if (capInt <= 0) {
                        errorMsg = "Capacity must be greater than 0."
                    } else if (capInt < room.occupied) {
                        errorMsg = "Cannot set capacity below current occupants (${room.occupied})."
                    } else {
                        onSave(roomNumber, floor, capInt)
                    }
                }
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignStudentBottomSheet(
    targetRoom: Room,
    allStudents: List<Student>,
    onDismiss: () -> Unit,
    onAssignStudent: (Student) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val eligibleStudents = remember(allStudents, targetRoom, searchQuery) {
        val targetNorm = RoomUtils.normalizeRoomNumber(targetRoom.roomNumber)
        allStudents.filter { student ->
            val stRoomNorm = RoomUtils.normalizeRoomNumber(student.roomNumber)
            stRoomNorm != targetNorm && (
                searchQuery.isBlank() ||
                student.fullName.contains(searchQuery, ignoreCase = true) ||
                student.rollNumber.contains(searchQuery, ignoreCase = true)
            )
        }.sortedBy { it.fullName }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VedaSpacing.screenPaddingHorizontal)
                .padding(bottom = VedaSpacing.bottomListPadding)
        ) {
            Text(
                text = "Assign Student to Room ${targetRoom.roomNumber}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(VedaSpacing.xs))
            Text(
                text = "Select a student to assign or move to ${targetRoom.floor} • Room ${targetRoom.roomNumber}",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            VedaTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Search Student",
                placeholder = "Search by name or roll number...",
                leadingIcon = Icons.Filled.Search
            )

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            if (eligibleStudents.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "No available students to assign." else "No matching students found.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(VedaSpacing.xs)
                ) {
                    items(eligibleStudents, key = { it.studentId }) { student ->
                        val currentRoomText = if (student.roomNumber.isNotBlank()) "Currently in Room ${student.roomNumber}" else "Unassigned"
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAssignStudent(student) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(VedaSpacing.md),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.fullName,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "${student.rollNumber} • $currentRoomText",
                                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveStudentBottomSheet(
    student: Student,
    allRooms: List<Room>,
    onDismiss: () -> Unit,
    onSelectDestinationRoom: (Room) -> Unit
) {
    val currentNorm = remember(student) { RoomUtils.normalizeRoomNumber(student.roomNumber) }

    val floors = remember(allRooms) {
        allRooms.map { it.floor }.distinct().sortedWith { f1, f2 -> RoomUtils.compareFloors(f1, f2) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VedaSpacing.screenPaddingHorizontal)
                .padding(bottom = VedaSpacing.bottomListPadding)
        ) {
            Text(
                text = "Move ${student.fullName}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Current Room: ${if (student.roomNumber.isNotBlank()) student.roomNumber else "Unassigned"}",
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            LazyColumn(
                modifier = Modifier.heightIn(max = 450.dp),
                verticalArrangement = Arrangement.spacedBy(VedaSpacing.md)
            ) {
                items(floors) { floorName ->
                    val floorRooms = allRooms.filter { it.floor == floorName }
                    Column {
                        Text(
                            text = floorName.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(VedaSpacing.xs))

                        Column(verticalArrangement = Arrangement.spacedBy(VedaSpacing.xs)) {
                            floorRooms.forEach { room ->
                                val isCurrent = RoomUtils.normalizeRoomNumber(room.roomNumber) == currentNorm
                                val isFull = room.isFull && !isCurrent

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (!isCurrent && !isFull) Modifier.clickable { onSelectDestinationRoom(room) }
                                            else Modifier
                                        ),
                                    colors = CardDefaults.cardColors(
                                        containerColor = when {
                                            isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                            isFull -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(VedaSpacing.md),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Room ${room.roomNumber}",
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isFull) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface
                                                )
                                            )
                                            Text(
                                                text = if (isCurrent) "Current Room" else "${room.available} available slot${if (room.available != 1) "s" else ""}",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            )
                                        }

                                        if (isCurrent) {
                                            VedaStatusChip(statusText = "Current", textColor = MaterialTheme.colorScheme.primary, backgroundColor = MaterialTheme.colorScheme.primaryContainer)
                                        } else if (isFull) {
                                            VedaStatusChip(statusText = "FULL", textColor = MaterialTheme.colorScheme.error, backgroundColor = MaterialTheme.colorScheme.errorSoft)
                                        } else {
                                            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
