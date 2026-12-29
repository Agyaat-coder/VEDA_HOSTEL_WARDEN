package com.devesh.vedahostelwarden.ui.screens.hostel

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.HostelViewModel

@Composable
fun EditHostelScreen(
    hostelViewModel: HostelViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val currentHostel by hostelViewModel.hostel.collectAsState()

    var name by remember(currentHostel) { mutableStateOf(currentHostel?.name ?: "") }
    var location by remember(currentHostel) { mutableStateOf(currentHostel?.location ?: "") }
    var address by remember(currentHostel) { mutableStateOf(currentHostel?.address ?: "") }
    var city by remember(currentHostel) { mutableStateOf(currentHostel?.city ?: "") }
    var state by remember(currentHostel) { mutableStateOf(currentHostel?.state ?: "") }
    var pinCode by remember(currentHostel) { mutableStateOf(currentHostel?.pinCode ?: "") }
    var description by remember(currentHostel) { mutableStateOf(currentHostel?.description ?: "") }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Edit Hostel Details",
                subtitle = currentHostel?.name ?: "Hostel Overview",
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
                VedaSectionHeader(title = "Hostel Identity & Location")
                Spacer(modifier = Modifier.height(VedaSpacing.md))

                VedaTextField(
                    value = name,
                    onValueChange = { name = it; errorMessage = null; successMessage = null },
                    label = "Hostel Name *",
                    placeholder = "e.g. Charak Chatras",
                    leadingIcon = Icons.Filled.Domain,
                    readOnly = isSaving
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = location,
                    onValueChange = { location = it; errorMessage = null; successMessage = null },
                    label = "Campus Location",
                    placeholder = "e.g. North Campus, Block A",
                    leadingIcon = Icons.Filled.Place,
                    readOnly = isSaving
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = address,
                    onValueChange = { address = it; errorMessage = null; successMessage = null },
                    label = "Street Address",
                    placeholder = "e.g. Sector 14, University Road",
                    leadingIcon = Icons.Filled.Home,
                    readOnly = isSaving
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    VedaTextField(
                        modifier = Modifier.weight(1f),
                        value = city,
                        onValueChange = { city = it; errorMessage = null; successMessage = null },
                        label = "City",
                        placeholder = "e.g. New Delhi",
                        readOnly = isSaving
                    )
                    VedaTextField(
                        modifier = Modifier.weight(1f),
                        value = state,
                        onValueChange = { state = it; errorMessage = null; successMessage = null },
                        label = "State",
                        placeholder = "e.g. Delhi",
                        readOnly = isSaving
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = pinCode,
                    onValueChange = { pinCode = it; errorMessage = null; successMessage = null },
                    label = "PIN Code",
                    placeholder = "e.g. 110001",
                    readOnly = isSaving
                )

                Spacer(modifier = Modifier.height(VedaSpacing.lg))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(VedaSpacing.lg))

                VedaSectionHeader(title = "Guidelines & Description")
                Spacer(modifier = Modifier.height(VedaSpacing.md))

                VedaTextField(
                    value = description,
                    onValueChange = { description = it; errorMessage = null; successMessage = null },
                    label = "Description",
                    placeholder = "Hostel guidelines, description...",
                    singleLine = false,
                    modifier = Modifier.heightIn(min = 80.dp),
                    readOnly = isSaving
                )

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
                    text = if (isSaving) "Saving Changes..." else "Save Changes",
                    icon = Icons.Filled.Save,
                    enabled = !isSaving,
                    isLoading = isSaving,
                    onClick = {
                        if (name.isBlank()) {
                            errorMessage = "Hostel name cannot be empty."
                        } else {
                            isSaving = true
                            errorMessage = null
                            successMessage = null
                            hostelViewModel.updateHostel(
                                context = context,
                                name = name,
                                location = location,
                                address = address,
                                city = city,
                                state = state,
                                pinCode = pinCode,
                                description = description,
                                onSuccess = {
                                    isSaving = false
                                    successMessage = "Hostel details updated successfully!"
                                },
                                onError = { err ->
                                    isSaving = false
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
}
