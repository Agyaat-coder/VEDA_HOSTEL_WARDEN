package com.devesh.vedahostelwarden.ui.screens.more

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.ProfileViewModel

@Composable
fun ProfileScreen(
    profileViewModel: ProfileViewModel,
    onNavigateBack: () -> Unit
) {
    val warden by profileViewModel.warden.collectAsState()
    val hostel by profileViewModel.hostel.collectAsState()

    var name by remember { mutableStateOf(warden?.name ?: "") }
    var phone by remember { mutableStateOf(warden?.phone ?: "") }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(warden) {
        warden?.let {
            name = it.name
            phone = it.phone
        }
    }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Warden Profile",
                subtitle = "Account & Personal Details",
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

            // Profile Brief Card
            VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val initials = remember(warden?.name) {
                        val parts = (warden?.name?.takeIf { it.isNotBlank() } ?: "Warden").trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
                        when {
                            parts.isEmpty() -> "W"
                            parts.size == 1 -> parts[0].take(1).uppercase()
                            else -> "${parts[0].take(1)}${parts.last().take(1)}".uppercase()
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    Text(
                        text = warden?.name ?: "Warden Name",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "${warden?.role?.uppercase() ?: "WARDEN"} • ${hostel?.name ?: "No Hostel Assigned"}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            // Editable Profile Form Card
            VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                VedaSectionHeader(title = "Profile Information")
                Spacer(modifier = Modifier.height(VedaSpacing.md))

                VedaTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                        successMessage = null
                    },
                    label = "Full Name *",
                    placeholder = "e.g. Dr. S. Mishra",
                    leadingIcon = Icons.Filled.Person,
                    readOnly = isSaving
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        errorMessage = null
                        successMessage = null
                    },
                    label = "Phone Number *",
                    placeholder = "e.g. +91 98765 43210",
                    leadingIcon = Icons.Filled.Phone,
                    readOnly = isSaving
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = warden?.email ?: "",
                    onValueChange = {},
                    label = "Email Address (Read-Only)",
                    leadingIcon = Icons.Filled.Email,
                    readOnly = true
                )

                Spacer(modifier = Modifier.height(VedaSpacing.sm))

                VedaTextField(
                    value = hostel?.name ?: "No Hostel Assigned",
                    onValueChange = {},
                    label = "Assigned Hostel (Read-Only)",
                    leadingIcon = Icons.Filled.Domain,
                    readOnly = true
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
                    text = if (isSaving) "Saving Changes..." else "Save Profile",
                    icon = Icons.Filled.Check,
                    enabled = !isSaving,
                    isLoading = isSaving,
                    onClick = {
                        if (name.isBlank()) {
                            errorMessage = "Full name cannot be empty."
                        } else {
                            isSaving = true
                            errorMessage = null
                            profileViewModel.updateWardenProfile(
                                name = name,
                                phone = phone,
                                onSuccess = {
                                    isSaving = false
                                    successMessage = "Profile updated successfully!"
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
