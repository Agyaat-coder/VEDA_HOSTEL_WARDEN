package com.devesh.vedahostelwarden.ui.screens.hostel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
fun ManageRoomsScreen(
    hostelViewModel: HostelViewModel,
    studentViewModel: StudentViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToRoomDetails: (String) -> Unit
) {
    val hostel by hostelViewModel.hostel.collectAsState()
    val rooms by hostelViewModel.rooms.collectAsState()
    val students by studentViewModel.students.collectAsState()

    val floors = remember(rooms) {
        val list = rooms.map { it.floor }.distinct().sortedWith { f1, f2 -> RoomUtils.compareFloors(f1, f2) }
        listOf("All") + list
    }
    var selectedFloor by remember { mutableStateOf("All") }

    val filteredRooms = remember(rooms, selectedFloor) {
        if (selectedFloor == "All") rooms
        else rooms.filter { it.floor.equals(selectedFloor, ignoreCase = true) }
    }

    val totalOccupied = remember(rooms) { rooms.sumOf { it.occupied } }
    val totalCapacity = remember(rooms) { rooms.sumOf { it.capacity } }
    val totalAvailable = (totalCapacity - totalOccupied).coerceAtLeast(0)

    var showAddRoomDialog by remember { mutableStateOf(false) }
    var roomToEdit by remember { mutableStateOf<Room?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var actionSuccess by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Manage Rooms",
                subtitle = "${hostel?.name ?: "Hostel"} • ${rooms.size} Total Rooms",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    actionError = null
                    actionSuccess = null
                    showAddRoomDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Room")
            }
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

            // Action Notifications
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

            // Summary Stats Card
            VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${rooms.size}",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Total Rooms",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }

                    VerticalDivider(modifier = Modifier.height(32.dp), color = MaterialTheme.colorScheme.outline)

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$totalOccupied",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Occupied Slots",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }

                    VerticalDivider(modifier = Modifier.height(32.dp), color = MaterialTheme.colorScheme.outline)

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$totalAvailable",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = if (totalAvailable > 0) MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Open Slots",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            // Floor Selection Pills Row
            if (floors.isNotEmpty()) {
                VedaSectionHeader(title = "Filter by Floor")
                Spacer(modifier = Modifier.height(VedaSpacing.xs))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VedaSpacing.xs)
                ) {
                    items(floors) { floor ->
                        val isSelected = selectedFloor == floor
                        Box(
                            modifier = Modifier
                                .clip(VedaShapes.small)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { selectedFloor = floor }
                                .padding(horizontal = VedaSpacing.md, vertical = VedaSpacing.sm),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = floor,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(VedaSpacing.md))
            }

            if (filteredRooms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    VedaEmptyState(
                        title = "No Rooms Found",
                        message = if (selectedFloor == "All") "No rooms configured yet. Tap '+' to create a room." else "No rooms configured for $selectedFloor yet.",
                        icon = Icons.Filled.Bed
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = VedaSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    items(filteredRooms, key = { it.roomId }) { room ->
                        val roomNorm = remember(room) { RoomUtils.normalizeRoomNumber(room.roomNumber) }
                        val inmates = remember(students, roomNorm) {
                            students.filter { RoomUtils.normalizeRoomNumber(it.roomNumber) == roomNorm }
                        }

                        ExpandedRoomCard(
                            room = room,
                            inmates = inmates,
                            onEditClick = {
                                actionError = null
                                actionSuccess = null
                                roomToEdit = room
                            },
                            onManageInmatesClick = {
                                onNavigateToRoomDetails(room.roomId)
                            }
                        )
                    }
                }
            }
        }
    }

    // Add Room Dialog
    if (showAddRoomDialog) {
        AddRoomDialog(
            onDismiss = { showAddRoomDialog = false },
            onSave = { roomNum, floorName, cap ->
                hostelViewModel.addRoom(
                    roomNumber = roomNum,
                    floor = floorName,
                    capacity = cap,
                    onSuccess = {
                        showAddRoomDialog = false
                        actionSuccess = "Room ${RoomUtils.formatRoomNumber(roomNum)} created successfully!"
                    },
                    onError = { err ->
                        actionError = err
                    }
                )
            }
        )
    }

    // Edit Room Dialog
    if (roomToEdit != null) {
        val targetRoom = roomToEdit!!
        EditRoomDialog(
            room = targetRoom,
            onDismiss = { roomToEdit = null },
            onSave = { newNum, newFloor, newCap ->
                hostelViewModel.updateRoom(
                    roomId = targetRoom.roomId,
                    oldRoomNumber = targetRoom.roomNumber,
                    newRoomNumber = newNum,
                    newFloor = newFloor,
                    newCapacity = newCap,
                    onSuccess = {
                        roomToEdit = null
                        actionSuccess = "Room updated successfully!"
                    },
                    onError = { err ->
                        actionError = err
                    }
                )
            }
        )
    }
}

