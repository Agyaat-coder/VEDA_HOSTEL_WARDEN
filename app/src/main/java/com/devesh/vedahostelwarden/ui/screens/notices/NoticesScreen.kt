package com.devesh.vedahostelwarden.ui.screens.notices
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.Notice
import com.devesh.vedahostelwarden.data.repository.formatAuthorDisplayName
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.NoticeViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class NoticeFilterTab {
    ALL,
    PUBLISHED,
    UNPUBLISHED
}

@Composable
fun NoticesScreen(
    noticeViewModel: NoticeViewModel,
    onCreateNoticeClick: () -> Unit
) {
    val notices by noticeViewModel.notices.collectAsState()

    var selectedTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(NoticeFilterTab.ALL) }
    var searchQuery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var selectedDetailNotice by remember { mutableStateOf<Notice?>(null) }
    var noticeToDelete by remember { mutableStateOf<Notice?>(null) }
    var noticeToTogglePublish by remember { mutableStateOf<Notice?>(null) }

    val filteredNotices = remember(notices, selectedTab, searchQuery) {
        notices.filter { notice ->
            val matchesTab = when (selectedTab) {
                NoticeFilterTab.ALL -> true
                NoticeFilterTab.PUBLISHED -> notice.isActive
                NoticeFilterTab.UNPUBLISHED -> !notice.isActive
            }
            val matchesSearch = searchQuery.isBlank() ||
                    notice.title.contains(searchQuery, ignoreCase = true) ||
                    notice.message.contains(searchQuery, ignoreCase = true) ||
                    notice.description.contains(searchQuery, ignoreCase = true) ||
                    notice.category.contains(searchQuery, ignoreCase = true)
            matchesTab && matchesSearch
        }
    }

    val publishedCount = remember(notices) { notices.count { it.isActive } }
    val unpublishedCount = remember(notices) { notices.count { !it.isActive } }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Notices",
                subtitle = "$publishedCount published notices"
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                top = 16.dp,
                start = 24.dp,
                end = 24.dp,
                bottom = 120.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Item 1: Search Bar
            item {
                VedaSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Title, message or category"
                )
            }

            // Item 2: Filter Chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NoticeFilterTab.values().forEach { tab ->
                        val isSelected = selectedTab == tab
                        val tabCount = when (tab) {
                            NoticeFilterTab.ALL -> notices.size
                            NoticeFilterTab.PUBLISHED -> publishedCount
                            NoticeFilterTab.UNPUBLISHED -> unpublishedCount
                        }
                        val labelText = when (tab) {
                            NoticeFilterTab.ALL -> "All ($tabCount)"
                            NoticeFilterTab.PUBLISHED -> "Published ($tabCount)"
                            NoticeFilterTab.UNPUBLISHED -> "Drafts ($tabCount)"
                        }

                        VedaFilterChip(
                            text = labelText,
                            selected = isSelected,
                            onClick = { selectedTab = tab }
                        )
                    }
                }
            }

            // Item 3+: Empty State or Notice Cards List
            if (filteredNotices.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        VedaEmptyState(
                            title = if (notices.isEmpty()) "No Notices Yet" else "No Matching Notices",
                            message = if (notices.isEmpty()) "Create a notice to share important updates with hostel students." else "Try adjusting your search query or filter tab.",
                            icon = Icons.Filled.Campaign,
                            actionText = if (notices.isEmpty()) "Create Notice" else null,
                            onActionClick = if (notices.isEmpty()) onCreateNoticeClick else null
                        )
                    }
                }
            } else {
                items(filteredNotices, key = { it.noticeId }) { notice ->
                    WardenNoticeCard(
                        notice = notice,
                        onClick = { selectedDetailNotice = notice },
                        onTogglePublish = { noticeToTogglePublish = notice },
                        onDelete = { noticeToDelete = notice }
                    )
                }
            }
        }
    }

    // Detail Dialog
    if (selectedDetailNotice != null) {
        val notice = selectedDetailNotice!!
        val authorDisplayName = remember(notice.createdByName, notice.createdBy) {
            formatAuthorDisplayName(notice.createdByName, notice.createdBy)
        }

        AlertDialog(
            onDismissRequest = { selectedDetailNotice = null },
            title = {
                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Category: ${notice.category.ifBlank { "General" }}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        VedaStatusPip(
                            statusText = if (notice.isActive) "PUBLISHED" else "DRAFT",
                            status = if (notice.isActive) "PUBLISHED" else "DRAFT"
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = notice.message.ifBlank { notice.description },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Published by $authorDisplayName",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedDetailNotice = null }) {
                    Text("Close", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = VedaShapes.large
        )
    }

    // Unpublish/Publish Confirmation Dialog
    if (noticeToTogglePublish != null) {
        val notice = noticeToTogglePublish!!
        val willPublish = !notice.isActive
        AlertDialog(
            onDismissRequest = { noticeToTogglePublish = null },
            title = {
                Text(
                    text = if (willPublish) "Publish Notice?" else "Unpublish Notice?",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text(
                    text = if (willPublish)
                        "This notice will become visible to all students in your hostel immediately."
                    else
                        "This notice will be hidden from students immediately.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nId = notice.noticeId
                        noticeToTogglePublish = null
                        noticeViewModel.togglePublishNotice(nId, willPublish, {}, {})
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (willPublish) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (willPublish) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text(if (willPublish) "Publish" else "Unpublish")
                }
            },
            dismissButton = {
                TextButton(onClick = { noticeToTogglePublish = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = VedaShapes.large
        )
    }

    // Delete Confirmation Dialog
    if (noticeToDelete != null) {
        val notice = noticeToDelete!!
        AlertDialog(
            onDismissRequest = { noticeToDelete = null },
            title = {
                Text(
                    text = "Delete Notice?",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete '${notice.title}'? This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nId = notice.noticeId
                        noticeToDelete = null
                        noticeViewModel.deleteNotice(nId)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { noticeToDelete = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = VedaShapes.large
        )
    }
}

@Composable
fun WardenNoticeCard(
    notice: Notice,
    onClick: () -> Unit,
    onTogglePublish: () -> Unit,
    onDelete: () -> Unit
) {
    val dateText = remember(notice.createdAt) {
        val dateSdf = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
        when (val cat = notice.createdAt) {
            is Long -> dateSdf.format(Date(cat))
            is Number -> dateSdf.format(Date(cat.toLong()))
            is com.google.firebase.Timestamp -> dateSdf.format(cat.toDate())
            is Date -> dateSdf.format(cat)
            is String -> {
                val asLong = cat.toLongOrNull()
                if (asLong != null) dateSdf.format(Date(asLong))
                else cat.ifBlank { "Today" }
            }
            else -> "Today"
        }
    }

    val authorDisplayName = remember(notice.createdByName, notice.createdBy) {
        formatAuthorDisplayName(notice.createdByName, notice.createdBy)
    }

    VedaCard(
        onClick = onClick,
        backgroundColor = MaterialTheme.colorScheme.surface,
        borderColor = MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(VedaShapes.small)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = notice.category.ifBlank { "General" },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                VedaStatusPip(
                    statusText = if (notice.isActive) "PUBLISHED" else "DRAFT",
                    status = if (notice.isActive) "PUBLISHED" else "DRAFT"
                )
            }

            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = notice.title,
            style = MaterialTheme.typography.titleMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = notice.message.ifBlank { notice.description },
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "By $authorDisplayName",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                VedaIconButton(
                    icon = if (notice.isActive) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (notice.isActive) "Unpublish" else "Publish",
                    onClick = onTogglePublish,
                    tint = if (notice.isActive) AmberWarning else EmeraldGreen
                )

                VedaIconButton(
                    icon = Icons.Filled.Delete,
                    contentDescription = "Delete Notice",
                    onClick = onDelete,
                    tint = CrimsonRed
                )
            }
        }
    }
}
