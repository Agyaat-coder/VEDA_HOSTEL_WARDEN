package com.devesh.vedahostelwarden.ui.screens.notices
import com.devesh.vedahostelwarden.ui.components.rememberFormBack

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import com.devesh.vedahostelwarden.data.model.TargetAudience
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.NoticeViewModel

val NOTICE_CATEGORIES = listOf("General", "Maintenance", "Mess", "Event", "Important")

@Composable
fun CreateNoticeScreen(
    noticeViewModel: NoticeViewModel,
    onNavigateBack: () -> Unit,
    onNoticePublished: () -> Unit
) {
    var title by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var message by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var selectedCategory by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("General") }
    var isPublished by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val leaveForm = rememberFormBack(title.isNotBlank() || message.isNotBlank() || selectedCategory != "General" || !isPublished, isSaving, onNavigateBack)

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Create Notice",
                subtitle = "Share an update with your hostel",
                showBackButton = true,
                onBackClick = leaveForm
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
                VedaSectionHeader(title = "Notice Details")
                Spacer(modifier = Modifier.height(VedaSpacing.md))

                VedaTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = "Notice Title *",
                    placeholder = "e.g. Water Supply Maintenance",
                    leadingIcon = Icons.Filled.Title,
                    readOnly = isSaving
                )

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                VedaSectionHeader(title = "Category")
                Spacer(modifier = Modifier.height(VedaSpacing.xs))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NOTICE_CATEGORIES.forEach { cat ->
                        val isSelected = selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .clip(VedaShapes.small)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                VedaTextField(
                    value = message,
                    onValueChange = {
                        message = it
                        errorMessage = null
                    },
                    label = "Announcement Body *",
                    placeholder = "Enter full notice details here...",
                    singleLine = false,
                    modifier = Modifier.heightIn(min = 120.dp),
                    readOnly = isSaving
                )

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                // Publish Option Row
                VedaCard(
                    onClick = { isPublished = !isPublished },
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    shape = VedaShapes.medium,
                    contentPadding = VedaSpacing.md
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isPublished) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = null,
                                tint = if (isPublished) MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.warning,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(VedaSpacing.sm))
                            Column {
                                Text(
                                    text = if (isPublished) "Publish Immediately" else "Save as Draft (Unpublished)",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = if (isPublished) "Students can view this notice now" else "Notice stays hidden from students until published",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }

                        Switch(
                            checked = isPublished,
                            onCheckedChange = { isPublished = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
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
                    text = if (isSaving) "Saving Notice..." else if (isPublished) "Publish Notice" else "Save as Draft",
                    icon = if (isPublished) Icons.Filled.Send else Icons.Filled.Save,
                    enabled = !isSaving,
                    isLoading = isSaving,
                    onClick = {
                        val trimmedTitle = title.trim()
                        val trimmedMsg = message.trim()

                        if (trimmedTitle.isBlank() || trimmedMsg.isBlank()) {
                            errorMessage = "Please enter both title and message (*)"
                        } else {
                            focus.clearFocus()
                            isSaving = true
                            errorMessage = null
                            noticeViewModel.createNotice(
                                title = trimmedTitle,
                                message = trimmedMsg,
                                category = selectedCategory,
                                targetAudience = TargetAudience.ALL_STUDENTS,
                                targetDetail = "All Students",
                                isPublished = isPublished,
                                onSuccess = {
                                    isSaving = false
                                    onNoticePublished()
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
