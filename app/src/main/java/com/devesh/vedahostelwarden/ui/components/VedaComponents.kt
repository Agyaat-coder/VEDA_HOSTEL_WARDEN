package com.devesh.vedahostelwarden.ui.components
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.automirrored.filled.ArrowBack

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.CircularProgressIndicator
import com.devesh.vedahostelwarden.R
import com.devesh.vedahostelwarden.ui.theme.*

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devesh.vedahostelwarden.data.model.ActivationStatus
import com.devesh.vedahostelwarden.data.model.AttendanceStatus
import com.devesh.vedahostelwarden.navigation.BottomNavItem
import com.devesh.vedahostelwarden.ui.theme.VedaAmberBg
import com.devesh.vedahostelwarden.ui.theme.VedaAmberText
import com.devesh.vedahostelwarden.ui.theme.VedaCardSurface
import com.devesh.vedahostelwarden.ui.theme.VedaColors
import com.devesh.vedahostelwarden.ui.theme.VedaDeepNavy
import com.devesh.vedahostelwarden.ui.theme.VedaGreenBg
import com.devesh.vedahostelwarden.ui.theme.VedaGreenText
import com.devesh.vedahostelwarden.ui.theme.VedaHairlineBorder
import com.devesh.vedahostelwarden.ui.theme.VedaInputBorder
import com.devesh.vedahostelwarden.ui.theme.VedaPrimaryNavy
import com.devesh.vedahostelwarden.ui.theme.VedaShapes
import com.devesh.vedahostelwarden.ui.theme.VedaSlateBg
import com.devesh.vedahostelwarden.ui.theme.VedaSlatePillText
import com.devesh.vedahostelwarden.ui.theme.VedaSlateText
import com.devesh.vedahostelwarden.ui.theme.VedaSoftBlueContainer

// ---------- Reusable Card Surface (RoundedCornerShape(20.dp)) ----------

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.surface,
    border: Color = MaterialTheme.colorScheme.outline,
    padding: PaddingValues = PaddingValues(16.dp),
    shape: Shape = VedaShapes.card,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(background, shape)
            .border(BorderStroke(1.dp, border), shape)
            .let {
                if (onClick == null) it else {
                    val presses = remember { MutableInteractionSource() }
                    it.pressMotion(presses).clickable(interactionSource = presses,
                        indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
                }
            }
            .padding(padding),
        content = content,
    )
}

@Composable
fun VedaCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    onClick: (() -> Unit)? = null,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    shape: Shape = VedaShapes.card,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    AppCard(
        modifier = modifier,
        background = backgroundColor,
        border = borderColor,
        padding = PaddingValues(contentPadding),
        shape = shape,
        onClick = onClick
    ) {
        if (!title.isNullOrEmpty()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        content()
    }
}

