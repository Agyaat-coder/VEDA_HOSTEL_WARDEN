package com.devesh.vedahostelwarden.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devesh.vedahostelwarden.data.repository.AuthSessionState
import com.devesh.vedahostelwarden.ui.components.VedaButton
import com.devesh.vedahostelwarden.ui.components.VedaCard
import com.devesh.vedahostelwarden.ui.components.VedaTextField
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    onLoginSuccess: () -> Unit
) {
    val context = LocalContext.current
    val isAuthenticating by authViewModel.isAuthenticating.collectAsState()
    val sessionState by authViewModel.sessionState.collectAsState()
    val pendingProfile = sessionState as? AuthSessionState.NeedsProfileCompletion

    var isRegistering by remember { mutableStateOf(false) }

    // Sign In fields
    var loginEmail by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    // Registration fields
    var regName by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regPhone by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var regConfirmPassword by remember { mutableStateOf("") }

    // Interrupted registration recovery fields
    var completeName by remember { mutableStateOf("") }
    var completePhone by remember { mutableStateOf("") }

    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingProfile?.uid) {
        if (pendingProfile != null) {
            completeName = pendingProfile.prefillName
            completePhone = pendingProfile.prefillPhone
            errorMessage = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = VedaSpacing.screenPaddingHorizontal),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = VedaSpacing.md)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(VedaSpacing.sm))

            // Shield Icon & Brand Header
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.sm))

            Text(
                text = when {
                    pendingProfile != null -> "Complete Profile"
                    isRegistering -> "Create Account"
                    else -> "Welcome Back"
                },
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.ExtraBold
                )
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "VEDA Smart Warden",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            )

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            if (pendingProfile == null) {
                // Mode Selector Switch (Segmented Tabs)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (!isRegistering) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                            .clickable {
                                isRegistering = false
                                errorMessage = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Sign In",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = if (!isRegistering) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isRegistering) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                            .clickable {
                                isRegistering = true
                                errorMessage = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Register",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = if (isRegistering) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(VedaSpacing.md))
            }

            // Main Auth Form Card
            VedaCard(
                backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                borderColor = MaterialTheme.colorScheme.outline,
                contentPadding = 20.dp
            ) {
                if (pendingProfile != null) {
                    // INTERRUPTED REGISTRATION RECOVERY FORM
                    Text(
                        text = "Your account was created, but your Warden profile setup was not finished. Confirm your details to continue.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )

                    if (pendingProfile.email.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Signed in as ${pendingProfile.email}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    VedaTextField(
                        value = completeName,
                        onValueChange = {
                            completeName = it
                            errorMessage = null
                        },
                        label = "Full Name",
                        placeholder = "Aman Yadav",
                        leadingIcon = Icons.Filled.Person
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    VedaTextField(
                        value = completePhone,
                        onValueChange = {
                            completePhone = it
                            errorMessage = null
                        },
                        label = "Phone Number",
                        placeholder = "9137506601",
                        leadingIcon = Icons.Filled.Phone,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    VedaButton(
                        text = if (isAuthenticating) "Saving Profile..." else "Complete Profile",
                        enabled = !isAuthenticating,
                        isLoading = isAuthenticating,
                        onClick = {
                            if (completeName.isBlank()) {
                                errorMessage = "Enter your full name."
                            } else if (completePhone.isBlank() || completePhone.trim().length < 10) {
                                errorMessage = "Enter a valid 10-digit phone number."
                            } else {
                                authViewModel.completeWardenProfile(
                                    context = context,
                                    name = completeName,
                                    phone = completePhone,
                                    onSuccess = onLoginSuccess,
                                    onError = { errorMessage = it }
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel & Sign Out",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = !isAuthenticating) {
                                    authViewModel.logout(context) {
                                        errorMessage = null
                                        isRegistering = false
                                    }
                                }
                                .padding(vertical = 4.dp, horizontal = 8.dp)
                        )
                    }
                } else if (!isRegistering) {
                    // SIGN IN FORM
                    VedaTextField(
                        value = loginEmail,
                        onValueChange = {
                            loginEmail = it
                            errorMessage = null
                        },
                        label = "Email Address",
                        placeholder = "warden@veda.edu.in",
                        leadingIcon = Icons.Filled.Email,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    VedaTextField(
                        value = loginPassword,
                        onValueChange = {
                            loginPassword = it
                            errorMessage = null
                        },
                        label = "Password",
                        placeholder = "••••••••",
                        leadingIcon = Icons.Filled.Lock,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = "Toggle Password Visibility",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            text = "Forgot Password?",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    if (loginEmail.isBlank()) {
                                        errorMessage = "Enter your email address to reset password."
                                    } else {
                                        authViewModel.sendPasswordResetEmail(
                                            email = loginEmail,
                                            onSuccess = {
                                                errorMessage = "Password reset instructions sent to ${loginEmail.trim()}"
                                            },
                                            onError = { err ->
                                                errorMessage = err
                                            }
                                        )
                                    }
                                }
                                .padding(vertical = 4.dp, horizontal = 4.dp)
                        )
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorMessage!!,
                            color = if (errorMessage!!.contains("sent")) MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    VedaButton(
                        text = if (isAuthenticating) "Signing in..." else "Sign In",
                        enabled = !isAuthenticating,
                        isLoading = isAuthenticating,
                        onClick = {
                            if (loginEmail.isBlank()) {
                                errorMessage = "Enter your email address."
                            } else if (loginPassword.isBlank()) {
                                errorMessage = "Enter your password."
                            } else {
                                authViewModel.login(
                                    context = context,
                                    email = loginEmail,
                                    pass = loginPassword,
                                    onSuccess = onLoginSuccess,
                                    onError = { errorMessage = it }
                                )
                            }
                        }
                    )
                } else {
                    // REGISTER FORM
                    VedaTextField(
                        value = regName,
                        onValueChange = {
                            regName = it
                            errorMessage = null
                        },
                        label = "Full Name",
                        placeholder = "Aman Yadav",
                        leadingIcon = Icons.Filled.Person
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    VedaTextField(
                        value = regEmail,
                        onValueChange = {
                            regEmail = it
                            errorMessage = null
                        },
                        label = "Email Address",
                        placeholder = "amanyadv.cse@gmail.com",
                        leadingIcon = Icons.Filled.Email,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    VedaTextField(
                        value = regPhone,
                        onValueChange = {
                            regPhone = it
                            errorMessage = null
                        },
                        label = "Phone Number",
                        placeholder = "9137506601",
                        leadingIcon = Icons.Filled.Phone,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    VedaTextField(
                        value = regPassword,
                        onValueChange = {
                            regPassword = it
                            errorMessage = null
                        },
                        label = "Password",
                        placeholder = "At least 6 characters",
                        leadingIcon = Icons.Filled.Lock,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = "Toggle Password Visibility",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    VedaTextField(
                        value = regConfirmPassword,
                        onValueChange = {
                            regConfirmPassword = it
                            errorMessage = null
                        },
                        label = "Confirm Password",
                        placeholder = "Re-enter password",
                        leadingIcon = Icons.Filled.Lock,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation()
                    )

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    VedaButton(
                        text = if (isAuthenticating) "Creating Account..." else "Create Account",
                        enabled = !isAuthenticating,
                        isLoading = isAuthenticating,
                        onClick = {
                            if (regName.isBlank()) {
                                errorMessage = "Enter your full name."
                            } else if (regEmail.isBlank() || !regEmail.contains("@") || !regEmail.contains(".")) {
                                errorMessage = "Enter a valid email address."
                            } else if (regPhone.isBlank() || regPhone.length < 10) {
                                errorMessage = "Enter a valid 10-digit phone number."
                            } else if (regPassword.isBlank() || regPassword.length < 6) {
                                errorMessage = "Password must be at least 6 characters long."
                            } else if (regPassword != regConfirmPassword) {
                                errorMessage = "Passwords do not match."
                            } else {
                                authViewModel.register(
                                    context = context,
                                    name = regName,
                                    email = regEmail,
                                    phone = regPhone,
                                    pass = regPassword,
                                    onSuccess = onLoginSuccess,
                                    onError = { errorMessage = it }
                                )
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))
        }
    }
}
