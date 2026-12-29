package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import android.util.Log
import com.devesh.vedahostelwarden.data.local.VedaDatabase
import com.devesh.vedahostelwarden.data.model.Warden
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume

object FirebaseAuthRepository : AuthRepository {

    private const val TAG = "VedaAuth"
    private const val SYNC_WORK_NAME = "VedaDatabaseSyncWork"

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val _currentWarden = MutableStateFlow<Warden?>(null)
    override val currentWarden: StateFlow<Warden?> = _currentWarden.asStateFlow()

    private val _isAuthenticated = MutableStateFlow(false)
    override val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.CheckingSession)
    override val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    private val sessionMutex = Mutex()
    private var wardenListener: ListenerRegistration? = null

    private data class InitialProfileData(
        val name: String,
        val email: String,
        val phone: String
    )

    private fun logFirestoreOpError(operation: String, path: String, e: Throwable) {
        if (e is FirebaseFirestoreException) {
            Log.e(TAG, "Firestore $operation FAILED at [$path]: code=${e.code} msg=${e.message}")
        } else {
            Log.e(TAG, "Firestore $operation FAILED at [$path]: type=${e::class.java.simpleName} msg=${e.message}")
        }
    }

    private fun isPermissionDenied(e: Throwable): Boolean {
        return e is FirebaseFirestoreException &&
            e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    }

    private fun isNetworkError(e: Throwable): Boolean {
        return e is FirebaseNetworkException ||
            (e is FirebaseFirestoreException && (
                e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                ))
    }

    private fun formatPermissionDeniedMessage(operation: String, path: String, e: Throwable): String {
        val code = if (e is FirebaseFirestoreException) e.code.name else "PERMISSION_DENIED"
        val detail = e.message?.takeIf { it.isNotBlank() && !it.contains("com.google.firebase") }
            ?: "Missing or insufficient permissions."
        return "$code during $operation ($path): $detail"
    }

    /**
     * Waits for Firebase Auth to emit its initialized current-user state so session
     * verification never runs prematurely on cold start.
     */
    private suspend fun awaitCurrentUser(): FirebaseUser? = suspendCancellableCoroutine { cont ->
        val firebaseAuth = auth
        lateinit var listener: FirebaseAuth.AuthStateListener
        listener = FirebaseAuth.AuthStateListener { instance ->
            instance.removeAuthStateListener(listener)
            if (cont.isActive) {
                cont.resume(instance.currentUser)
            }
        }
        firebaseAuth.addAuthStateListener(listener)
        cont.invokeOnCancellation {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }

    /**
     * Verifies the authenticated Firebase user uses a supported Warden auth provider
     * (email/password) and is not an anonymous Student session.
     */
    private fun verifySupportedWardenProvider(user: FirebaseUser): String? {
        if (user.isAnonymous) {
            return "Anonymous accounts cannot access VEDA Smart Warden."
        }
        val hasPasswordProvider = user.providerData.any {
            it.providerId == EmailAuthProvider.PROVIDER_ID
        }
        if (!hasPasswordProvider) {
            return "Only email/password accounts are supported for Warden access."
        }
        return null
    }

    fun startAllListeners(hostelId: String) {
        if (hostelId.isNotBlank()) {
            RepositoryProvider.setHostelId(hostelId)
        }
    }

    private fun stopAllHostelListeners() {
        FirebaseStudentRepository.stopStudentsListener()
        FirebaseNoticeRepository.stopNoticesListener()
        FirebaseAttendanceRepository.stopAttendanceListeners()
        FirebaseHostelRepository.stopHostelListener()
        FirebaseSupportRepository.stopSupportListeners()
        try {
            RepositoryProvider.studentRepository.stopCloudListener()
            RepositoryProvider.attendanceRepository.stopCloudListeners()
            RepositoryProvider.hostelRepository.stopCloudListeners()
            RepositoryProvider.noticeRepository.stopCloudListener()
            RepositoryProvider.supportRepository.stopCloudListeners()
        } catch (_: Exception) {}
    }

    /**
     * Reads studentUsers/{uid} directly from the Firestore server.
     * - Missing document returns false (valid non-student state).
     * - Existing document returns true (reject Warden access).
     * - PERMISSION_DENIED and network errors propagate and are NEVER treated as non-existent.
     */
    private suspend fun checkStudentMappingFromServer(uid: String): Boolean {
        val path = "studentUsers/$uid"
        return try {
            val snap = firestore.collection("studentUsers")
                .document(uid)
                .get(Source.SERVER)
                .await()
            snap.exists()
        } catch (e: Exception) {
            logFirestoreOpError("GET(SERVER)", path, e)
            if (isPermissionDenied(e)) {
                throw PermissionDeniedAuthException(
                    formatPermissionDeniedMessage("student-mapping check", "studentUsers/{uid}", e),
                    e
                )
            }
            if (isNetworkError(e)) {
                throw NetworkAuthException(
                    "Unable to reach Firebase to verify your account. Check your internet connection and retry.",
                    e
                )
            }
            throw e
        }
    }

    /**
     * Clears local Room cache and cancels pending sync ONLY when switching away from a
     * different cached account. Preserves pending Room sync data during login recovery,
     * offline retries, or session restoration for the same account.
     */
    private suspend fun clearLocalCacheIfDifferentAccount(context: Context, currentEmail: String?) {
        val prefs = UserPreferencesRepository(context)
        val cachedEmail = prefs.getLoggedInEmail()?.trim()?.lowercase()
        val normalizedCurrent = currentEmail?.trim()?.lowercase()
        val isDifferentAccount = !cachedEmail.isNullOrBlank() &&
            !normalizedCurrent.isNullOrBlank() &&
            cachedEmail != normalizedCurrent

        if (isDifferentAccount) {
            stopAllHostelListeners()
            try {
                androidx.work.WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(SYNC_WORK_NAME)
                VedaDatabase.getDatabase(context).clearAllTables()
                prefs.updateAssignedHostelId("")
            } catch (e: Exception) {
                Log.w(TAG, "Failed clearing stale cache for account switch: ${e.message}")
            }
        }
    }

    fun startWardenProfileListener(uid: String, fallbackEmail: String?) {
        if (uid.isBlank()) return

        wardenListener?.remove()
        val path = "wardens/$uid"
        wardenListener = firestore.collection("wardens")
            .document(uid)
            .addSnapshotListener { snapshot, error ->
                if (auth.currentUser?.uid != uid) return@addSnapshotListener
                if (error != null) {
                    logFirestoreOpError("LISTEN", path, error)
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        stopWardenListener()
                        stopAllHostelListeners()
                        _currentWarden.value = null
                        _isAuthenticated.value = false
                        _sessionState.value = AuthSessionState.RecoverableError(
                            formatPermissionDeniedMessage("listening to warden profile", "wardens/{uid}", error)
                        )
                    }
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    return@addSnapshotListener
                }

                val role = snapshot.getString("role") ?: ""
                if (role.isNotBlank() && role != "warden") {
                    stopWardenListener()
                    stopAllHostelListeners()
                    _currentWarden.value = null
                    _isAuthenticated.value = false
                    _sessionState.value = AuthSessionState.SignedOut
                    return@addSnapshotListener
                }

                val name = snapshot.getString("name") ?: "Warden"
                val email = snapshot.getString("email") ?: fallbackEmail ?: ""
                val phone = snapshot.getString("phone") ?: ""
                val resolvedRole = role.ifBlank { "warden" }
                val hostelId = snapshot.getString("hostelId")
                val hostelName = snapshot.getString("hostelName") ?: ""
                val profileImageUrl = snapshot.getString("profileImageUrl")

                val warden = Warden(
                    uid = uid,
                    name = name,
                    email = email,
                    phone = phone,
                    role = resolvedRole,
                    hostelId = hostelId,
                    hostelName = hostelName,
                    profileImageUrl = profileImageUrl
                )

                _currentWarden.value = warden
                _isAuthenticated.value = true

                if (!hostelId.isNullOrBlank()) {
                    _sessionState.value = AuthSessionState.AuthenticatedWithHostel
                    startAllListeners(hostelId)
                } else if (_sessionState.value != AuthSessionState.CheckingSession &&
                    _sessionState.value != AuthSessionState.LoadingProfile &&
                    _sessionState.value !is AuthSessionState.NeedsProfileCompletion
                ) {
                    _sessionState.value = AuthSessionState.NeedsHostelSetup
                }
            }
    }

    fun onHostelCreated(hostelId: String, hostelName: String? = null) {
        if (hostelId.isNotBlank()) {
            _currentWarden.value = _currentWarden.value?.copy(
                hostelId = hostelId,
                hostelName = hostelName?.takeIf { it.isNotBlank() } ?: _currentWarden.value?.hostelName.orEmpty()
            )
            _sessionState.value = AuthSessionState.AuthenticatedWithHostel
            startAllListeners(hostelId)
        }
    }

    /**
     * Unified session initialization pipeline shared by registration, login,
     * profile-completion recovery, and splash-screen restoration.
     *
     * Execution order:
     * 1. Confirm authenticated Firebase UID (caller completed auth).
     * 2. Verify supported Warden auth provider (email/password, non-anonymous).
     * 3. Read studentUsers/{uid} directly from server.
     * 4. Reject if student mapping exists; continue only if definitively missing.
     * 5. Clear local cache only if switching from a different account.
     * 6. Read wardens/{uid}.
     * 7. If missing and initial profile data is supplied, atomically create wardens/{uid};
     *    otherwise emit NeedsProfileCompletion without writing placeholder data.
     * 8. Verify assigned hostel ownership and link any owned hostel found via createdBy query.
     * 9. Start listeners and emit AuthenticatedWithHostel or NeedsHostelSetup.
     */
    private suspend fun verifyAndInitializeSession(
        context: Context,
        user: FirebaseUser,
        fallbackEmail: String?,
        initialProfileData: InitialProfileData? = null
    ): Warden {
        val uid = user.uid
        if (uid.isBlank()) {
            throw UnauthorizedWardenException("Authenticated Firebase UID is missing.")
        }

        val providerError = verifySupportedWardenProvider(user)
        if (providerError != null) {
            throw UnauthorizedWardenException(providerError)
        }

        val normalizedEmail = (user.email ?: fallbackEmail)?.trim()?.lowercase() ?: ""

        // Step 3–4: Direct server read of studentUsers/{uid}
        if (checkStudentMappingFromServer(uid)) {
            throw UnauthorizedWardenException(
                "This account is registered as a Student account and cannot access the Warden app."
            )
        }

        // Step 5: Preserve pending Room sync data for the same account
        stopWardenListener()
        stopAllHostelListeners()
        clearLocalCacheIfDifferentAccount(context, normalizedEmail)

        // Step 6–8: Read/initialize wardens/{uid} and verify hostel ownership
        val warden = try {
            fetchWardenProfile(context, uid, normalizedEmail)
        } catch (missing: MissingWardenProfileException) {
            if (initialProfileData == null) {
                throw missing
            }
            try {
                createWardenProfileIfMissing(
                    uid = uid,
                    name = initialProfileData.name,
                    email = initialProfileData.email.ifBlank { normalizedEmail },
                    phone = initialProfileData.phone
                )
            } catch (profileErr: Exception) {
                logFirestoreOpError("CREATE", "wardens/$uid", profileErr)
                throw ProfileInitializationException(
                    if (isPermissionDenied(profileErr)) {
                        formatPermissionDeniedMessage("initializing warden profile", "wardens/{uid}", profileErr)
                    } else if (isNetworkError(profileErr)) {
                        "Network error while initializing your Warden profile. Please sign in again to finish setup."
                    } else {
                        mapFirebaseException(profileErr)
                    },
                    profileErr
                )
            }
            // Re-read and verify hostel ownership before choosing Create Hostel vs Dashboard
            fetchWardenProfile(context, uid, normalizedEmail)
        }

        if (warden.role != "warden") {
            throw UnauthorizedWardenException("Account role '${warden.role}' is not authorized for Warden access.")
        }

        // Step 9: Activate verified authenticated session
        activateAuthenticatedSession(context, warden)
        return warden
    }

    override suspend fun initSession(context: Context) {
        if (!sessionMutex.tryLock()) {
            Log.d(TAG, "initSession ignored: session verification already in progress.")
            return
        }
        try {
            _sessionState.value = AuthSessionState.CheckingSession
            val user = awaitCurrentUser()
            if (user == null) {
                stopWardenListener()
                stopAllHostelListeners()
                _currentWarden.value = null
                _isAuthenticated.value = false
                _sessionState.value = AuthSessionState.SignedOut
                return
            }

            _sessionState.value = AuthSessionState.LoadingProfile
            verifyAndInitializeSession(context, user, user.email)
        } catch (e: MissingWardenProfileException) {
            stopWardenListener()
            stopAllHostelListeners()
            _currentWarden.value = null
            _isAuthenticated.value = false
            _sessionState.value = AuthSessionState.NeedsProfileCompletion(
                uid = e.uid,
                email = e.email,
                prefillName = e.prefillName
            )
        } catch (e: UnauthorizedWardenException) {
            rejectUnauthorizedSession(context)
        } catch (e: PermissionDeniedAuthException) {
            stopWardenListener()
            stopAllHostelListeners()
            _currentWarden.value = null
            _isAuthenticated.value = false
            _sessionState.value = AuthSessionState.RecoverableError(
                e.message ?: "PERMISSION_DENIED: Missing or insufficient permissions."
            )
        } catch (e: NetworkAuthException) {
            // Preserve local offline cache and pending Room sync data on transient network errors
            stopWardenListener()
            stopAllHostelListeners()
            _currentWarden.value = null
            _isAuthenticated.value = false
            _sessionState.value = AuthSessionState.RecoverableError(
                e.message ?: "Network error. Please check your internet connection and retry."
            )
        } catch (e: Exception) {
            stopWardenListener()
            stopAllHostelListeners()
            _currentWarden.value = null
            _isAuthenticated.value = false
            _sessionState.value = AuthSessionState.RecoverableError(
                when {
                    isPermissionDenied(e) -> formatPermissionDeniedMessage("verifying warden session", "wardens/{uid}", e)
                    isNetworkError(e) -> "Network error while verifying session. Please check your internet connection and retry."
                    else -> "Unable to verify session: ${mapFirebaseException(e)}"
                }
            )
        } finally {
            sessionMutex.unlock()
        }
    }

    override suspend fun login(context: Context, email: String, pass: String): Result<Warden> {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank()) {
            return Result.failure(Exception("Enter your email address."))
        }
        if (pass.isBlank()) {
            return Result.failure(Exception("Enter your password."))
        }

        return sessionMutex.withLock {
            _sessionState.value = AuthSessionState.CheckingSession
            try {
                val authResult = auth.signInWithEmailAndPassword(trimmedEmail, pass).await()
                val user = authResult.user
                    ?: return@withLock Result.failure(Exception("Authentication failed: User is null."))

                _sessionState.value = AuthSessionState.LoadingProfile
                val warden = verifyAndInitializeSession(context, user, user.email ?: trimmedEmail)
                Result.success(warden)
            } catch (e: MissingWardenProfileException) {
                stopWardenListener()
                stopAllHostelListeners()
                _currentWarden.value = null
                _isAuthenticated.value = false
                _sessionState.value = AuthSessionState.NeedsProfileCompletion(
                    uid = e.uid,
                    email = e.email,
                    prefillName = e.prefillName
                )
                Result.failure(MissingWardenProfileException(e.uid, e.email, e.prefillName))
            } catch (e: UnauthorizedWardenException) {
                rejectUnauthorizedSession(context)
                Result.failure(Exception(e.message ?: "Unauthorized account."))
            } catch (e: PermissionDeniedAuthException) {
                stopWardenListener()
                stopAllHostelListeners()
                _currentWarden.value = null
                _isAuthenticated.value = false
                _sessionState.value = AuthSessionState.SignedOut
                try { auth.signOut() } catch (_: Exception) {}
                Result.failure(Exception(e.message ?: "PERMISSION_DENIED: Missing or insufficient permissions."))
            } catch (e: NetworkAuthException) {
                stopWardenListener()
                stopAllHostelListeners()
                _currentWarden.value = null
                _isAuthenticated.value = false
                _sessionState.value = AuthSessionState.SignedOut
                Result.failure(Exception(e.message ?: "Network error. Please check your internet connection."))
            } catch (e: Exception) {
                stopWardenListener()
                stopAllHostelListeners()
                _currentWarden.value = null
                _isAuthenticated.value = false
                _sessionState.value = AuthSessionState.SignedOut
                Result.failure(Exception(mapFirebaseException(e)))
            }
        }
    }

    override suspend fun register(
        context: Context,
        name: String,
        email: String,
        phone: String,
        pass: String
    ): Result<Warden> {
        val trimmedName = name.trim()
        val trimmedEmail = email.trim().lowercase()
        val trimmedPhone = phone.trim()

        if (trimmedName.isBlank()) {
            return Result.failure(Exception("Enter your full name."))
        }
        if (trimmedEmail.isBlank() || !trimmedEmail.contains("@") || !trimmedEmail.contains(".")) {
            return Result.failure(Exception("Enter a valid email address."))
        }
        if (trimmedPhone.isBlank() || trimmedPhone.length < 10) {
            return Result.failure(Exception("Enter a valid 10-digit phone number."))
        }
        if (pass.isBlank() || pass.length < 6) {
            return Result.failure(Exception("Password must be at least 6 characters long."))
        }

        return sessionMutex.withLock {
            _sessionState.value = AuthSessionState.CheckingSession
            try {
                val authResult = auth.createUserWithEmailAndPassword(trimmedEmail, pass).await()
                val user = authResult.user
                    ?: return@withLock Result.failure(Exception("Account creation failed: Firebase UID is null."))

                _sessionState.value = AuthSessionState.LoadingProfile
                val warden = verifyAndInitializeSession(
                    context = context,
                    user = user,
                    fallbackEmail = trimmedEmail,
                    initialProfileData = InitialProfileData(
                        name = trimmedName,
                        email = trimmedEmail,
                        phone = trimmedPhone
                    )
                )
                Result.success(warden)
            } catch (e: ProfileInitializationException) {
                // Keep the Auth account intact (never delete) and let user sign in to recover
                try { auth.signOut() } catch (_: Exception) {}
                _currentWarden.value = null
                _isAuthenticated.value = false
                _sessionState.value = AuthSessionState.SignedOut
                Result.failure(
                    Exception("Account created, but failed to initialize warden profile: ${e.message}. Sign in again to complete setup.")
                )
            } catch (e: UnauthorizedWardenException) {
                rejectUnauthorizedSession(context)
                Result.failure(Exception(e.message ?: "Unauthorized account."))
            } catch (e: PermissionDeniedAuthException) {
                stopWardenListener()
                stopAllHostelListeners()
                _currentWarden.value = null
                _isAuthenticated.value = false
                _sessionState.value = AuthSessionState.SignedOut
                try { auth.signOut() } catch (_: Exception) {}
                Result.failure(
                    Exception("Account created, but failed to initialize warden profile: ${e.message}. Sign in again to complete setup.")
                )
            } catch (e: NetworkAuthException) {
                stopWardenListener()
                stopAllHostelListeners()
                _currentWarden.value = null
                _isAuthenticated.value = false
                _sessionState.value = AuthSessionState.SignedOut
                Result.failure(
                    Exception("Account created, but could not complete verification: ${e.message}. Sign in again to complete setup.")
                )
            } catch (e: Exception) {
                stopWardenListener()
                stopAllHostelListeners()
                _currentWarden.value = null
                _isAuthenticated.value = false
                _sessionState.value = AuthSessionState.SignedOut
                Result.failure(Exception(mapFirebaseException(e)))
            }
        }
    }

    /**
     * Completes profile initialization for an already-authenticated email/password account
     * whose wardens/{uid} document is missing (e.g., interrupted registration).
     * Never creates a duplicate Auth account and never overwrites an existing Warden profile.
     */
    suspend fun completeWardenProfile(
        context: Context,
        name: String,
        phone: String
    ): Result<Warden> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Your session expired. Please sign in again."))

        val trimmedName = name.trim()
        val trimmedPhone = phone.trim()
        val normalizedEmail = user.email?.trim()?.lowercase() ?: ""

        if (trimmedName.isBlank()) {
            return Result.failure(Exception("Enter your full name."))
        }
        if (trimmedPhone.isBlank() || trimmedPhone.length < 10) {
            return Result.failure(Exception("Enter a valid 10-digit phone number."))
        }

        return sessionMutex.withLock {
            try {
                val warden = verifyAndInitializeSession(
                    context = context,
                    user = user,
                    fallbackEmail = normalizedEmail,
                    initialProfileData = InitialProfileData(
                        name = trimmedName,
                        email = normalizedEmail,
                        phone = trimmedPhone
                    )
                )
                Result.success(warden)
            } catch (e: UnauthorizedWardenException) {
                rejectUnauthorizedSession(context)
                Result.failure(Exception(e.message ?: "Unauthorized account."))
            } catch (e: ProfileInitializationException) {
                Result.failure(Exception(e.message ?: "Failed to initialize warden profile."))
            } catch (e: PermissionDeniedAuthException) {
                Result.failure(Exception(e.message ?: "PERMISSION_DENIED: Missing or insufficient permissions."))
            } catch (e: NetworkAuthException) {
                Result.failure(Exception(e.message ?: "Network error. Please check your internet connection."))
            } catch (e: Exception) {
                logFirestoreOpError("COMPLETE_PROFILE", "wardens/${user.uid}", e)
                val msg = if (isPermissionDenied(e)) {
                    formatPermissionDeniedMessage("completing warden profile", "wardens/{uid}", e)
                } else {
                    mapFirebaseException(e)
                }
                Result.failure(Exception(msg))
            }
        }
    }

    /**
     * Atomically creates wardens/{uid} ONLY if it does not already exist.
     * Existing Warden profiles are read back untouched to prevent overwriting.
     */
    private suspend fun createWardenProfileIfMissing(
        uid: String,
        name: String,
        email: String,
        phone: String
    ): Warden {
        val wardenRef = firestore.collection("wardens").document(uid)
        return firestore.runTransaction { tx ->
            val snap = tx.get(wardenRef)
            if (snap.exists()) {
                val existingRole = snap.getString("role") ?: ""
                if (existingRole.isNotBlank() && existingRole != "warden") {
                    throw UnauthorizedWardenException("Account role '$existingRole' is not authorized for Warden access.")
                }
                Warden(
                    uid = uid,
                    name = snap.getString("name") ?: name,
                    email = snap.getString("email") ?: email,
                    phone = snap.getString("phone") ?: phone,
                    role = existingRole.ifBlank { "warden" },
                    hostelId = snap.getString("hostelId"),
                    hostelName = snap.getString("hostelName") ?: "",
                    profileImageUrl = snap.getString("profileImageUrl")
                )
            } else {
                val wardenData = hashMapOf<String, Any?>(
                    "uid" to uid,
                    "name" to name,
                    "email" to email,
                    "phone" to phone,
                    "role" to "warden",
                    "hostelId" to null,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(wardenRef, wardenData)
                Warden(
                    uid = uid,
                    name = name,
                    email = email,
                    phone = phone,
                    role = "warden",
                    hostelId = null
                )
            }
        }.await()
    }

    private suspend fun activateAuthenticatedSession(context: Context, warden: Warden) {
        _currentWarden.value = warden
        _isAuthenticated.value = true
        startWardenProfileListener(warden.uid, warden.email)

        val hostelId = warden.hostelId
        if (!hostelId.isNullOrBlank()) {
            startAllListeners(hostelId)
            _sessionState.value = AuthSessionState.AuthenticatedWithHostel
        } else {
            _sessionState.value = AuthSessionState.NeedsHostelSetup
        }

        try {
            UserPreferencesRepository(context).saveUserSession(warden.email.trim().lowercase(), warden.hostelId)
        } catch (_: Exception) {}
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        val trimmedEmail = email.trim().lowercase()
        if (trimmedEmail.isBlank() || !trimmedEmail.contains("@") || !trimmedEmail.contains(".")) {
            return Result.failure(Exception("Enter a valid email address."))
        }
        return try {
            auth.sendPasswordResetEmail(trimmedEmail).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun updateWardenProfile(name: String, phone: String): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Authentication session expired."))

        val trimmedName = name.trim()
        val trimmedPhone = phone.trim()

        if (trimmedName.isBlank()) {
            return Result.failure(Exception("Full name is required."))
        }

        val path = "wardens/${user.uid}"
        return try {
            val updateData = hashMapOf<String, Any>(
                "name" to trimmedName,
                "phone" to trimmedPhone,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            firestore.collection("wardens").document(user.uid).update(updateData).await()

            _currentWarden.value = _currentWarden.value?.copy(
                name = trimmedName,
                phone = trimmedPhone
            )

            Result.success(Unit)
        } catch (e: Exception) {
            logFirestoreOpError("UPDATE", path, e)
            val msg = if (isPermissionDenied(e)) {
                formatPermissionDeniedMessage("updating warden profile", "wardens/{uid}", e)
            } else {
                mapFirebaseException(e)
            }
            Result.failure(Exception(msg))
        }
    }

    fun stopWardenListener() {
        wardenListener?.remove()
        wardenListener = null
    }

    private suspend fun rejectUnauthorizedSession(context: Context) {
        stopWardenListener()
        stopAllHostelListeners()
        try {
            androidx.work.WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(SYNC_WORK_NAME)
            VedaDatabase.getDatabase(context).clearAllTables()
        } catch (_: Exception) {}
        try {
            auth.signOut()
        } catch (_: Exception) {}
        try {
            UserPreferencesRepository(context).clearUserSession()
        } catch (_: Exception) {}
        _currentWarden.value = null
        _isAuthenticated.value = false
        _sessionState.value = AuthSessionState.SignedOut
    }

    override suspend fun logout(context: Context) {
        try {
            stopWardenListener()
            stopAllHostelListeners()

            androidx.work.WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(SYNC_WORK_NAME)

            val db = VedaDatabase.getDatabase(context)
            db.clearAllTables()

            auth.signOut()
        } catch (_: Exception) {}

        _currentWarden.value = null
        _isAuthenticated.value = false
        _sessionState.value = AuthSessionState.SignedOut

        try {
            UserPreferencesRepository(context).clearUserSession()
        } catch (_: Exception) {}
    }

    private suspend fun fetchWardenProfile(context: Context, uid: String, fallbackEmail: String?): Warden {
        val wardenPath = "wardens/$uid"
        val docSnap = try {
            firestore.collection("wardens").document(uid).get(Source.SERVER).await()
        } catch (e: Exception) {
            logFirestoreOpError("GET(SERVER)", wardenPath, e)
            if (isPermissionDenied(e)) {
                throw PermissionDeniedAuthException(
                    formatPermissionDeniedMessage("reading warden profile", "wardens/{uid}", e),
                    e
                )
            }
            if (isNetworkError(e)) {
                throw NetworkAuthException(
                    "Unable to reach Firebase to load your Warden profile. Check your internet connection and retry.",
                    e
                )
            }
            throw e
        }

        if (!docSnap.exists()) {
            Log.w(TAG, "Warden profile missing at [$wardenPath]; requesting profile completion.")
            throw MissingWardenProfileException(
                uid = uid,
                email = fallbackEmail?.trim()?.lowercase() ?: "",
                prefillName = auth.currentUser?.displayName?.trim() ?: ""
            )
        }

        val rawRole = docSnap.getString("role") ?: ""
        if (rawRole != "warden") {
            if (rawRole.isBlank()) {
                Log.e(TAG, "Warden profile at [$wardenPath] is missing required 'role' field.")
                throw PermissionDeniedAuthException(
                    "Warden profile is missing required 'role' field (wardens/{uid}). Please contact support or run profile migration."
                )
            }
            throw UnauthorizedWardenException("Account role '$rawRole' is not authorized for Warden access.")
        }

        val wardenName = docSnap.getString("name") ?: "Warden"
        val wardenEmail = docSnap.getString("email") ?: fallbackEmail ?: ""
        val wardenPhone = docSnap.getString("phone") ?: ""
        val rawHostelId = docSnap.getString("hostelId")
        var wardenHostelName = docSnap.getString("hostelName") ?: ""
        val wardenProfileImageUrl = docSnap.getString("profileImageUrl")
        var verifiedHostelId: String? = null

        if (!rawHostelId.isNullOrBlank()) {
            val hostelPath = "hostels/$rawHostelId"
            val hostelSnap = try {
                firestore.collection("hostels").document(rawHostelId).get(Source.SERVER).await()
            } catch (e: Exception) {
                logFirestoreOpError("GET(SERVER)", hostelPath, e)
                if (isPermissionDenied(e)) {
                    throw PermissionDeniedAuthException(
                        formatPermissionDeniedMessage("verifying assigned hostel", "hostels/{hostelId}", e),
                        e
                    )
                }
                if (isNetworkError(e)) {
                    throw NetworkAuthException(
                        "Unable to reach Firebase to verify your assigned hostel. Check your internet connection and retry.",
                        e
                    )
                }
                throw e
            }

            if (hostelSnap.exists()) {
                val ownerUid = hostelSnap.getString("createdBy")
                if (ownerUid == uid) {
                    verifiedHostelId = rawHostelId
                    if (wardenHostelName.isBlank()) {
                        wardenHostelName = hostelSnap.getString("name") ?: ""
                    }
                } else {
                    Log.w(TAG, "Hostel [$hostelPath] owner does not match warden UID; clearing unauthorized link.")
                    unlinkInvalidHostel(context, uid)
                }
            } else {
                Log.w(TAG, "Assigned hostel [$hostelPath] no longer exists on server; clearing stale link.")
                unlinkInvalidHostel(context, uid)
            }
        }

        // If hostelId was not directly verified from wardens/{uid}, query hostels strictly by authoritative createdBy ownership
        if (verifiedHostelId.isNullOrBlank()) {
            val queryPath = "hostels?where(createdBy==$uid)"
            val createdByQuery = try {
                firestore.collection("hostels")
                    .whereEqualTo("createdBy", uid)
                    .limit(1)
                    .get(Source.SERVER)
                    .await()
            } catch (e: Exception) {
                logFirestoreOpError("LIST(SERVER)", queryPath, e)
                if (isPermissionDenied(e)) {
                    throw PermissionDeniedAuthException(
                        formatPermissionDeniedMessage("checking owned hostels", "hostels", e),
                        e
                    )
                }
                if (isNetworkError(e)) {
                    throw NetworkAuthException(
                        "Unable to reach Firebase to check owned hostels. Check your internet connection and retry.",
                        e
                    )
                }
                throw e
            }

            if (!createdByQuery.isEmpty) {
                val hostelDoc = createdByQuery.documents[0]
                verifiedHostelId = hostelDoc.id
                if (wardenHostelName.isBlank()) {
                    wardenHostelName = hostelDoc.getString("name") ?: ""
                }
                try {
                    firestore.collection("wardens").document(uid).update(
                        mapOf(
                            "hostelId" to verifiedHostelId,
                            "hostelName" to wardenHostelName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    UserPreferencesRepository(context).updateAssignedHostelId(verifiedHostelId)
                } catch (e: Exception) {
                    logFirestoreOpError("UPDATE", wardenPath, e)
                    if (isPermissionDenied(e)) {
                        throw PermissionDeniedAuthException(
                            formatPermissionDeniedMessage("linking owned hostel", "wardens/{uid}", e),
                            e
                        )
                    }
                }
            }
        }

        return Warden(
            uid = uid,
            name = wardenName,
            email = wardenEmail,
            phone = wardenPhone,
            role = rawRole,
            hostelId = verifiedHostelId,
            hostelName = wardenHostelName,
            profileImageUrl = wardenProfileImageUrl
        )
    }

    private suspend fun unlinkInvalidHostel(context: Context, uid: String) {
        val wardenPath = "wardens/$uid"
        try {
            firestore.collection("wardens").document(uid).update(
                mapOf(
                    "hostelId" to null,
                    "hostelName" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            UserPreferencesRepository(context).updateAssignedHostelId("")
        } catch (e: Exception) {
            logFirestoreOpError("UPDATE", wardenPath, e)
            if (isPermissionDenied(e)) {
                throw PermissionDeniedAuthException(
                    formatPermissionDeniedMessage("clearing invalid hostel link", "wardens/{uid}", e),
                    e
                )
            }
        }
    }

    class MissingWardenProfileException(
        val uid: String,
        val email: String,
        val prefillName: String = ""
    ) : Exception("Your Warden profile is incomplete. Please finish setting up your name and phone number.")

    private class UnauthorizedWardenException(message: String) : Exception(message)

    private class PermissionDeniedAuthException(message: String, cause: Throwable? = null) :
        Exception(message, cause)

    private class NetworkAuthException(message: String, cause: Throwable? = null) :
        Exception(message, cause)

    private class ProfileInitializationException(message: String, cause: Throwable? = null) :
        Exception(message, cause)

    private fun mapFirebaseException(e: Exception): String {
        return when (e) {
            is FirebaseAuthInvalidUserException -> "No account found with this email address."
            is FirebaseAuthWeakPasswordException -> "Password is too weak. Please use at least 6 characters."
            is FirebaseAuthInvalidCredentialsException -> "Incorrect email address or password."
            is FirebaseAuthUserCollisionException -> "An account with this email address already exists."
            is FirebaseNetworkException -> "Network error. Please check your internet connection."
            is FirebaseAuthRecentLoginRequiredException -> "Please log in again to perform this action."
            is FirebaseFirestoreException -> "${e.code.name}: ${e.message ?: "Firestore request failed."}"
            else -> e.message?.takeIf { !it.contains("com.google.firebase") }
                ?: "Authentication failed. Please check your details and try again."
        }
    }
}
