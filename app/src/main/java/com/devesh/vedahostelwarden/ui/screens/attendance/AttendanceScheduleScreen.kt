package com.devesh.vedahostelwarden.ui.screens.attendance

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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.repository.RepositoryProvider
import com.devesh.vedahostelwarden.data.util.AttendanceScheduleValidator
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

private enum class ScheduleTimeField {
    MORNING_START,
    MORNING_END,
    EVENING_START,
    EVENING_END
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScheduleScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val attendanceRepo = remember { RepositoryProvider.attendanceRepository }
    val scheduleState by attendanceRepo.schedule.collectAsState()

    var morningStart by remember { mutableStateOf(scheduleState?.morningStart ?: "07:00") }
    var morningEnd by remember { mutableStateOf(scheduleState?.morningEnd ?: "09:00") }
    var eveningStart by remember { mutableStateOf(scheduleState?.eveningStart ?: "19:00") }
    var eveningEnd by remember { mutableStateOf(scheduleState?.eveningEnd ?: "21:00") }

    var activeTimeField by remember { mutableStateOf<ScheduleTimeField?>(null) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(scheduleState) {
        scheduleState?.let {
            morningStart = it.morningStart
            morningEnd = it.morningEnd
            eveningStart = it.eveningStart
            eveningEnd = it.eveningEnd
        }
    }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Attendance Schedule",
                subtitle = "Configure daily recurring attendance windows",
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
                VedaSectionHeader(title = "Daily Recurring Schedule")

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                // MORNING SESSION TIME WINDOWS
                Text(
                    text = "MORNING SESSION WINDOW",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    TimePickerCard(
                        modifier = Modifier.weight(1f),
                        label = "Morning Start",
                        timeValue = morningStart,
                        icon = Icons.Filled.WbSunny,
                        onClick = {
                            if (!isSaving) {
                                activeTimeField = ScheduleTimeField.MORNING_START
                            }
                        }
                    )

                    TimePickerCard(
                        modifier = Modifier.weight(1f),
                        label = "Morning End",
                        timeValue = morningEnd,
                        icon = Icons.Filled.WbSunny,
                        onClick = {
                            if (!isSaving) {
                                activeTimeField = ScheduleTimeField.MORNING_END
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.lg))

                // EVENING SESSION TIME WINDOWS
                Text(
                    text = "EVENING SESSION WINDOW",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    TimePickerCard(
                        modifier = Modifier.weight(1f),
                        label = "Evening Start",
                        timeValue = eveningStart,
                        icon = Icons.Filled.NightsStay,
                        onClick = {
                            if (!isSaving) {
                                activeTimeField = ScheduleTimeField.EVENING_START
                            }
                        }
                    )

                    TimePickerCard(
                        modifier = Modifier.weight(1f),
                        label = "Evening End",
                        timeValue = eveningEnd,
                        icon = Icons.Filled.NightsStay,
                        onClick = {
                            if (!isSaving) {
                                activeTimeField = ScheduleTimeField.EVENING_END
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.lg))

                // AUTHORITATIVE TIMEZONE (READ-ONLY)
                VedaCard(
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    shape = VedaShapes.medium,
                    contentPadding = VedaSpacing.md
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(VedaSpacing.sm))
                            Column {
                                Text(
                                    text = "Authoritative Timezone",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                                Text(
                                    text = "Asia/Kolkata (IST)",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                        VedaStatusChip(
                            statusText = "LOCKED",
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            backgroundColor = MaterialTheme.colorScheme.surfaceVariant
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

                if (successMessage != null) {
                    Spacer(modifier = Modifier.height(VedaSpacing.md))
                    Text(
                        text = successMessage!!,
                        color = MaterialTheme.colorScheme.success,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.xl))

                VedaButton(
                    text = if (isSaving) "Saving Schedule..." else "Save Attendance Schedule",
                    icon = Icons.Filled.Check,
                    enabled = !isSaving,
                    isLoading = isSaving,
                    onClick = {
                        val validation = AttendanceScheduleValidator.validateSchedule(
                            morningStart, morningEnd, eveningStart, eveningEnd
                        )
                        if (validation.isFailure) {
                            errorMessage = validation.exceptionOrNull()?.message ?: "Invalid schedule input."
                        } else {
                            isSaving = true
                            errorMessage = null
                            scope.launch {
                                val res = attendanceRepo.saveAttendanceSchedule(
                                    context, morningStart, morningEnd, eveningStart, eveningEnd
                                )
                                isSaving = false
                                res.onSuccess {
                                    successMessage = "Schedule saved successfully! Applies daily automatically."
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Failed to save schedule."
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    // Material 3 Time Picker Dialog
    if (activeTimeField != null) {
        val currentStr = when (activeTimeField!!) {
            ScheduleTimeField.MORNING_START -> morningStart
            ScheduleTimeField.MORNING_END -> morningEnd
            ScheduleTimeField.EVENING_START -> eveningStart
            ScheduleTimeField.EVENING_END -> eveningEnd
        }

        val fieldTitle = when (activeTimeField!!) {
            ScheduleTimeField.MORNING_START -> "Select Morning Start Time"
            ScheduleTimeField.MORNING_END -> "Select Morning End Time"
            ScheduleTimeField.EVENING_START -> "Select Evening Start Time"
            ScheduleTimeField.EVENING_END -> "Select Evening End Time"
        }

        VedaTimePickerDialog(
            initialTimeStr = currentStr,
            title = fieldTitle,
            onTimeSelected = { formattedTime ->
                when (activeTimeField!!) {
                    ScheduleTimeField.MORNING_START -> morningStart = formattedTime
                    ScheduleTimeField.MORNING_END -> morningEnd = formattedTime
                    ScheduleTimeField.EVENING_START -> eveningStart = formattedTime
                    ScheduleTimeField.EVENING_END -> eveningEnd = formattedTime
                }
                errorMessage = null
                successMessage = null
                activeTimeField = null
            },
            onDismiss = {
                activeTimeField = null
            }
        )
    }
}

@Composable
private fun TimePickerCard(
    modifier: Modifier = Modifier,
    label: String,
    timeValue: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    VedaCard(
        modifier = modifier,
        onClick = onClick,
        backgroundColor = MaterialTheme.colorScheme.surface,
        shape = VedaShapes.medium,
        contentPadding = VedaSpacing.md
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = timeValue,
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VedaTimePickerDialog(
    initialTimeStr: String,
    title: String,
    onTimeSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val parts = initialTimeStr.split(":")
    val initialHour = parts.getOrNull(0)?.toIntOrNull() ?: 7
    val initialMinute = parts.getOrNull(1)?.toIntOrNull() ?: 0

    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val hour = timePickerState.hour
                    val minute = timePickerState.minute
                    val formatted = String.format(Locale.US, "%02d:%02d", hour, minute)
                    onTimeSelected(formatted)
                }
            ) {
                Text("Confirm", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            )
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(state = timePickerState)
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = VedaShapes.large
    )
}
