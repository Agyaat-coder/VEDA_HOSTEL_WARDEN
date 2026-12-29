package com.devesh.vedahostelwarden.ui.screens.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.SessionType
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.AttendanceViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CreateAttendanceSessionScreen(
    attendanceViewModel: AttendanceViewModel,
    onNavigateBack: () -> Unit,
    onSessionCreated: () -> Unit
) {
    var selectedType by remember { mutableStateOf(SessionType.MORNING) }
    var dateText by remember { mutableStateOf(SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())) }
    var startTime by remember { mutableStateOf("07:00 AM") }
    var endTime by remember { mutableStateOf("09:00 AM") }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedType) {
        if (selectedType == SessionType.MORNING) {
            startTime = "07:00 AM"
            endTime = "09:00 AM"
        } else {
            startTime = "07:00 PM"
            endTime = "09:00 PM"
        }
    }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Create Attendance Session",
                subtitle = "Morning / Evening Session",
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

            VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                VedaSectionHeader(title = "Session Type")
                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    SessionTypeChip(
                        modifier = Modifier.weight(1f),
                        type = SessionType.MORNING,
                        isSelected = selectedType == SessionType.MORNING,
                        onClick = { selectedType = SessionType.MORNING }
                    )
                    SessionTypeChip(
                        modifier = Modifier.weight(1f),
                        type = SessionType.EVENING,
                        isSelected = selectedType == SessionType.EVENING,
                        onClick = { selectedType = SessionType.EVENING }
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                VedaTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = "Date",
                    placeholder = "e.g. 02 Oct 2026",
                    leadingIcon = Icons.Filled.DateRange
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    VedaTextField(
                        modifier = Modifier.weight(1f),
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = "Start Time",
                        placeholder = "07:00 AM",
                        leadingIcon = Icons.Filled.AccessTime
                    )
                    VedaTextField(
                        modifier = Modifier.weight(1f),
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = "End Time",
                        placeholder = "09:00 AM",
                        leadingIcon = Icons.Filled.AccessTime
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                // Info Callout
                VedaCard(
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    shape = VedaShapes.medium,
                    contentPadding = VedaSpacing.md
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(VedaSpacing.sm))
                        Text(
                            text = "Students will be able to mark their presence during this session window.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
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
                    text = "Create Session",
                    icon = Icons.Filled.Check,
                    onClick = {
                        attendanceViewModel.createSession(
                            sessionType = selectedType,
                            date = dateText,
                            startTime = startTime,
                            endTime = endTime,
                            onSuccess = onSessionCreated,
                            onError = { err -> errorMessage = err }
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.bottomListPadding))
        }
    }
}

@Composable
fun SessionTypeChip(
    modifier: Modifier = Modifier,
    type: SessionType,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(VedaShapes.medium)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
            )
            .clickable { onClick() }
            .padding(vertical = VedaSpacing.md, horizontal = VedaSpacing.md),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (type == SessionType.MORNING) Icons.Filled.WbSunny else Icons.Filled.NightsStay,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.warning,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(VedaSpacing.sm))
            Text(
                text = type.name.lowercase().replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleMedium.copy(
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}
