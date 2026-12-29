package com.devesh.vedahostelwarden.ui.screens.students

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.StudentViewModel

@Composable
fun ActivationCodeScreen(
    studentId: String,
    studentViewModel: StudentViewModel,
    onDoneClick: () -> Unit
) {
    val context = LocalContext.current
    val students by studentViewModel.students.collectAsState()
    val student = remember(studentId, students) { students.find { it.studentId == studentId } }
    val code = student?.activationCode.orEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(VedaSpacing.screenPaddingHorizontal),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(VedaShapes.large)
                    .background(MaterialTheme.colorScheme.warningSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.VpnKey,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.warning,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            Text(
                text = "Student Created!",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            )

            Spacer(modifier = Modifier.height(VedaSpacing.xs))

            Text(
                text = "Give this activation code to ${student?.fullName ?: "the student"}",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            )

            Spacer(modifier = Modifier.height(VedaSpacing.xl))

            VedaCard(
                backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                borderColor = MaterialTheme.colorScheme.warning
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "ACTIVATION CODE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.warning,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(VedaSpacing.sm))

                    Text(
                        text = code.ifBlank { "Activation code unavailable" },
                        style = MaterialTheme.typography.headlineMedium.copy(
                            color = if (code.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = if (code.isNotBlank()) 2.sp else 0.sp
                        )
                    )

                    Spacer(modifier = Modifier.height(VedaSpacing.md))

                    if (code.isNotBlank()) {
                        VedaOutlinedButton(
                            text = "Copy Code",
                            icon = Icons.Filled.ContentCopy,
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Activation Code", code)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Code copied to clipboard!", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(VedaSpacing.xl))

            VedaButton(
                text = "Done",
                onClick = onDoneClick
            )
        }
    }
}
