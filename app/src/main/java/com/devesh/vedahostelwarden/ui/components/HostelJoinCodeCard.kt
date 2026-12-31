package com.devesh.vedahostelwarden.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.util.AndroidRuntimeException
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devesh.vedahostelwarden.data.model.Hostel
import com.devesh.vedahostelwarden.data.util.findActivity
import com.devesh.vedahostelwarden.ui.theme.*

fun copyHostelCode(context: Context, code: String) {
    if (code.isBlank()) return
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Hostel Code", code))
    Toast.makeText(context, "Hostel Code copied!", Toast.LENGTH_SHORT).show()
}

internal fun hostelCodeShareChooser(hostelName: String, code: String, requiresNewTask: Boolean): Intent {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "Join $hostelName on VEDA Residence using Hostel Code: $code")
    }
    return Intent.createChooser(shareIntent, "Share Hostel Code").apply {
        if (requiresNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

fun shareHostelCode(context: Context, hostelName: String, code: String) {
    if (code.isBlank()) return
    // A localized configuration context may not wrap an Activity.
    val activity = context.findActivity()
    val launchContext = activity ?: context.applicationContext ?: context
    val chooser = hostelCodeShareChooser(hostelName, code, requiresNewTask = activity == null)
    try {
        launchContext.startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Sharing is unavailable. Copy the hostel code instead.", Toast.LENGTH_LONG).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, "Sharing is unavailable. Copy the hostel code instead.", Toast.LENGTH_LONG).show()
    } catch (_: AndroidRuntimeException) {
        Toast.makeText(context, "Could not open sharing. Copy the hostel code instead.", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun HostelJoinCodeCard(
    hostel: Hostel,
    isCodeActive: Boolean?,
    isBusy: Boolean,
    onGenerateCode: () -> Unit,
    onCopyCode: () -> Unit,
    onShareCode: () -> Unit,
    showManagementControls: Boolean = false,
    onToggleActive: ((Boolean) -> Unit)? = null,
    onRegenerateClick: (() -> Unit)? = null,
    onManageClick: (() -> Unit)? = null
) {
    val hasCode = hostel.hostelCode.isNotBlank()
    val effectiveActive = isCodeActive != false

    VedaCard(
        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
        borderColor = if (hasCode && effectiveActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "HOSTEL JOIN CODE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )
                }

                if (hasCode) {
                    HostelCodeStatusChip(isCodeActive = isCodeActive)
                }
            }

            Spacer(modifier = Modifier.height(VedaSpacing.sm))

            if (!hasCode) {
                Text(
                    text = "Generate a hostel code so students can join ${hostel.name} automatically from VEDA Residence.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                Spacer(modifier = Modifier.height(VedaSpacing.md))
                VedaButton(
                    text = if (isBusy) "Generating..." else "Generate Hostel Code",
                    icon = Icons.Filled.AutoAwesome,
                    enabled = !isBusy,
                    onClick = onGenerateCode
                )
            } else {
                Text(
                    text = hostel.hostelCode,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 3.sp
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Share this code with students to join ${hostel.name}.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        VedaOutlinedButton(
                            text = "Copy",
                            icon = Icons.Filled.ContentCopy,
                            enabled = !isBusy,
                            onClick = onCopyCode
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        VedaButton(
                            text = "Share",
                            icon = Icons.Filled.Share,
                            enabled = !isBusy,
                            onClick = onShareCode
                        )
                    }
                }

                if (showManagementControls && onToggleActive != null && onRegenerateClick != null) {
                    Spacer(modifier = Modifier.height(VedaSpacing.md))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(VedaSpacing.sm))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Accepting new students",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Text(
                                text = "Turn off to pause self-registration temporarily",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                        Switch(
                            checked = effectiveActive,
                            enabled = !isBusy,
                            onCheckedChange = onToggleActive
                        )
                    }

                    Spacer(modifier = Modifier.height(VedaSpacing.xs))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            enabled = !isBusy,
                            onClick = onRegenerateClick
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Regenerate Code")
                        }
                    }
                } else if (onManageClick != null) {
                    Spacer(modifier = Modifier.height(VedaSpacing.xs))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            enabled = !isBusy,
                            onClick = onManageClick,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Manage Code",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HostelJoinCodeBanner(
    hostel: Hostel,
    isCodeActive: Boolean?,
    isBusy: Boolean,
    onGenerateCode: () -> Unit,
    onCopyCode: () -> Unit,
    onShareCode: () -> Unit
) {
    val hasCode = hostel.hostelCode.isNotBlank()
    val effectiveActive = isCodeActive != false

    VedaCard(
        backgroundColor = MaterialTheme.colorScheme.surface,
        borderColor = if (hasCode && effectiveActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        contentPadding = 12.dp
    ) {
        if (!hasCode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HOSTEL JOIN CODE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Generate a code so students can join.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onGenerateCode,
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(if (isBusy) "Generating..." else "Generate Code")
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "HOSTEL CODE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        )
                        HostelCodeStatusChip(isCodeActive = isCodeActive)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = hostel.hostelCode,
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.sp
                        )
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    VedaIconButton(
                        icon = Icons.Filled.ContentCopy,
                        contentDescription = "Copy Hostel Code",
                        onClick = onCopyCode,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    VedaIconButton(
                        icon = Icons.Filled.Share,
                        contentDescription = "Share Hostel Code",
                        onClick = onShareCode,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun HostelCodeStatusChip(isCodeActive: Boolean?) {
    val (label, textCol, bgCol) = when (isCodeActive) {
        true -> Triple("Active", MaterialTheme.colorScheme.success, MaterialTheme.colorScheme.successSoft)
        false -> Triple("Disabled", MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.errorContainer)
        null -> Triple("Checking...", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
    }
    VedaStatusChip(
        statusText = label,
        textColor = textCol,
        backgroundColor = bgCol
    )
}
