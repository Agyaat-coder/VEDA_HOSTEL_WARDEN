package com.devesh.vedahostelwarden.ui.screens.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devesh.vedahostelwarden.R
import com.devesh.vedahostelwarden.data.repository.AuthSessionState
import com.devesh.vedahostelwarden.ui.components.VedaButton
import com.devesh.vedahostelwarden.ui.components.VedaCard
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.AuthViewModel

@Composable
fun SplashScreen(
    authViewModel: AuthViewModel,
    onNavigateToLogin: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToCreateHostel: () -> Unit
) {
    val context = LocalContext.current
    val sessionState by authViewModel.sessionState.collectAsState()

    LaunchedEffect(Unit) {
        authViewModel.initSession(context)
    }

    LaunchedEffect(sessionState) {
        when (sessionState) {
            is AuthSessionState.SignedOut,
            is AuthSessionState.NeedsProfileCompletion -> {
                onNavigateToLogin()
            }
            is AuthSessionState.AuthenticatedWithHostel -> {
                onNavigateToDashboard()
            }
            is AuthSessionState.NeedsHostelSetup -> {
                onNavigateToCreateHostel()
            }
            else -> {
                // CheckingSession, LoadingProfile, or RecoverableError -> remain on Splash Screen
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = VedaSpacing.screenPaddingHorizontal, vertical = VedaSpacing.md)
    ) {
        // Centered Content: Logo, Branding, Tagline, Progress
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.Center)
        ) {
            // Official VEDA Logo
            Image(
                painter = painterResource(id = R.drawable.ic_veda_logo),
                contentDescription = "VEDA Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(170.dp)
            )

            Spacer(modifier = Modifier.height(VedaSpacing.lg))

            // App Name
            Text(
                text = "VEDA SMART WARDEN",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(VedaSpacing.sm))

            // Warden Product Badge / Label
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.padding(vertical = VedaSpacing.xs)
            ) {
                Text(
                    text = stringResource(id = R.string.hostel_control),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.5.sp,
                        fontSize = 12.sp
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            // Tagline
            Text(
                text = stringResource(id = R.string.veda_tagline),
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(VedaSpacing.xxxl))

            if (sessionState is AuthSessionState.RecoverableError) {
                val errorMsg = (sessionState as AuthSessionState.RecoverableError).message
                val isPermissionError = errorMsg.contains("PERMISSION_DENIED", ignoreCase = true) ||
                    errorMsg.contains("missing required 'role'", ignoreCase = true)
                VedaCard(
                    backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                    borderColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (isPermissionError) "Session Verification Failed" else "Connection Error",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    VedaButton(
                        text = if (isPermissionError) "Retry" else "Retry Connection",
                        icon = Icons.Filled.Refresh,
                        containerColor = MaterialTheme.colorScheme.primary,
                        onClick = {
                            authViewModel.initSession(context, forceRetry = true)
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            authViewModel.logout(context) {
                                onNavigateToLogin()
                            }
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = "Sign Out",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            } else {
                // Loading Indicator
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp
                )
            }
        }

        // Developer Credits at Bottom-Right
        Box(
            modifier = Modifier
                .fillMaxSize(),
            contentAlignment = Alignment.BottomEnd
        ) {
            Text(
                text = stringResource(id = R.string.developer_credits),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    textAlign = TextAlign.End
                ),
                softWrap = true,
                maxLines = 2,
                modifier = Modifier.padding(bottom = 8.dp, end = 4.dp)
            )
        }
    }
}