@Composable
fun VedaStatCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: ImageVector? = null,
    badgeColor: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null
) {
    AppCard(
        modifier = modifier,
        onClick = onClick,
        padding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp
                    ),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            if (icon != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(VedaShapes.small)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}


// ---------- VEDA Status Pill Badges (RoundedCornerShape(50)) ----------


@Composable
fun VedaStatusBadge(
    statusText: String,
    modifier: Modifier = Modifier,
    status: String = statusText
) {
    val upper = status.uppercase()
    val (bgColor, textColor) = when {
        upper.contains("ACTIVATED") || upper.contains("PUBLISHED") || upper.contains("ACTIVE") || upper.contains("PRESENT") -> Pair(MaterialTheme.colorScheme.successSoft, MaterialTheme.colorScheme.success)
        upper.contains("PENDING") || upper.contains("UPCOMING") || upper.contains("UNMARKED") || upper.contains("NOT MARKED") -> Pair(MaterialTheme.colorScheme.warningSoft, MaterialTheme.colorScheme.warning)
        else -> Pair(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Box(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = statusText,
            color = textColor,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
        )
    }
}

@Composable
fun VedaStatusPip(
    statusText: String,
    modifier: Modifier = Modifier,
    status: String = statusText
) {
    VedaStatusBadge(statusText = statusText, modifier = modifier, status = status)
}


enum class ChipKind { Success, Pending, Neutral, Info }

@Composable
fun StatusChip(text: String, kind: ChipKind, modifier: Modifier = Modifier) {
    val status = when (kind) {
        ChipKind.Success -> "ACTIVATED"
        ChipKind.Pending -> "PENDING"
        ChipKind.Neutral -> "CLOSED"
        ChipKind.Info -> "ACTIVATED"
    }
    VedaStatusBadge(statusText = text, modifier = modifier, status = status)
}

@Composable
fun VedaStatusChip(
    statusText: String,
    textColor: Color = VedaGreenText,
    backgroundColor: Color = VedaGreenBg,
    modifier: Modifier = Modifier
) {
    VedaStatusBadge(statusText = statusText, modifier = modifier, status = statusText)
}

@Composable
fun StudentStatusChip(status: ActivationStatus) {
    when (status) {
        ActivationStatus.ACTIVE -> VedaStatusBadge(statusText = "Activated", status = "ACTIVATED")
        ActivationStatus.PENDING_ACTIVATION -> VedaStatusBadge(statusText = "Pending", status = "PENDING")
        ActivationStatus.INACTIVE -> VedaStatusBadge(statusText = "Inactive", status = "INACTIVE")
    }
}

@Composable
fun AttendanceStatusChip(status: AttendanceStatus) {
    when (status) {
        AttendanceStatus.PRESENT -> VedaStatusBadge(statusText = "Present", status = "PRESENT")
        AttendanceStatus.ABSENT -> VedaStatusBadge(statusText = "Absent", status = "CLOSED")
        AttendanceStatus.NOT_MARKED -> VedaStatusBadge(statusText = "Not Marked", status = "UNMARKED")
    }
}

// ---------- Standardized Filter Chips ----------

@Composable
fun VedaFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(VedaShapes.small)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}


// ---------- Top App Bars & Headers ----------

@Composable
fun DetailTopBar(
    showBack: Boolean = true,
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {

        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBack) {
                androidx.compose.material3.IconButton(onClick = onBack) {
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back", tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column {
                Text(
                    text = title,
                    style = TextStyle(
                        fontSize = 28.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        lineHeight = 34.sp
                    )
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        style = TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 22.sp
                        )
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = actions
        )
    }
}

@Composable
fun VedaTopBar(
    title: String,
    subtitle: String? = null,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}
) {
    DetailTopBar(
        title = title,
        showBack = showBackButton,
        subtitle = subtitle.orEmpty(),
        onBack = onBackClick,
        actions = actions
    )
}

@Composable
fun VedaSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                fontSize = 20.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                lineHeight = 26.sp
            )
        )
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.clickable(onClick = onActionClick)
            )
        }
    }
}



// ---------- Action Buttons ----------

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = VedaShapes.small,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = VedaPrimaryNavy,
            contentColor = Color.White,
            disabledContainerColor = VedaSlateBg,
            disabledContentColor = VedaSlateText,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        if (leading != null) {
            Icon(leading, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
fun VedaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    icon: ImageVector? = null
) {
    val presses = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        interactionSource = presses,
        enabled = enabled && !isLoading,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp).pressMotion(presses),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = contentColor,
                strokeWidth = 2.5.dp
            )
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = if (isLoading) "Please wait..." else text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        shape = VedaShapes.small,
        border = BorderStroke(1.dp, VedaHairlineBorder),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = VedaCardSurface,
            contentColor = VedaPrimaryNavy,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        if (leading != null) {
            Icon(leading, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
fun VedaOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = VedaPrimaryNavy,
    borderColor: Color = VedaHairlineBorder,
    icon: ImageVector? = null
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = VedaShapes.small,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = VedaCardSurface,
            contentColor = contentColor,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
fun VedaFab(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.Add
) {
    FloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = CircleShape,
        modifier = modifier
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp)
        )
    }
}


@Composable
fun VedaIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp)
        )
    }
}


// ---------- Search Bar (RoundedCornerShape(16.dp)) ----------

@Composable
fun VedaSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "Search...",
    modifier: Modifier = Modifier
) {
    val shape = VedaShapes.medium
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(VedaCardSurface, shape)
            .border(BorderStroke(1.dp, VedaInputBorder), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = "Search",
            tint = VedaSlateText,
            modifier = Modifier.size(18.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = VedaSlateText
                    )
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = VedaDeepNavy,
                    fontWeight = FontWeight.Normal
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable { onValueChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Clear search",
                    tint = VedaSlateText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun SearchField(
    value: String = "",
    onValueChange: (String) -> Unit = {},
    hint: String = "Search..."
) {
    VedaSearchField(value = value, onValueChange = onValueChange, placeholder = hint)
}

@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    helper: String? = null,
    isError: Boolean = false,
    minLines: Int = 1,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val shape = RoundedCornerShape(12.dp)
    var isFocused by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        val borderColor = when {
            isError -> MaterialTheme.colorScheme.error
            isFocused -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outline
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(MaterialTheme.colorScheme.surface, shape)
                .border(BorderStroke(1.dp, borderColor), shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = TextStyle(
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    )
                }

                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    readOnly = readOnly,
                    singleLine = singleLine,
                    minLines = minLines,
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    keyboardOptions = keyboardOptions,
                    visualTransformation = visualTransformation,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }

            if (trailing != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailing()
            }
        }

        if (!helper.isNullOrBlank()) {
            Text(
                text = helper,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }
}

@Composable
fun VedaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    errorMessage: String? = null,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    FormField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailing = trailingIcon,
        helper = if (isError) errorMessage else null,
        isError = isError,
        readOnly = readOnly,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation
    )
}

