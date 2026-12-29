package com.devesh.vedahostelwarden.ui.screens.hostel

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.devesh.vedahostelwarden.R
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.HostelViewModel

@Composable
fun CreateHostelScreen(
    hostelViewModel: HostelViewModel,
    onNavigateBack: () -> Unit,
    onHostelCreated: () -> Unit,
    onNavigateToLogin: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val currentHostel by hostelViewModel.hostel.collectAsState()

    LaunchedEffect(currentHostel) {
        if (currentHostel != null && currentHostel!!.hostelId.isNotBlank()) {
            onHostelCreated()
        }
    }

    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }
    var pinCode by remember { mutableStateOf("") }
    var floorsText by remember { mutableStateOf("4") }
    var roomsText by remember { mutableStateOf("60") }
    var description by remember { mutableStateOf("") }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var isCreatedSuccess by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Create Hostel",
                subtitle = "Set up your hostel structure",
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

            if (isCreatedSuccess) {
                VedaCard(
                    backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                    borderColor = MaterialTheme.colorScheme.success
                ) {
                    Text(
                        text = "Hostel Created Successfully!",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = MaterialTheme.colorScheme.success,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(VedaSpacing.xs))
                    Text(
                        text = "Your hostel '$name' has been set up with $roomsText rooms across $floorsText floors.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Spacer(modifier = Modifier.height(VedaSpacing.lg))
                    VedaButton(
                        text = "Continue to Dashboard",
                        icon = Icons.Filled.Check,
                        containerColor = MaterialTheme.colorScheme.primary,
                        onClick = onHostelCreated
                    )
                }
            } else {
                VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                    // 1. HOSTEL DETAILS SECTION
                    VedaSectionHeader(title = "Hostel Details")
                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    VedaTextField(
                        value = name,
                        onValueChange = { name = it; errorMessage = null },
                        label = "Hostel Name *",
                        placeholder = "e.g. Charak Chatras",
                        leadingIcon = Icons.Filled.Domain,
                        readOnly = isSubmitting
                    )

                    Spacer(modifier = Modifier.height(VedaSpacing.sm))

                    VedaTextField(
                        value = location,
                        onValueChange = { location = it; errorMessage = null },
                        label = "Campus Block / Location",
                        placeholder = "e.g. North Campus, Block A",
                        leadingIcon = Icons.Filled.Place,
                        readOnly = isSubmitting
                    )

                    Spacer(modifier = Modifier.height(VedaSpacing.sm))

                    VedaTextField(
                        value = address,
                        onValueChange = { address = it; errorMessage = null },
                        label = "Street Address *",
                        placeholder = "e.g. Sector 14, University Road",
                        leadingIcon = Icons.Filled.Home,
                        readOnly = isSubmitting
                    )

                    Spacer(modifier = Modifier.height(VedaSpacing.sm))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                    ) {
                        VedaTextField(
                            modifier = Modifier.weight(1f),
                            value = city,
                            onValueChange = { city = it; errorMessage = null },
                            label = "City *",
                            placeholder = "e.g. New Delhi",
                            readOnly = isSubmitting
                        )
                        VedaTextField(
                            modifier = Modifier.weight(1f),
                            value = state,
                            onValueChange = { state = it; errorMessage = null },
                            label = "State *",
                            placeholder = "e.g. Delhi",
                            readOnly = isSubmitting
                        )
                    }

                    Spacer(modifier = Modifier.height(VedaSpacing.sm))

                    VedaTextField(
                        value = pinCode,
                        onValueChange = { pinCode = it; errorMessage = null },
                        label = "PIN Code *",
                        placeholder = "e.g. 110001",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        readOnly = isSubmitting
                    )

                    Spacer(modifier = Modifier.height(VedaSpacing.lg))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(VedaSpacing.lg))

                    // 2. BUILDING STRUCTURE SECTION
                    VedaSectionHeader(title = "Building Structure")
                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                    ) {
                        VedaTextField(
                            modifier = Modifier.weight(1f),
                            value = floorsText,
                            onValueChange = { floorsText = it; errorMessage = null },
                            label = "Number of Floors *",
                            placeholder = "4",
                            leadingIcon = Icons.Filled.Layers,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            readOnly = isSubmitting
                        )
                        VedaTextField(
                            modifier = Modifier.weight(1f),
                            value = roomsText,
                            onValueChange = { roomsText = it; errorMessage = null },
                            label = "Total Rooms *",
                            placeholder = "60",
                            leadingIcon = Icons.Filled.MeetingRoom,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            readOnly = isSubmitting
                        )
                    }

                    Spacer(modifier = Modifier.height(VedaSpacing.lg))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(VedaSpacing.lg))

                    // 3. DESCRIPTION SECTION
                    VedaSectionHeader(title = "Guidelines & Description")
                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    VedaTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = "Hostel Description (Optional)",
                        placeholder = "Brief description or guidelines for students...",
                        singleLine = false,
                        modifier = Modifier.heightIn(min = 80.dp),
                        readOnly = isSubmitting
                    )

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
                        text = if (isSubmitting) "Creating Hostel..." else "Create Hostel",
                        icon = Icons.Filled.Add,
                        enabled = !isSubmitting,
                        isLoading = isSubmitting,
                        onClick = {
                            val floorsInt = floorsText.toIntOrNull() ?: 0
                            val roomsInt = roomsText.toIntOrNull() ?: 0
                            val trimmedPin = pinCode.trim()

                            if (name.isBlank()) {
                                errorMessage = "Hostel name is required."
                            } else if (address.isBlank()) {
                                errorMessage = "Street address is required."
                            } else if (city.isBlank()) {
                                errorMessage = "City is required."
                            } else if (state.isBlank()) {
                                errorMessage = "State is required."
                            } else if (trimmedPin.length != 6 || !trimmedPin.all { it.isDigit() }) {
                                errorMessage = "Enter a valid 6-digit Indian PIN code."
                            } else if (floorsInt <= 0) {
                                errorMessage = "Number of floors must be greater than 0."
                            } else if (roomsInt <= 0) {
                                errorMessage = "Total rooms must be greater than 0."
                            } else {
                                isSubmitting = true
                                hostelViewModel.createHostel(
                                    context = context,
                                    name = name,
                                    location = location,
                                    address = address,
                                    city = city,
                                    state = state,
                                    pinCode = trimmedPin,
                                    floors = floorsInt,
                                    roomsCount = roomsInt,
                                    description = description,
                                    onSuccess = {
                                        isSubmitting = false
                                        isCreatedSuccess = true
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
            }

            if (!isCreatedSuccess) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = VedaSpacing.xs),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.already_have_account) + " ",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    TextButton(
                        onClick = {
                            if (onNavigateToLogin != null) {
                                onNavigateToLogin()
                            } else {
                                onNavigateBack()
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.sign_in_link),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(VedaSpacing.bottomListPadding))
        }
    }
}
