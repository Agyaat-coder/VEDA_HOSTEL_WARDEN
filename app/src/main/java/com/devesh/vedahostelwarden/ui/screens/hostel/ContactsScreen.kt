package com.devesh.vedahostelwarden.ui.screens.hostel

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.HostelContact
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.HostelViewModel

enum class ContactFilterTab {
    ALL,
    ACTIVE,
    INACTIVE
}

@Composable
fun ContactsScreen(
    hostelViewModel: HostelViewModel,
    onNavigateBack: () -> Unit
) {
    val contacts by hostelViewModel.contacts.collectAsState()

    var selectedTab by remember { mutableStateOf(ContactFilterTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var contactToDelete by remember { mutableStateOf<HostelContact?>(null) }

    val filteredContacts = remember(contacts, selectedTab, searchQuery) {
        contacts.filter { contact ->
            val matchesTab = when (selectedTab) {
                ContactFilterTab.ALL -> true
                ContactFilterTab.ACTIVE -> contact.isActive
                ContactFilterTab.INACTIVE -> !contact.isActive
            }
            val matchesSearch = searchQuery.isBlank() ||
                    contact.name.contains(searchQuery, ignoreCase = true) ||
                    contact.role.contains(searchQuery, ignoreCase = true) ||
                    contact.department.contains(searchQuery, ignoreCase = true) ||
                    contact.phone.contains(searchQuery, ignoreCase = true) ||
                    contact.phoneNumber.contains(searchQuery, ignoreCase = true) ||
                    contact.email.contains(searchQuery, ignoreCase = true)
            matchesTab && matchesSearch
        }.sortedWith(compareBy({ it.priority }, { it.name }))
    }

    val activeCount = remember(contacts) { contacts.count { it.isActive } }
    val inactiveCount = remember(contacts) { contacts.count { !it.isActive } }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Important Contacts",
                subtitle = "$activeCount active contacts",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Contact")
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

            // Filter Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                ContactFilterTab.values().forEach { tab ->
                    val isSelected = selectedTab == tab
                    val tabCount = when (tab) {
                        ContactFilterTab.ALL -> contacts.size
                        ContactFilterTab.ACTIVE -> activeCount
                        ContactFilterTab.INACTIVE -> inactiveCount
                    }
                    val labelText = when (tab) {
                        ContactFilterTab.ALL -> "All ($tabCount)"
                        ContactFilterTab.ACTIVE -> "Active ($tabCount)"
                        ContactFilterTab.INACTIVE -> "Inactive ($tabCount)"
                    }

                    Box(
                        modifier = Modifier
                            .clip(VedaShapes.small)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { selectedTab = tab }
                            .padding(horizontal = VedaSpacing.md, vertical = VedaSpacing.sm),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            // Search Bar
            VedaTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "",
                placeholder = "Search contact by name, role, phone, or email...",
                leadingIcon = Icons.Filled.Search
            )

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            if (filteredContacts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    VedaEmptyState(
                        title = if (contacts.isEmpty()) "No Contacts Yet" else "No Matching Contacts",
                        message = if (contacts.isEmpty()) "Add hostel contacts to help students quickly reach hostel staff and emergency desks." else "Try adjusting your search query or filter tab.",
                        icon = Icons.Filled.Contacts,
                        actionText = if (contacts.isEmpty()) "Add Contact" else null,
                        onActionClick = if (contacts.isEmpty()) { { showAddDialog = true } } else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = VedaSpacing.bottomListPadding),
                    verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    items(filteredContacts, key = { it.contactId }) { contact ->
                        WardenContactCard(
                            contact = contact,
                            onToggleActive = {
                                hostelViewModel.updateContact(contact.copy(isActive = !contact.isActive), onSuccess = {})
                            },
                            onDelete = { contactToDelete = contact }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val context = LocalContext.current
        AddContactDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, role, dept, phone, email, isEmergency, isActive ->
                hostelViewModel.addContactWithDetails(
                    name = name,
                    role = role,
                    department = dept,
                    phone = phone,
                    email = email,
                    isEmergency = isEmergency,
                    isActive = isActive,
                    onSuccess = { showAddDialog = false },
                    onError = { err -> Toast.makeText(context, err, Toast.LENGTH_LONG).show() }
                )
            }
        )
    }

    if (contactToDelete != null) {
        val contact = contactToDelete!!
        AlertDialog(
            onDismissRequest = { contactToDelete = null },
            title = {
                Text(
                    text = "Delete Contact?",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete '${contact.name}'? This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cId = contact.contactId
                        contactToDelete = null
                        hostelViewModel.deleteContact(cId)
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
                TextButton(onClick = { contactToDelete = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = VedaShapes.large
        )
    }
}

@Composable
fun WardenContactCard(
    contact: HostelContact,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current

    VedaCard(
        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
        borderColor = MaterialTheme.colorScheme.outline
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
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (contact.isEmergency) MaterialTheme.colorScheme.errorSoft else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Phone,
                        contentDescription = null,
                        tint = if (contact.isEmergency) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(VedaSpacing.md))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.width(VedaSpacing.xs))
                        VedaStatusChip(
                            statusText = if (contact.isActive) "ACTIVE" else "INACTIVE",
                            textColor = if (contact.isActive) MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.warning,
                            backgroundColor = if (contact.isActive) MaterialTheme.colorScheme.successSoft else MaterialTheme.colorScheme.warningSoft
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${contact.role}${if (contact.department.isNotBlank()) " • ${contact.department}" else ""} • ${contact.phone.ifBlank { contact.phoneNumber }}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (contact.phone.isNotBlank() || contact.phoneNumber.isNotBlank()) {
                    VedaIconButton(
                        icon = Icons.Filled.Call,
                        contentDescription = "Call ${contact.name}",
                        onClick = {
                            val num = contact.phone.ifBlank { contact.phoneNumber }
                            try {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Cannot open dialer: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        tint = MaterialTheme.colorScheme.success
                    )
                }

                VedaIconButton(
                    icon = if (contact.isActive) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (contact.isActive) "Deactivate" else "Activate",
                    onClick = onToggleActive,
                    tint = if (contact.isActive) MaterialTheme.colorScheme.warning else MaterialTheme.colorScheme.success
                )

                VedaIconButton(
                    icon = Icons.Filled.Delete,
                    contentDescription = "Delete Contact",
                    onClick = onDelete,
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun AddContactDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, String, Boolean, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("Administration") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var isEmergency by remember { mutableStateOf(false) }
    var isActive by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add Hostel Contact",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                VedaTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Contact Name *",
                    placeholder = "e.g. Dr. S. Mishra",
                    leadingIcon = Icons.Filled.Person
                )
                VedaTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = "Role / Designation *",
                    placeholder = "e.g. Chief Warden",
                    leadingIcon = Icons.Filled.Contacts
                )
                VedaTextField(
                    value = department,
                    onValueChange = { department = it },
                    label = "Department",
                    placeholder = "e.g. Administration"
                )
                VedaTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = "Phone Number *",
                    placeholder = "e.g. +91 98765 43210",
                    leadingIcon = Icons.Filled.Phone
                )
                VedaTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "Email Address (Optional)",
                    placeholder = "e.g. warden@veda.edu.in",
                    leadingIcon = Icons.Filled.Email
                )

                Spacer(modifier = Modifier.height(VedaSpacing.xs))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isEmergency,
                            onCheckedChange = { isEmergency = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = MaterialTheme.colorScheme.error,
                                uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        Text(
                            text = "Emergency",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = MaterialTheme.colorScheme.primary,
                                uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        Text(
                            text = "Active",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.error
                        )
                    )
                }
            }
        },
        confirmButton = {
            VedaButton(
                text = "Add Contact",
                onClick = {
                    val trimmedName = name.trim()
                    val trimmedPhone = phone.trim()
                    val trimmedEmail = email.trim()
                    when {
                        trimmedName.isBlank() -> validationError = "Contact name is required."
                        trimmedPhone.isBlank() -> validationError = "Phone number is required."
                        trimmedEmail.isNotBlank() && !trimmedEmail.contains("@") -> validationError = "Enter a valid email address."
                        else -> {
                            validationError = null
                            onAdd(trimmedName, role.trim().ifBlank { "Hostel Staff" }, department.trim(), trimmedPhone, trimmedEmail, isEmergency, isActive)
                        }
                    }
                }
            )
        },
        dismissButton = {
            VedaOutlinedButton(
                text = "Cancel",
                onClick = onDismiss
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = VedaShapes.large
    )
}