// ---------- Scaffolds & Floating Bottom Navigation (RoundedCornerShape(28.dp)) ----------

@Composable
fun ScreenScaffold(
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(VedaColors.Background)
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
        bottomBar?.invoke()
    }
}

@Composable
fun DetailScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ScreenScaffold(bottomBar = bottomBar) {
        DetailTopBar(title = title, subtitle = subtitle, onBack = onBack)
        content()
    }
}

enum class NavTab(val labelResId: Int, val icon: ImageVector) {
    Dashboard(R.string.nav_home, Icons.Outlined.GridView),
    Students(R.string.nav_students, Icons.Outlined.Group),
    Attendance(R.string.nav_attendance, Icons.Outlined.CalendarMonth),
    Notices(R.string.nav_notices, Icons.Outlined.Notifications),
    More(R.string.nav_more, Icons.Outlined.Menu),
}

@Composable
fun BottomNavBar(
    selected: NavTab,
    onSelect: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
    pagerPosition: (() -> Float)? = null
) {
    val fallback by animateFloatAsState(
        targetValue = selected.ordinal.toFloat(),
        animationSpec = spring(dampingRatio = .9f, stiffness = 320f),
        label = "tabTrailPosition"
    )
    val trailColor = MaterialTheme.colorScheme.primaryContainer
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(23.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            shadowElevation = 3.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(horizontal = 3.dp, vertical = 3.dp)
                    .fluidTabTrail(NavTab.entries.size, { pagerPosition?.invoke() ?: fallback }, trailColor, 42),
                verticalAlignment = Alignment.Top
            ) {
                NavTab.entries.forEach { tab ->
                    val isSelected = tab == selected
                    val tint by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(180),
                        label = "navigationTint"
                    )
                    val scale by animateFloatAsState(
                        if (isSelected) 1f else .88f,
                        spring(dampingRatio = 1f, stiffness = 450f),
                        label = "tabScale"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 55.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .selectable(selected = isSelected, role = Role.Tab) { onSelect(tab) }
                            .padding(horizontal = 1.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 42.dp, height = 29.dp)
                                .graphicsLayer { scaleX = scale; scaleY = scale },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(tab.labelResId),
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VedaFloatingBottomNavigation(
    items: List<BottomNavItem>,
    currentRoute: String?,
    onItemSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    pagerPosition: (() -> Float)? = null
) {
    val selectedTab = when (currentRoute) {
        BottomNavItem.Home.route -> NavTab.Dashboard
        BottomNavItem.Students.route -> NavTab.Students
        BottomNavItem.Attendance.route -> NavTab.Attendance
        BottomNavItem.Notices.route -> NavTab.Notices
        else -> NavTab.More
    }
    BottomNavBar(
        modifier = modifier,
        selected = selectedTab,
        pagerPosition = pagerPosition,
        onSelect = { tab ->
            val route = when (tab) {
                NavTab.Dashboard -> BottomNavItem.Home.route
                NavTab.Students -> BottomNavItem.Students.route
                NavTab.Attendance -> BottomNavItem.Attendance.route
                NavTab.Notices -> BottomNavItem.Notices.route
                NavTab.More -> BottomNavItem.More.route
            }
            onItemSelect(route)
        }
    )
}

val IconImport: ImageVector get() = Icons.Outlined.Description
val IconContacts: ImageVector get() = Icons.Outlined.Contacts
val IconMess: ImageVector get() = Icons.Outlined.Restaurant

@Composable
fun VedaEmptyState(
    title: String,
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(VedaShapes.small)
                .background(VedaSoftBlueContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VedaPrimaryNavy,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = VedaDeepNavy
            ),
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(color = VedaSlateText),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (actionText != null && onActionClick != null) {
            PrimaryButton(
                text = actionText,
                onClick = onActionClick,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

@Composable
fun VedaLoadingState(
    modifier: Modifier = Modifier,
    message: String = "Loading..."
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(color = VedaSlateText)
        )
    }
}
