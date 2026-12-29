package com.devesh.vedahostelwarden.ui.screens.more

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*

@Composable
fun HelpFeedbackScreen(
    onNavigateBack: () -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var sentMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Help & Feedback",
                subtitle = "Contact VEDA Tech Support",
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
                VedaSectionHeader(title = "Submit Support Request")
                Spacer(modifier = Modifier.height(VedaSpacing.md))

                VedaTextField(
                    value = subject,
                    onValueChange = {
                        subject = it
                        sentMessage = null
                    },
                    label = "Issue Subject *",
                    placeholder = "e.g. Room allocation query",
                    readOnly = isSubmitting
                )

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                VedaTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        sentMessage = null
                    },
                    label = "Detailed Feedback *",
                    placeholder = "Describe your query or suggestion in detail...",
                    singleLine = false,
                    modifier = Modifier.heightIn(min = 120.dp),
                    readOnly = isSubmitting
                )

                if (sentMessage != null) {
                    Spacer(modifier = Modifier.height(VedaSpacing.md))
                    Text(
                        text = sentMessage!!,
                        color = MaterialTheme.colorScheme.success,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.xl))

                VedaButton(
                    text = if (isSubmitting) "Submitting..." else "Submit Feedback",
                    icon = Icons.Filled.Send,
                    enabled = !isSubmitting,
                    isLoading = isSubmitting,
                    onClick = {
                        if (subject.isNotBlank() && description.isNotBlank()) {
                            isSubmitting = true
                            sentMessage = "Feedback submitted successfully! Our tech support team will get back to you."
                            isSubmitting = false
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.bottomListPadding))
        }
    }
}