@Composable
fun ExpandedRoomCard(
    room: Room,
    inmates: List<Student>,
    onEditClick: () -> Unit,
    onManageInmatesClick: () -> Unit
) {
    val available = (room.capacity - inmates.size).coerceAtLeast(0)

    VedaCard(
        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
        borderColor = MaterialTheme.colorScheme.outline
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
                        Icon(
                            imageVector = Icons.Filled.MeetingRoom,
                            contentDescription = null,
                            tint = if (room.isFull) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(VedaSpacing.md))
                    Column {
                        Text(
                            text = "Room ${room.roomNumber}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = room.floor,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                if (room.isFull) {
                    VedaStatusChip(
                        statusText = "FULL (${inmates.size}/${room.capacity})",
                        textColor = MaterialTheme.colorScheme.error,
                        backgroundColor = MaterialTheme.colorScheme.errorSoft
                    )
                } else {
                    VedaStatusChip(
                        statusText = "${inmates.size}/${room.capacity} Occupied",
                        textColor = MaterialTheme.colorScheme.success,
                        backgroundColor = MaterialTheme.colorScheme.successSoft
                    )
                }
            }

            Spacer(modifier = Modifier.height(VedaSpacing.sm))

            // Occupants list summary
            if (inmates.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(VedaShapes.small)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = VedaSpacing.sm, vertical = VedaSpacing.xs)
                ) {
                    inmates.forEach { student ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(VedaShapes.circle)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(VedaSpacing.xs))
                            Text(
                                text = "${student.fullName} (${student.rollNumber})",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }
                    if (available > 0) {
                        Text(
                            text = "+ $available open slot${if (available > 1) "s" else ""}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.success,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = "No inmates assigned • $available open slot${if (available > 1) "s" else ""}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(VedaSpacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onEditClick,
                    contentPadding = PaddingValues(horizontal = VedaSpacing.sm, vertical = VedaSpacing.xs)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit Room", style = MaterialTheme.typography.labelMedium)
                }

                Spacer(modifier = Modifier.width(VedaSpacing.xs))

                Button(
                    onClick = onManageInmatesClick,
                    contentPadding = PaddingValues(horizontal = VedaSpacing.md, vertical = VedaSpacing.xs)
                ) {
                    Icon(Icons.Filled.People, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Manage Inmates", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun AddRoomDialog(
    onDismiss: () -> Unit,
    onSave: (roomNumber: String, floor: String, capacity: Int) -> Unit
) {
    var roomNumber by remember { mutableStateOf("") }
    var floor by remember { mutableStateOf("Ground Floor") }
    var capacityText by remember { mutableStateOf("4") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(roomNumber) {
        val derived = RoomUtils.deriveFloorFromPrefix(roomNumber)
        if (derived != null) {
            floor = derived
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Room") },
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
                    placeholder = "e.g. G 26, F 23, S 15, 101"
                )

                VedaTextField(
                    value = floor,
                    onValueChange = { floor = it; errorMsg = null },
                    label = "Floor *",
                    placeholder = "e.g. Ground Floor, First Floor, Second Floor"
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
                    } else {
                        onSave(roomNumber, floor, capInt)
                    }
                }
            ) {
                Text("Save Room")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
