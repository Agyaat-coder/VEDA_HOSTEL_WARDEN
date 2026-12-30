package com.devesh.vedahostelwarden.ui.screens.hostel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.MessMenu
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.devesh.vedahostelwarden.viewmodel.MessMenuViewModel

val FIXED_WEEKLY_DAYS = listOf(
    "SUNDAY",
    "MONDAY",
    "TUESDAY",
    "WEDNESDAY",
    "THURSDAY",
    "FRIDAY",
    "SATURDAY"
)

val DAY_DISPLAY_NAMES = mapOf(
    "SUNDAY" to "Sunday",
    "MONDAY" to "Monday",
    "TUESDAY" to "Tuesday",
    "WEDNESDAY" to "Wednesday",
    "THURSDAY" to "Thursday",
    "FRIDAY" to "Friday",
    "SATURDAY" to "Saturday"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessMenuScreen(
    messMenuViewModel: MessMenuViewModel,
    hostelId: String,
    students: List<com.devesh.vedahostelwarden.data.model.Student>,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val menuList by messMenuViewModel.messMenu.collectAsState()

    var editingDay by remember { mutableStateOf<String?>(null) }
    var menuToDelete by remember { mutableStateOf<MessMenu?>(null) }

    val menuByDayMap = remember(menuList) {
        menuList.associateBy { it.dayOfWeek.trim().uppercase() }
    }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Mess menu",
                subtitle = "Manage meals for each day of the week",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = VedaSpacing.screenPaddingHorizontal,
                vertical = VedaSpacing.lg
            ),
            verticalArrangement = Arrangement.spacedBy(VedaSpacing.sectionSpacing)
        ) {
            item { MessCommitteeCard(hostelId, students) }
            // Day Selector Pills Row
            item {
                VedaSectionHeader(title = "Weekly Schedule")
                Spacer(modifier = Modifier.height(VedaSpacing.xs))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VedaSpacing.xs)
                ) {
                    items(FIXED_WEEKLY_DAYS) { dayKey ->
                        val displayName = DAY_DISPLAY_NAMES[dayKey] ?: dayKey
                        val shortName = displayName.take(3)
                        val hasMenu = menuByDayMap.containsKey(dayKey)

                        Box(
                            modifier = Modifier
                                .clip(VedaShapes.small)
                                .background(
                                    if (hasMenu) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { editingDay = dayKey }
                                .padding(horizontal = VedaSpacing.md, vertical = VedaSpacing.sm),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = shortName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (hasMenu) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            // Render all 7 fixed days in order
            items(FIXED_WEEKLY_DAYS, key = { it }) { dayKey ->
                val dayMenu = menuByDayMap[dayKey]
                val displayName = DAY_DISPLAY_NAMES[dayKey] ?: dayKey

                WardenDayMenuCard(
                    dayName = displayName,
                    menu = dayMenu,
                    onEditClick = { editingDay = dayKey },
                    onTogglePublish = {
                        if (dayMenu != null) {
                            messMenuViewModel.togglePublishMessMenu(dayMenu.menuId, !dayMenu.isPublished, {}, {})
                        }
                    },
                    onDeleteClick = {
                        if (dayMenu != null) {
                            menuToDelete = dayMenu
                        }
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(VedaSpacing.bottomListPadding))
            }
        }
    }

    // Day Menu Editor Modal Bottom Sheet
    if (editingDay != null) {
        val dayKey = editingDay!!
        val displayName = DAY_DISPLAY_NAMES[dayKey] ?: dayKey
        val existingMenu = menuByDayMap[dayKey] ?: MessMenu(dayOfWeek = dayKey, isPublished = true)

        DayMenuEditorModalBottomSheet(
            dayName = displayName,
            existingMenu = existingMenu,
            onDismiss = { editingDay = null },
            onSave = { b, l, d, note, isPub ->
                editingDay = null
                messMenuViewModel.saveDayMessMenu(
                    dayOfWeek = dayKey,
                    breakfast = b,
                    lunch = l,
                    dinner = d,
                    specialNote = note,
                    isPublished = isPub,
                    onSuccess = {
                        Toast.makeText(context, "$displayName menu saved.", Toast.LENGTH_SHORT).show()
                    },
                    onError = { err ->
                        Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                    }
                )
            }
        )
    }

    // Delete Confirmation Dialog
    if (menuToDelete != null) {
        val menu = menuToDelete!!
        val displayName = DAY_DISPLAY_NAMES[menu.dayOfWeek.uppercase()] ?: menu.dayOfWeek
        AlertDialog(
            onDismissRequest = { menuToDelete = null },
            title = {
                Text(
                    text = "Delete $displayName Menu?",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete the mess menu for $displayName? This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mId = menu.menuId
                        menuToDelete = null
                        messMenuViewModel.deleteMessMenu(mId)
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
                TextButton(onClick = { menuToDelete = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = VedaShapes.large
        )
    }
}

@Composable
fun WardenDayMenuCard(
    dayName: String,
    menu: MessMenu?,
    onEditClick: () -> Unit,
    onTogglePublish: () -> Unit,
    onDeleteClick: () -> Unit
) {
    VedaCard(
        onClick = onEditClick,
        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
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
                        .size(40.dp)
                        .clip(VedaShapes.circle)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restaurant,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(VedaSpacing.md))
                Text(
                    text = "$dayName's Menu",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            if (menu != null) {
                VedaStatusChip(
                    statusText = if (menu.isPublished) "PUBLISHED" else "DRAFT",
                    textColor = if (menu.isPublished) MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.warning,
                    backgroundColor = if (menu.isPublished) MaterialTheme.colorScheme.successSoft else MaterialTheme.colorScheme.warningSoft
                )
            } else {
                VedaStatusChip(
                    statusText = "NOT CONFIGURED",
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    backgroundColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(VedaSpacing.md))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(modifier = Modifier.height(VedaSpacing.md))

        if (menu != null) {
            MealSectionRow("Breakfast", menu.breakfast.ifBlank { "Not configured" }, Icons.Filled.WbSunny)
            Spacer(modifier = Modifier.height(VedaSpacing.xs))
            MealSectionRow("Lunch", menu.lunch.ifBlank { "Not configured" }, Icons.Filled.Restaurant)
            Spacer(modifier = Modifier.height(VedaSpacing.xs))
            MealSectionRow("Dinner", menu.dinner.ifBlank { "Not configured" }, Icons.Filled.NightsStay)

            if (menu.specialNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(VedaSpacing.sm))
                Text(
                    text = "Note: ${menu.specialNote}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VedaIconButton(
                    icon = Icons.Filled.Edit,
                    contentDescription = "Edit Menu",
                    onClick = onEditClick,
                    tint = MaterialTheme.colorScheme.primary
                )

                VedaIconButton(
                    icon = if (menu.isPublished) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (menu.isPublished) "Unpublish" else "Publish",
                    onClick = onTogglePublish,
                    tint = if (menu.isPublished) MaterialTheme.colorScheme.warning else MaterialTheme.colorScheme.success
                )

                VedaIconButton(
                    icon = Icons.Filled.Delete,
                    contentDescription = "Delete Menu",
                    onClick = onDeleteClick,
                    tint = MaterialTheme.colorScheme.error
                )
            }
        } else {
            Text(
                text = "No menu configured for $dayName.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            VedaButton(
                text = "Add $dayName Menu",
                icon = Icons.Filled.Add,
                onClick = onEditClick
            )
        }
    }
}

@Composable
private fun MealSectionRow(mealName: String, description: String, icon: ImageVector) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.width(100.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = mealName,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(modifier = Modifier.width(VedaSpacing.sm))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayMenuEditorModalBottomSheet(
    dayName: String,
    existingMenu: MessMenu,
    onDismiss: () -> Unit,
    onSave: (breakfast: String, lunch: String, dinner: String, specialNote: String, isPublished: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var breakfast by remember { mutableStateOf(existingMenu.breakfast) }
    var lunch by remember { mutableStateOf(existingMenu.lunch) }
    var dinner by remember { mutableStateOf(existingMenu.dinner) }
    var specialNote by remember { mutableStateOf(existingMenu.specialNote) }
    var isPublished by remember { mutableStateOf(existingMenu.isPublished) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = VedaShapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = VedaSpacing.screenPaddingHorizontal)
                .padding(bottom = VedaSpacing.lg)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(VedaSpacing.sectionSpacing)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Edit $dayName Menu",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "3 Daily Meals Schedule",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }

                VedaIconButton(
                    icon = Icons.Filled.Close,
                    contentDescription = "Close",
                    onClick = onDismiss
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Meal Fields (Exactly 3 Meals)
            VedaTextField(
                value = breakfast,
                onValueChange = { breakfast = it },
                label = "Breakfast Menu",
                placeholder = "e.g. Poha, Jalebi, Tea / Coffee",
                singleLine = false,
                leadingIcon = Icons.Filled.WbSunny
            )

            VedaTextField(
                value = lunch,
                onValueChange = { lunch = it },
                label = "Lunch Menu",
                placeholder = "e.g. Dal Tadka, Mix Veg, Rice, Roti, Salad",
                singleLine = false,
                leadingIcon = Icons.Filled.Restaurant
            )

            VedaTextField(
                value = dinner,
                onValueChange = { dinner = it },
                label = "Dinner Menu",
                placeholder = "e.g. Shahi Paneer, Rice, Roti, Gulab Jamun",
                singleLine = false,
                leadingIcon = Icons.Filled.NightsStay
            )

            VedaTextField(
                value = specialNote,
                onValueChange = { specialNote = it },
                label = "Special Note (Optional)",
                placeholder = "e.g. Festive Special Lunch / Ice Cream",
                singleLine = true,
                leadingIcon = Icons.Filled.Info
            )

            // Publish Toggle Row
            VedaCard(
                backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                shape = VedaShapes.medium,
                contentPadding = VedaSpacing.md
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Publish Menu to Students",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Students will see this menu on their app when published.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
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

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                VedaOutlinedButton(
                    modifier = Modifier.weight(1f),
                    text = "Cancel",
                    onClick = onDismiss
                )

                VedaButton(
                    modifier = Modifier.weight(1f),
                    text = "Save Menu",
                    icon = Icons.Filled.Check,
                    onClick = {
                        onSave(breakfast, lunch, dinner, specialNote, isPublished)
                    }
                )
            }
        }
    }
}
