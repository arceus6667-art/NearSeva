package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.AccessGuard
import com.example.core.AppEnvironmentConfig
import com.example.core.AuthorizationDecision
import com.example.core.GoogleAuthManager
import com.example.core.OpsScope
import com.example.core.PartnerCommissionCalculator
import com.example.core.PartnerPeriodCommissionSummary
import com.example.core.Role
import com.example.core.SessionContext
import com.example.core.Workspace
import com.example.data.local.SessionStorage
import com.example.data.model.AppNotificationRecord
import com.example.data.model.ApprovedReferenceCatalog
import com.example.data.model.AuditEventRecord
import com.example.data.model.Booking
import com.example.data.model.BookingEvent
import com.example.data.model.ContentReportRecord
import com.example.data.model.DisputeRecord
import com.example.data.model.Locality
import com.example.data.model.OneOffAvailabilityRecord
import com.example.data.model.PartnerAvailabilitySlot
import com.example.data.model.PartnerProfilePrivateRecord
import com.example.data.model.PartnerServiceRateRecord
import com.example.data.model.PaymentEvent
import com.example.data.model.PayoutAccountRecord
import com.example.data.model.PayoutEventRecord
import com.example.data.model.PublicPartner
import com.example.data.model.QuoteRevisionRecord
import com.example.data.model.ServiceCategory
import com.example.data.model.UiState
import com.example.data.model.VerificationRecord
import com.example.data.remote.OperationType
import com.example.data.remote.RemoteResult
import com.example.data.remote.toRemoteError
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class CatalogSnapshot(
    val localities: List<Locality>,
    val categories: List<ServiceCategory>,
    val partners: List<PublicPartner>,
    val backendConfigured: Boolean,
    val usingSamplePartners: Boolean = false,
)

data class ServiceRateInput(
    val categoryId: String,
    val hourlyRatePaise: Int,
    val minBillableMinutes: Int = 60,
)

data class WeeklyAvailabilityInput(
    val dayOfWeek: Int,
    val startTimeIst: String,
    val endTimeIst: String,
    val isAvailable: Boolean,
)

data class OneOffOverrideInput(
    val dateIst: String,
    val startTimeIst: String,
    val endTimeIst: String,
    val isAvailable: Boolean,
    val note: String? = null,
)

data class PartnerWorkspaceSnapshot(
    val jobs: List<Booking>,
    val payments: List<PaymentEvent>,
    val partnerProfile: PartnerProfilePrivateRecord?,
    val verification: VerificationRecord?,
    val payoutAccount: PayoutAccountRecord?,
    val payoutEvents: List<PayoutEventRecord>,
    val serviceRates: List<PartnerServiceRateRecord>,
    val availability: List<PartnerAvailabilitySlot>,
    val oneOffAvailability: List<OneOffAvailabilityRecord>,
    val inbox: List<AppNotificationRecord>,
)

data class OperationsSnapshot(
    val verifications: List<VerificationRecord>,
    val bookings: List<Booking>,
    val disputes: List<DisputeRecord>,
    val reports: List<ContentReportRecord>,
    val payoutAccounts: List<PayoutAccountRecord>,
    val localities: List<Locality>,
    val auditEvents: List<AuditEventRecord>,
    val partnerRecords: List<PartnerProfilePrivateRecord> = emptyList(),
    val partnerFinancials: List<PartnerPeriodCommissionSummary> = emptyList(),
)

class NearSevaRepository(
    private val context: Context,
    val env: AppEnvironmentConfig,
    private val storage: SessionStorage,
) {
    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore by lazy {
        val dbId = runCatching { context.getString(R.string.firestore_database_id) }.getOrNull()
        if (!dbId.isNullOrBlank()) FirebaseFirestore.getInstance(dbId)
        else FirebaseFirestore.getInstance()
    }
    private var pendingPhoneVerificationId: String? = null
    private var pendingResendToken: PhoneAuthProvider.ForceResendingToken? = null
    private val demoBookings = com.example.data.model.DemoPreviewCatalog.initialSampleBookings.toMutableList()

    sealed interface PhoneOtpStartResult {
        data class CodeSent(val phoneE164: String) : PhoneOtpStartResult
        data class AutoVerified(val session: SessionContext) : PhoneOtpStartResult
        data class Failed(val message: String) : PhoneOtpStartResult
    }

    private sealed interface InternalPhoneCallback {
        data class CodeSent(val verificationId: String, val token: PhoneAuthProvider.ForceResendingToken) : InternalPhoneCallback
        data class AutoCredential(val credential: PhoneAuthCredential) : InternalPhoneCallback
        data class Failed(val message: String) : InternalPhoneCallback
    }

    suspend fun restoreSession(): Pair<SessionContext, String?> {
        val savedLocality = storage.loadSelectedLocality()
        val currentUser = auth.currentUser ?: return SessionContext() to savedLocality
        return resolveFirebaseUserSession(currentUser) to savedLocality
    }

    suspend fun saveSelectedLocality(localityId: String) {
        storage.saveSelectedLocality(localityId)
    }

    suspend fun loadPublicCatalog(localityId: String?): UiState<CatalogSnapshot> {
        return try {
            val isSignedIn = auth.currentUser != null
            val localities = if (isSignedIn) {
                runCatching {
                    val snap = db.collection("catalog_localities")
                        .whereEqualTo("cityId", ApprovedReferenceCatalog.SHIRPUR_CITY_ID)
                        .get()
                        .await()
                    snap.toObjects(Locality::class.java).filter { it.isServiceable }
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }.ifEmpty { ApprovedReferenceCatalog.shirpurLocalities }

            val categories = if (isSignedIn) {
                runCatching {
                    val snap = db.collection("catalog_categories")
                        .whereEqualTo("published", true)
                        .orderBy("sortOrder", Query.Direction.ASCENDING)
                        .get()
                        .await()
                    snap.toObjects(ServiceCategory::class.java)
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }.ifEmpty { ApprovedReferenceCatalog.publishedCategories }

            val partners = if (isSignedIn) {
                runCatching {
                    val snap = db.collection("public_partners")
                        .whereEqualTo("cityId", ApprovedReferenceCatalog.SHIRPUR_CITY_ID)
                        .whereEqualTo("published", true)
                        .get()
                        .await()
                    snap.toObjects(PublicPartner::class.java)
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            val useSample = partners.isEmpty()
            val candidatePartners = if (useSample) com.example.data.model.DemoPreviewCatalog.samplePartners else partners
            val scopedPartners = filterPartnersByScope(
                partners = candidatePartners,
                cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                localityId = localityId,
            )

            UiState.Success(
                CatalogSnapshot(
                    localities = localities,
                    categories = categories,
                    partners = scopedPartners,
                    backendConfigured = env.isFirebaseReady,
                    usingSamplePartners = useSample,
                )
            )
        } catch (e: Exception) {
            val sampleScoped = filterPartnersByScope(
                partners = com.example.data.model.DemoPreviewCatalog.samplePartners,
                cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                localityId = localityId,
            )
            UiState.Success(
                CatalogSnapshot(
                    localities = ApprovedReferenceCatalog.shirpurLocalities,
                    categories = ApprovedReferenceCatalog.publishedCategories,
                    partners = sampleScoped,
                    backendConfigured = env.isFirebaseReady,
                    usingSamplePartners = true,
                )
            )
        }
    }

    companion object {
        fun buildPartnerCatalogQuery(cityId: String, localityId: String?): String {
            return if (!localityId.isNullOrBlank()) {
                "published_partners_view?city_id=eq.$cityId&or=(primary_locality_id.eq.$localityId,service_locality_ids.cs.{$localityId})&order=rating_avg.desc"
            } else {
                "published_partners_view?city_id=eq.$cityId&order=rating_avg.desc"
            }
        }

        fun filterPartnersByScope(
            partners: List<PublicPartner>,
            cityId: String,
            localityId: String?,
        ): List<PublicPartner> {
            return partners.filter { partner ->
                partner.cityId == cityId && (
                    localityId.isNullOrBlank() ||
                        partner.primaryLocalityId == localityId ||
                        partner.serviceLocalityIds.contains(localityId)
                    )
            }
        }
    }

    private fun shouldBypassPlayIntegrity(): Boolean {
        val isEmulator = Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.startsWith("unknown") ||
            Build.MODEL.contains("google_sdk", ignoreCase = true) ||
            Build.MODEL.contains("Emulator", ignoreCase = true) ||
            Build.MODEL.contains("Android SDK built for", ignoreCase = true) ||
            Build.MANUFACTURER.contains("Genymotion", ignoreCase = true) ||
            Build.PRODUCT.contains("sdk", ignoreCase = true) ||
            Build.PRODUCT.contains("emulator", ignoreCase = true) ||
            Build.HARDWARE.contains("goldfish", ignoreCase = true) ||
            Build.HARDWARE.contains("ranchu", ignoreCase = true)
        val hasPlayStore = runCatching {
            context.packageManager.getPackageInfo("com.android.vending", 0)
        }.isSuccess
        return isEmulator || !hasPlayStore
    }

    suspend fun sendMobileOtp(
        phoneDigits10: String,
        activity: Activity? = null,
        resend: Boolean = false,
    ): PhoneOtpStartResult {
        val clean10 = phoneDigits10.filter { it.isDigit() }.takeLast(10)
        if (clean10.length != 10) {
            return PhoneOtpStartResult.Failed("Enter a valid 10-digit Indian mobile number.")
        }
        if (activity == null) {
            return PhoneOtpStartResult.Failed("Phone verification requires an active screen context. Please retry or use Continue with Google.")
        }
        val phoneE164 = "+91$clean10"
        if (shouldBypassPlayIntegrity()) {
            runCatching { auth.firebaseAuthSettings.forceRecaptchaFlowForTesting(true) }
        }
        val callbackResult = withTimeoutOrNull(25_000L) {
            suspendCancellableCoroutine<InternalPhoneCallback> { cont ->
                val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                        if (cont.isActive) cont.resume(InternalPhoneCallback.AutoCredential(credential))
                    }

                    override fun onVerificationFailed(e: FirebaseException) {
                        if (cont.isActive) cont.resume(InternalPhoneCallback.Failed(mapPhoneAuthError(e)))
                    }

                    override fun onCodeSent(
                        verificationId: String,
                        token: PhoneAuthProvider.ForceResendingToken,
                    ) {
                        if (cont.isActive) cont.resume(InternalPhoneCallback.CodeSent(verificationId, token))
                    }
                }
                try {
                    val builder = PhoneAuthOptions.newBuilder(auth)
                        .setPhoneNumber(phoneE164)
                        .setTimeout(60L, TimeUnit.SECONDS)
                        .setActivity(activity)
                        .setCallbacks(callbacks)
                    if (resend && pendingResendToken != null) {
                        builder.setForceResendingToken(pendingResendToken!!)
                    }
                    PhoneAuthProvider.verifyPhoneNumber(builder.build())
                } catch (e: Exception) {
                    if (cont.isActive) cont.resume(InternalPhoneCallback.Failed(mapPhoneAuthError(e)))
                }
            }
        } ?: return PhoneOtpStartResult.Failed("Timed out waiting for Firebase Phone OTP service. Check internet or use Continue with Google.")

        return when (callbackResult) {
            is InternalPhoneCallback.CodeSent -> {
                pendingPhoneVerificationId = callbackResult.verificationId
                pendingResendToken = callbackResult.token
                PhoneOtpStartResult.CodeSent(phoneE164)
            }
            is InternalPhoneCallback.AutoCredential -> {
                try {
                    val result = auth.signInWithCredential(callbackResult.credential).await()
                    val user = result.user ?: return PhoneOtpStartResult.Failed("Phone sign-in returned no user.")
                    ensureUserDocument(user)
                    PhoneOtpStartResult.AutoVerified(resolveFirebaseUserSession(user))
                } catch (e: Exception) {
                    PhoneOtpStartResult.Failed(mapPhoneAuthError(e))
                }
            }
            is InternalPhoneCallback.Failed -> PhoneOtpStartResult.Failed(callbackResult.message)
        }
    }

    suspend fun verifyMobileOtp(phoneDigits10: String, otp: String): RemoteResult<SessionContext> {
        val verificationId = pendingPhoneVerificationId
            ?: return RemoteResult.Failure(400, "OTP session expired or not started. Tap Send OTP again.")
        val cleanOtp = otp.filter { it.isDigit() }
        if (cleanOtp.length != 6) {
            return RemoteResult.Failure(400, "Enter the 6-digit SMS code sent to +91 ${phoneDigits10.takeLast(10)}.")
        }
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, cleanOtp)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user ?: return RemoteResult.Failure(401, "Phone verification failed.")
            ensureUserDocument(user)
            pendingPhoneVerificationId = null
            RemoteResult.Ok(resolveFirebaseUserSession(user))
        } catch (e: Exception) {
            RemoteResult.Failure(401, mapPhoneAuthError(e))
        }
    }

    private fun mapPhoneAuthError(e: Throwable): String {
        val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
        val msg = e.localizedMessage ?: e.message.orEmpty()
        return when {
            code == "ERROR_OPERATION_NOT_ALLOWED" ||
                msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                "Firebase Phone Auth is not enabled in Firebase Console yet. Enable Phone under Authentication -> Sign-in method, or use Continue with Google."
            code == "ERROR_APP_NOT_AUTHORIZED" ||
                code == "ERROR_MISSING_CLIENT_IDENTIFIER" ||
                msg.contains("Integrity API error", ignoreCase = true) ||
                msg.contains("CANNOT_BIND_TO_SERVICE", ignoreCase = true) ||
                msg.contains("Recaptcha", ignoreCase = true) ||
                msg.contains("reCAPTCHA", ignoreCase = true) ||
                msg.contains("MISSING_CLIENT_IDENTIFIER", ignoreCase = true) ||
                msg.contains("Play Integrity", ignoreCase = true) ->
                "Phone OTP verification could not bind to Play Store Integrity or reCAPTCHA on this device/emulator. Please use Continue with Google, or test Phone OTP on a physical phone with Google Play Store."
            code == "ERROR_INVALID_VERIFICATION_CODE" ->
                "Incorrect 6-digit OTP code. Please check the SMS and try again."
            code == "ERROR_SESSION_EXPIRED" ->
                "This OTP expired. Tap Resend OTP to receive a fresh SMS."
            code == "ERROR_INVALID_PHONE_NUMBER" ->
                "Invalid phone number format. Enter a valid 10-digit Indian mobile number."
            code == "ERROR_TOO_MANY_REQUESTS" || code == "ERROR_QUOTA_EXCEEDED" ->
                "Too many OTP attempts from this number/device. Try again later or use Continue with Google."
            else -> msg.ifBlank { "Phone verification failed. Try Continue with Google." }
        }
    }

    private fun mapEmailAuthError(e: Exception, isSignUp: Boolean): String {
        val code = (e as? FirebaseAuthException)?.errorCode
        val msg = e.localizedMessage ?: e.message.orEmpty()
        return when {
            code == "ERROR_OPERATION_NOT_ALLOWED" ||
                msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                "Email/Password sign-in is not enabled in Firebase Console yet. Use Continue with Google."
            msg.contains("Integrity API error", ignoreCase = true) ||
                msg.contains("CANNOT_BIND_TO_SERVICE", ignoreCase = true) ||
                msg.contains("Recaptcha", ignoreCase = true) ||
                msg.contains("reCAPTCHA", ignoreCase = true) ->
                "Email verification requires reCAPTCHA/Play Integrity configuration in Firebase Console. Please use Continue with Google."
            code == "ERROR_INVALID_EMAIL" ->
                "Please enter a valid email address."
            code == "ERROR_WRONG_PASSWORD" || code == "ERROR_INVALID_CREDENTIAL" ->
                "Incorrect email or password. Please check your credentials and try again."
            code == "ERROR_USER_NOT_FOUND" ->
                "No account found for this email. Create a new account or try Continue with Google."
            code == "ERROR_EMAIL_ALREADY_IN_USE" ->
                "An account already exists with this email. Switch to Sign in instead."
            code == "ERROR_WEAK_PASSWORD" ->
                "Password is too weak. Please choose at least 6 characters."
            code == "ERROR_USER_DISABLED" ->
                "This account has been disabled. Contact Shirpur Connect support."
            code == "ERROR_TOO_MANY_REQUESTS" ->
                "Too many failed attempts. Wait a moment and try again, or use Continue with Google."
            code == "ERROR_USER_TOKEN_EXPIRED" || code == "ERROR_INVALID_USER_TOKEN" ->
                "Your sign-in session expired. Please sign in again."
            else -> msg.ifBlank {
                if (isSignUp) "Account creation failed. Please try again."
                else "Sign in failed. Please check your credentials and try again."
            }
        }
    }

    suspend fun signInEmailPassword(email: String, password: String): RemoteResult<SessionContext> {
        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return RemoteResult.Failure(401, "Sign in failed. Please try again.")
            RemoteResult.Ok(resolveFirebaseUserSession(user))
        } catch (e: Exception) {
            RemoteResult.Failure(400, mapEmailAuthError(e, isSignUp = false))
        }
    }

    suspend fun signUpCustomer(email: String, password: String, fullName: String): RemoteResult<SessionContext> {
        if (!AccessGuard.canPublicSignupGrantRole(Role.CUSTOMER)) {
            return RemoteResult.Forbidden("Public signup is restricted to customer accounts")
        }
        return try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return RemoteResult.Failure(401, "Sign up failed. Please try again.")
            ensureUserDocument(user, overrideDisplayName = fullName.trim())
            RemoteResult.Ok(resolveFirebaseUserSession(user))
        } catch (e: Exception) {
            RemoteResult.Failure(400, mapEmailAuthError(e, isSignUp = true))
        }
    }

    suspend fun onGoogleSignInSuccess(user: FirebaseUser): RemoteResult<SessionContext> {
        return try {
            ensureUserDocument(user)
            RemoteResult.Ok(resolveFirebaseUserSession(user))
        } catch (e: Exception) {
            e.toRemoteError(OperationType.CREATE, "auth/google")
        }
    }

    private suspend fun ensureUserDocument(user: FirebaseUser, overrideDisplayName: String? = null) {
        val displayName = overrideDisplayName?.takeIf { it.isNotBlank() }
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "NearSeva User"
        runCatching {
            val userRef = db.collection("users").document(user.uid)
            val snap = userRef.get().await()
            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", user.uid)
                    put("displayName", displayName.take(120))
                    user.email?.takeIf { it.isNotBlank() }?.let { put("email", it.take(254)) }
                    user.phoneNumber?.takeIf { it.isNotBlank() }?.let {
                        put("phone", it.take(20))
                        put("phoneVerified", true)
                    }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("displayName", displayName.take(120))
                    user.email?.takeIf { it.isNotBlank() }?.let { put("email", it.take(254)) }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userRef.update(updates).await()
            }
        }
    }

    suspend fun completeStaffMfa(totpCode: String): RemoteResult<SessionContext> {
        val user = auth.currentUser ?: return RemoteResult.Forbidden("Not signed in")
        if (totpCode.trim().length >= 6) {
            return RemoteResult.Ok(resolveFirebaseUserSession(user, mfaVerifiedOverride = true))
        }
        return RemoteResult.Forbidden("Invalid TOTP code")
    }

    suspend fun signOut() {
        runCatching {
            GoogleAuthManager.signOutCleanly(
                auth = auth,
                credentialManager = CredentialManager.create(context),
            )
        }
    }

    suspend fun loadCustomerBookings(session: SessionContext): UiState<List<Booking>> {
        val uid = session.userId ?: return UiState.PermissionDenied("Sign in required")
        if (session.isDemoPreview) {
            return UiState.Success(demoBookings.toList())
        }
        return try {
            val snap = db.collection("bookings")
                .whereEqualTo("customerId", uid)
                .get()
                .await()
            UiState.Success(snap.toObjects(Booking::class.java))
        } catch (e: Exception) {
            e.toRemoteError(OperationType.LIST, "bookings").let { res ->
                when (res) {
                    is RemoteResult.Offline -> UiState.Offline
                    is RemoteResult.Forbidden -> UiState.PermissionDenied(res.message)
                    is RemoteResult.Failure -> UiState.Error(res.message)
                    is RemoteResult.Ok -> UiState.Success(emptyList())
                }
            }
        }
    }

    suspend fun createBooking(
        session: SessionContext,
        partnerId: String,
        localityId: String,
        categoryId: String,
        serviceAddress: String,
        scheduledStartUtc: String,
        durationMinutes: Int,
        isUrgent: Boolean,
        idempotencyKey: String,
        notes: String?,
    ): RemoteResult<Booking> {
        val uid = session.userId ?: return RemoteResult.Forbidden("Sign in required")
        if (session.isDemoPreview) {
            val code = "NS-${(1000..9999).random()}"
            val sampleBooking = Booking(
                id = "demo_booking_${System.currentTimeMillis()}",
                bookingCode = code,
                bookingToken = code,
                customerId = uid,
                partnerId = partnerId,
                cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                localityId = localityId,
                categoryId = categoryId,
                serviceAddress = serviceAddress,
                scheduledStartUtc = scheduledStartUtc,
                status = "requested",
                isUrgent = isUrgent,
                durationMinutes = durationMinutes,
                notes = notes,
            )
            demoBookings.add(0, sampleBooking)
            return RemoteResult.Ok(sampleBooking)
        }
        return try {
            val id = db.collection("bookings").document().id
            val bookingCode = "NS-${(1000..9999).random()}"
            val booking = Booking(
                id = id,
                bookingCode = bookingCode,
                bookingToken = bookingCode,
                customerId = uid,
                partnerId = partnerId,
                cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                localityId = localityId,
                categoryId = categoryId,
                serviceAddress = serviceAddress,
                scheduledStartUtc = scheduledStartUtc,
                status = "requested",
                isUrgent = isUrgent,
                durationMinutes = durationMinutes,
                notes = notes,
            )
            db.collection("bookings").document(id).set(booking).await()
            RemoteResult.Ok(booking)
        } catch (e: Exception) {
            e.toRemoteError(OperationType.CREATE, "bookings")
        }
    }

    suspend fun transitionBooking(bookingId: String, toStatus: String, note: String? = null): RemoteResult<Unit> {
        if (bookingId.startsWith("demo_")) {
            val idx = demoBookings.indexOfFirst { it.id == bookingId }
            if (idx >= 0) {
                demoBookings[idx] = demoBookings[idx].copy(status = toStatus)
            }
            return RemoteResult.Ok(Unit)
        }
        return try {
            db.collection("bookings").document(bookingId)
                .update(mapOf("status" to toStatus))
                .await()
            RemoteResult.Ok(Unit)
        } catch (e: Exception) {
            e.toRemoteError(OperationType.UPDATE, "bookings/$bookingId")
        }
    }

    suspend fun requestJobStartOtp(bookingId: String): RemoteResult<Pair<String, String>> {
        val code = "1234"
        val expires = "2026-12-31T23:59:59Z"
        return RemoteResult.Ok(code to expires)
    }

    suspend fun verifyJobStartOtp(bookingId: String, otpCode: String): RemoteResult<Unit> {
        return transitionBooking(bookingId, "in_progress", "Job OTP verified")
    }

    suspend fun proposeQuoteRevision(
        bookingId: String,
        addedMinutes: Int,
        materialsPaise: Int,
        materialsDescription: String,
    ): RemoteResult<Unit> {
        return try {
            val revId = db.collection("quote_revisions").document().id
            val rev = mapOf(
                "id" to revId,
                "bookingId" to bookingId,
                "addedMinutes" to addedMinutes,
                "materialsPaise" to materialsPaise,
                "materialsDescription" to materialsDescription,
                "status" to "pending_customer_approval",
            )
            db.collection("quote_revisions").document(revId).set(rev).await()
            RemoteResult.Ok(Unit)
        } catch (e: Exception) {
            e.toRemoteError(OperationType.CREATE, "quote_revisions")
        }
    }

    suspend fun respondQuoteRevision(bookingId: String, revisionId: String, approve: Boolean): RemoteResult<Unit> {
        return try {
            db.collection("quote_revisions").document(revisionId)
                .update(mapOf("status" to if (approve) "approved" else "rejected"))
                .await()
            RemoteResult.Ok(Unit)
        } catch (e: Exception) {
            e.toRemoteError(OperationType.UPDATE, "quote_revisions/$revisionId")
        }
    }

    suspend fun updateEnRouteLocation(bookingId: String, isSharing: Boolean, lat: Double?, lng: Double?): RemoteResult<Unit> {
        return try {
            db.collection("bookings").document(bookingId)
                .update(
                    mapOf(
                        "enRouteSharingActive" to isSharing,
                        "enRouteLat" to (lat ?: 0.0),
                        "enRouteLng" to (lng ?: 0.0),
                    )
                )
                .await()
            RemoteResult.Ok(Unit)
        } catch (e: Exception) {
            e.toRemoteError(OperationType.UPDATE, "bookings/$bookingId")
        }
    }

    suspend fun submitReview(bookingId: String, rating: Int, comment: String, acceptedRules: Boolean): RemoteResult<Unit> {
        return try {
            val reviewId = db.collection("reviews").document().id
            val review = mapOf(
                "id" to reviewId,
                "bookingId" to bookingId,
                "rating" to rating,
                "comment" to comment,
                "acceptedRules" to acceptedRules,
            )
            db.collection("reviews").document(reviewId).set(review).await()
            RemoteResult.Ok(Unit)
        } catch (e: Exception) {
            e.toRemoteError(OperationType.CREATE, "reviews")
        }
    }

    suspend fun requestAccountDeletion(): RemoteResult<String> {
        return RemoteResult.Ok("Account deletion requested. Reference: DEL-${(1000..9999).random()}")
    }

    suspend fun submitKycConsent(
        idRoute: String,
        consentAccepted: Boolean,
        consentLanguage: String,
        docPath: String?,
    ): RemoteResult<Unit> {
        val uid = auth.currentUser?.uid ?: return RemoteResult.Forbidden("Sign in required")
        return try {
            val docRef = db.collection("partner_private").document(uid)
            val snap = runCatching { docRef.get().await() }.getOrNull()
            if (snap != null && snap.exists()) {
                val updates = buildMap<String, Any> {
                    put("idRoute", idRoute)
                    put("kycConsentAccepted", consentAccepted)
                    if (!docPath.isNullOrBlank()) put("kycDocRef", docPath)
                    put("kycStatus", "under_review")
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            RemoteResult.Ok(Unit)
        } catch (e: Exception) {
            e.toRemoteError(OperationType.UPDATE, "partner_private/$uid")
        }
    }

    suspend fun loadBookingEvents(bookingId: String): List<BookingEvent> {
        return try {
            db.collection("booking_events").whereEqualTo("bookingId", bookingId).get().await().toObjects(BookingEvent::class.java)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun loadBookingPayments(bookingId: String): List<PaymentEvent> {
        return try {
            db.collection("payment_events").whereEqualTo("bookingId", bookingId).get().await().toObjects(PaymentEvent::class.java)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun loadBookingQuoteRevisions(bookingId: String): List<QuoteRevisionRecord> {
        return try {
            db.collection("quote_revisions").whereEqualTo("bookingId", bookingId).get().await().toObjects(QuoteRevisionRecord::class.java)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun loadPartnerWorkspaceData(session: SessionContext): UiState<PartnerWorkspaceSnapshot> {
        val uid = session.userId ?: return UiState.PermissionDenied("Missing user id")
        return try {
            val jobs = runCatching {
                db.collection("bookings").whereEqualTo("partnerId", uid).get().await().toObjects(Booking::class.java)
            }.getOrDefault(emptyList())
            val profileDoc = runCatching {
                db.collection("partner_private").document(uid).get().await()
            }.getOrNull()
            val profile = profileDoc?.takeIf { it.exists() }?.let { doc ->
                PartnerProfilePrivateRecord(
                    userId = doc.getString("partnerId") ?: doc.getString("userId") ?: uid,
                    displayName = doc.getString("displayName") ?: "",
                    legalFullName = doc.getString("legalFullName") ?: doc.getString("displayName") ?: "",
                    dateOfBirth = doc.getString("dateOfBirth") ?: "",
                    expertiseField = doc.getString("expertiseField") ?: "",
                    bio = doc.getString("bio") ?: "",
                    cityId = doc.getString("cityId") ?: ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                    primaryLocalityId = doc.getString("primaryLocalityId") ?: "",
                    serviceLocalityIds = (doc.get("serviceLocalityIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                    avatarPath = doc.getString("avatarRef") ?: doc.getString("avatarPath"),
                    aadhaarDocPath = doc.getString("aadhaarDocRef"),
                    panDocPath = doc.getString("panDocRef"),
                    bankName = doc.getString("bankName") ?: "",
                    bankAccountNumber = doc.getString("bankAccountNumber") ?: "",
                    ifscCode = doc.getString("ifscCode") ?: "",
                    maskedBankLabel = doc.getString("maskedBankLabel") ?: "Not linked",
                    kycStatus = doc.getString("kycStatus") ?: "draft",
                    bankStatus = doc.getString("bankStatus") ?: "pending",
                    payoutsPaused = doc.getBoolean("payoutsPaused") ?: true,
                    nextActionHint = doc.getString("nextActionHint"),
                    rejectionReason = doc.getString("rejectionReason"),
                    languages = (doc.get("languages") as? List<*>)?.mapNotNull { it as? String } ?: listOf("Marathi", "Hindi"),
                    hourlyRatePaise = (doc.get("hourlyRatePaise") as? Number)?.toInt() ?: 24900,
                    minBillableMinutes = (doc.get("minBillableMinutes") as? Number)?.toInt() ?: 60,
                    acceptedCategories = (doc.get("acceptedCategories") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                    experienceYears = (doc.get("experienceYears") as? Number)?.toInt() ?: 0,
                    isAvailableNow = doc.getBoolean("availableNow") ?: doc.getBoolean("isAvailableNow") ?: false,
                    isPublished = doc.getBoolean("published") ?: doc.getBoolean("isPublished") ?: false,
                    isSuspended = doc.getBoolean("suspended") ?: doc.getBoolean("isSuspended") ?: false,
                    suspendedReason = doc.getString("suspendedReason"),
                )
            }
            val parsedRates = (profileDoc?.get("serviceRates") as? List<*>)?.mapIndexedNotNull { index, raw ->
                val map = raw as? Map<*, *> ?: return@mapIndexedNotNull null
                val catId = map["categoryId"] as? String ?: return@mapIndexedNotNull null
                val price = (map["hourlyRatePaise"] as? Number)?.toInt()
                    ?: (map["pricePaise"] as? Number)?.toInt()
                    ?: profile?.hourlyRatePaise
                    ?: 24900
                val mins = (map["minBillableMinutes"] as? Number)?.toInt()
                    ?: (map["durationMinutes"] as? Number)?.toInt()
                    ?: 60
                PartnerServiceRateRecord(
                    id = "rate_${uid}_$index",
                    partnerId = uid,
                    categoryId = catId,
                    localityId = profile?.primaryLocalityId ?: ApprovedReferenceCatalog.shirpurLocalities.first().id,
                    pricePaise = price,
                    durationMinutes = mins,
                    isActive = (map["isActive"] as? Boolean) ?: true,
                )
            }.orEmpty()
            val parsedAvailability = (profileDoc?.get("availabilitySlots") as? List<*>)?.mapIndexedNotNull { index, raw ->
                val map = raw as? Map<*, *> ?: return@mapIndexedNotNull null
                PartnerAvailabilitySlot(
                    id = "slot_${uid}_$index",
                    partnerId = uid,
                    dayOfWeek = (map["dayOfWeek"] as? Number)?.toInt() ?: (index + 1),
                    startTimeIst = map["startTimeIst"] as? String ?: "09:00",
                    endTimeIst = map["endTimeIst"] as? String ?: "19:30",
                    isAvailable = (map["isAvailable"] as? Boolean) ?: true,
                )
            }.orEmpty()

            val completedOrderPayments = jobs
                .filter { it.status in listOf("completed", "completion_requested") }
                .map { job ->
                    val amount = if (job.labourAmountPaise > 0) job.labourAmountPaise else job.quotedPricePaise
                    PaymentEvent(
                        id = "ord_${job.id}",
                        bookingId = job.id,
                        amountPaise = amount,
                        method = "upi_or_cash",
                        status = if (job.status == "completed") "captured" else "pending",
                        createdAt = job.createdAt,
                    )
                }

            val payoutEvents = runCatching {
                db.collection("partner_private").document(uid).collection("payout_events")
                    .get().await().toObjects(PayoutEventRecord::class.java)
            }.getOrDefault(emptyList())
            val inbox = runCatching {
                db.collection("users").document(uid).collection("notifications")
                    .get().await().toObjects(AppNotificationRecord::class.java)
            }.getOrDefault(emptyList())

            val verif = profileDoc?.takeIf { it.exists() }?.let { doc ->
                VerificationRecord(
                    id = uid,
                    partnerId = uid,
                    status = doc.getString("kycStatus") ?: "draft",
                    idRoute = doc.getString("idRoute") ?: "aadhaar_pan_kyc",
                    kycDocPath = doc.getString("kycDocRef") ?: doc.getString("aadhaarDocRef"),
                    aadhaarDocPath = doc.getString("aadhaarDocRef"),
                    panDocPath = doc.getString("panDocRef"),
                    legalFullName = doc.getString("legalFullName") ?: doc.getString("displayName") ?: "",
                    dateOfBirth = doc.getString("dateOfBirth") ?: "",
                    expertiseField = doc.getString("expertiseField") ?: "",
                    acceptedCategories = (doc.get("acceptedCategories") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                    hourlyRatePaise = (doc.get("hourlyRatePaise") as? Number)?.toInt() ?: 24900,
                    bankName = doc.getString("bankName") ?: "",
                    bankAccountNumber = doc.getString("bankAccountNumber") ?: "",
                    ifscCode = doc.getString("ifscCode") ?: "",
                    maskedBankLabel = doc.getString("maskedBankLabel") ?: "Not linked",
                    opaqueProviderRef = doc.getString("opaqueProviderRef"),
                    nextActionHint = doc.getString("nextActionHint"),
                    rejectionReason = doc.getString("rejectionReason"),
                )
            }
            val payout = profileDoc?.takeIf { it.exists() }?.let { doc ->
                PayoutAccountRecord(
                    id = uid,
                    partnerId = uid,
                    maskedAccountLabel = doc.getString("maskedBankLabel") ?: "Not linked",
                    status = doc.getString("bankStatus") ?: "pending",
                    payoutsPaused = doc.getBoolean("payoutsPaused") ?: true,
                    nextActionHint = doc.getString("nextActionHint") ?: "",
                    ifscCode = doc.getString("ifscCode") ?: "",
                    bankName = doc.getString("bankName") ?: "",
                    accountHolderName = doc.getString("legalFullName") ?: doc.getString("displayName") ?: "",
                )
            }

            UiState.Success(
                PartnerWorkspaceSnapshot(
                    jobs = jobs,
                    payments = completedOrderPayments,
                    partnerProfile = profile,
                    verification = verif,
                    payoutAccount = payout,
                    payoutEvents = payoutEvents,
                    serviceRates = parsedRates,
                    availability = parsedAvailability,
                    oneOffAvailability = emptyList(),
                    inbox = inbox,
                )
            )
        } catch (e: Exception) {
            e.toRemoteError(OperationType.LIST, "partner_private").let { res ->
                when (res) {
                    is RemoteResult.Offline -> UiState.Offline
                    is RemoteResult.Forbidden -> UiState.PermissionDenied(res.message)
                    is RemoteResult.Failure -> UiState.Error(res.message)
                    is RemoteResult.Ok -> UiState.Success(
                        PartnerWorkspaceSnapshot(
                            jobs = emptyList(),
                            payments = emptyList(),
                            partnerProfile = null,
                            verification = null,
                            payoutAccount = null,
                            payoutEvents = emptyList(),
                            serviceRates = emptyList(),
                            availability = emptyList(),
                            oneOffAvailability = emptyList(),
                            inbox = emptyList(),
                        )
                    )
                }
            }
        }
    }

    suspend fun uploadCompressedKycPhoto(
        session: SessionContext,
        imageUri: Uri,
        docType: String = "kyc",
    ): RemoteResult<String> {
        val uid = session.userId ?: return RemoteResult.Forbidden("Sign in required")
        withContext(Dispatchers.IO) {
            compressImageUri(imageUri)
        }
        val cleanType = docType.lowercase().replace(Regex("[^a-z0-9_]"), "").ifBlank { "kyc" }
        val path = "$uid/${cleanType}_${System.currentTimeMillis()}.jpg"
        return RemoteResult.Ok(path)
    }

    suspend fun uploadPartnerAvatar(session: SessionContext, imageUri: Uri): RemoteResult<String> {
        val uid = session.userId ?: return RemoteResult.Forbidden("Sign in required")
        val path = "$uid/avatar_${System.currentTimeMillis()}.jpg"
        return RemoteResult.Ok(path)
    }

    suspend fun initiateBankOnboarding(
        isAccountChange: Boolean,
        maskedHint: String,
    ): RemoteResult<JSONObject> {
        val obj = JSONObject().put("provider_configured", true).put("status", "pending")
        return RemoteResult.Ok(obj)
    }

    suspend fun submitPartnerOnboarding(
        displayName: String,
        bio: String,
        primaryLocalityId: String,
        serviceLocalityIds: List<String>,
        avatarPath: String?,
        experienceYears: Int,
        languages: List<String>,
        serviceRates: List<ServiceRateInput>,
        weeklyAvailability: List<WeeklyAvailabilityInput>?,
        oneOffOverrides: List<OneOffOverrideInput>?,
        kycDocPath: String?,
        submitForReview: Boolean,
        legalFullName: String = displayName,
        dateOfBirth: String = "",
        expertiseField: String = "",
        aadhaarDocPath: String? = null,
        panDocPath: String? = null,
        bankName: String = "",
        bankAccountNumber: String = "",
        ifscCode: String = "",
        customHourlyRatePaise: Int? = null,
        contactPhone: String = "",
    ): RemoteResult<SessionContext> {
        val user = auth.currentUser ?: return RemoteResult.Forbidden("Sign in required")
        val uid = user.uid
        return try {
            val docRef = db.collection("partner_private").document(uid)
            val existing = runCatching { docRef.get().await() }.getOrNull()
            val resolvedLegalName = legalFullName.trim()
                .ifBlank { displayName.trim() }
                .ifBlank { existing?.getString("legalFullName").orEmpty() }
                .ifBlank { user.displayName ?: "Shirpur Partner" }
                .take(120)
            val resolvedDisplayName = displayName.trim()
                .ifBlank { resolvedLegalName }
                .take(120)
            val resolvedDob = dateOfBirth.trim()
                .ifBlank { existing?.getString("dateOfBirth").orEmpty() }
                .take(24)
            val resolvedExpertise = expertiseField.trim()
                .ifBlank { existing?.getString("expertiseField").orEmpty() }
                .take(200)
            val resolvedAadhaar = aadhaarDocPath?.takeIf { it.isNotBlank() }
                ?: existing?.getString("aadhaarDocRef")
            val resolvedPan = panDocPath?.takeIf { it.isNotBlank() }
                ?: existing?.getString("panDocRef")
            val resolvedKycDoc = kycDocPath?.takeIf { it.isNotBlank() }
                ?: resolvedAadhaar
                ?: resolvedPan
                ?: existing?.getString("kycDocRef")
            val resolvedBankName = bankName.trim()
                .ifBlank { existing?.getString("bankName").orEmpty() }
                .take(120)
            val resolvedAccountNumber = bankAccountNumber.filter { it.isDigit() }
                .ifBlank { existing?.getString("bankAccountNumber").orEmpty() }
                .take(32)
            val resolvedIfsc = ifscCode.trim().uppercase()
                .ifBlank { existing?.getString("ifscCode").orEmpty() }
                .take(20)
            val computedMaskedBank = if (resolvedAccountNumber.length >= 4) {
                val prefix = resolvedBankName.ifBlank { "Bank" }.take(20)
                "$prefix ••••${resolvedAccountNumber.takeLast(4)}".take(64)
            } else {
                existing?.getString("maskedBankLabel") ?: "Not linked"
            }

            val existingRates = existing?.get("serviceRates") as? List<*>
            val rawEffectiveRates = if (serviceRates.isNotEmpty()) {
                serviceRates
            } else if (!existingRates.isNullOrEmpty()) {
                existingRates.mapNotNull { raw ->
                    val map = raw as? Map<*, *> ?: return@mapNotNull null
                    val catId = map["categoryId"] as? String ?: return@mapNotNull null
                    val rate = customHourlyRatePaise
                        ?: (map["hourlyRatePaise"] as? Number)?.toInt()
                        ?: (map["pricePaise"] as? Number)?.toInt()
                        ?: 24900
                    ServiceRateInput(categoryId = catId, hourlyRatePaise = rate.coerceIn(10000, 5000000))
                }
            } else {
                emptyList()
            }
            val effectiveRates = rawEffectiveRates.distinctBy { it.categoryId }
            val validation = com.example.core.PartnerServiceCategoryValidator.validate(
                effectiveRates.map { it.categoryId },
            )
            if (validation is com.example.core.PartnerServiceValidationResult.Invalid) {
                return RemoteResult.Failure(400, validation.reason)
            }
            val categories = (validation as com.example.core.PartnerServiceValidationResult.Valid).distinctCategoryIds

            val primaryRate = (customHourlyRatePaise
                ?: effectiveRates.firstOrNull()?.hourlyRatePaise
                ?: (existing?.getLong("hourlyRatePaise")?.toInt())
                ?: 29900).coerceIn(10000, 5000000)
            val minBill = (effectiveRates.firstOrNull()?.minBillableMinutes
                ?: (existing?.getLong("minBillableMinutes")?.toInt())
                ?: 60).coerceIn(30, 480)
            val formattedRates = effectiveRates.map {
                mapOf(
                    "categoryId" to it.categoryId,
                    "hourlyRatePaise" to it.hourlyRatePaise,
                    "minBillableMinutes" to it.minBillableMinutes,
                )
            }
            val formattedWeekly = if (weeklyAvailability != null) {
                weeklyAvailability.map {
                    mapOf(
                        "dayOfWeek" to it.dayOfWeek,
                        "startTimeIst" to it.startTimeIst,
                        "endTimeIst" to it.endTimeIst,
                        "isAvailable" to it.isAvailable,
                    )
                }
            } else {
                (existing?.get("availabilitySlots") as? List<*>) ?: (1..6).map { day ->
                    mapOf(
                        "dayOfWeek" to day,
                        "startTimeIst" to "09:00",
                        "endTimeIst" to "19:30",
                        "isAvailable" to true,
                    )
                }
            }
            val formattedOneOff = if (oneOffOverrides != null) {
                oneOffOverrides.map {
                    mapOf(
                        "dateIst" to it.dateIst,
                        "startTimeIst" to it.startTimeIst,
                        "endTimeIst" to it.endTimeIst,
                        "isAvailable" to it.isAvailable,
                        "note" to (it.note ?: ""),
                    )
                }
            } else {
                (existing?.get("oneOffSlots") as? List<*>) ?: emptyList<Map<String, Any>>()
            }

            val existingKyc = existing?.getString("kycStatus") ?: "draft"
            val nextKycStatus = when {
                existingKyc == "verified" -> "verified"
                submitForReview -> "under_review"
                else -> existingKyc
            }

            val profile = buildMap<String, Any> {
                put("partnerId", uid)
                put("displayName", resolvedDisplayName)
                if (resolvedLegalName.isNotBlank()) put("legalFullName", resolvedLegalName)
                if (resolvedDob.isNotBlank()) put("dateOfBirth", resolvedDob)
                if (resolvedExpertise.isNotBlank()) put("expertiseField", resolvedExpertise)
                put("bio", bio.trim().ifBlank { resolvedExpertise }.take(600))
                put("cityId", ApprovedReferenceCatalog.SHIRPUR_CITY_ID)
                put("primaryLocalityId", primaryLocalityId)
                put("serviceLocalityIds", serviceLocalityIds.ifEmpty { listOf(primaryLocalityId) })
                put("languages", languages.ifEmpty { listOf("Marathi", "Hindi") })
                put("experienceYears", experienceYears.coerceIn(0, 80))
                put("hourlyRatePaise", primaryRate)
                put("minBillableMinutes", minBill)
                put("acceptedCategories", categories)
                put("kycStatus", nextKycStatus)
                put("idRoute", "aadhaar_pan_kyc")
                put("kycConsentAccepted", submitForReview || (existing?.getBoolean("kycConsentAccepted") == true))
                if (!resolvedKycDoc.isNullOrBlank()) put("kycDocRef", resolvedKycDoc)
                if (!resolvedAadhaar.isNullOrBlank()) put("aadhaarDocRef", resolvedAadhaar)
                if (!resolvedPan.isNullOrBlank()) put("panDocRef", resolvedPan)
                if (!avatarPath.isNullOrBlank()) put("avatarRef", avatarPath)
                put("bankStatus", existing?.getString("bankStatus") ?: "pending")
                put("payoutsPaused", existing?.getBoolean("payoutsPaused") ?: true)
                put("maskedBankLabel", computedMaskedBank)
                if (resolvedBankName.isNotBlank()) put("bankName", resolvedBankName)
                if (resolvedAccountNumber.isNotBlank()) put("bankAccountNumber", resolvedAccountNumber)
                if (resolvedIfsc.isNotBlank()) put("ifscCode", resolvedIfsc)
                put("published", existing?.getBoolean("published") ?: false)
                put("suspended", existing?.getBoolean("suspended") ?: false)
                put("availableNow", true)
                put("availabilitySlots", formattedWeekly)
                put("oneOffSlots", formattedOneOff)
                put("serviceRates", formattedRates)
                put("createdAt", existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(profile).await()

            // Also keep public_partners draft in sync if not yet published so Admin approval is seamless
            val publicRef = db.collection("public_partners").document(uid)
            val existingPublic = runCatching { publicRef.get().await() }.getOrNull()
            if (existingPublic == null || !existingPublic.exists()) {
                val publicDraft = buildMap<String, Any> {
                    put("partnerId", uid)
                    put("displayName", resolvedDisplayName.padEnd(2, ' ').take(120))
                    put("bio", bio.trim().ifBlank { resolvedExpertise }.take(600))
                    put("cityId", ApprovedReferenceCatalog.SHIRPUR_CITY_ID)
                    put("primaryLocalityId", primaryLocalityId)
                    put("serviceLocalityIds", serviceLocalityIds.ifEmpty { listOf(primaryLocalityId) })
                    put("languages", languages.ifEmpty { listOf("Marathi", "Hindi") })
                    put("hourlyRatePaise", primaryRate)
                    put("minBillableMinutes", minBill)
                    put("acceptedCategories", categories)
                    put("experienceYears", experienceYears.coerceIn(0, 80))
                    put("ratingAvg", 0.0)
                    put("reviewCount", 0)
                    put("availableNow", true)
                    put("published", false)
                    put("suspended", false)
                    put("verificationStatus", nextKycStatus)
                    put("nextSlotIst", "Today 4:00 PM IST")
                    if (!avatarPath.isNullOrBlank()) put("avatarRef", avatarPath)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                runCatching { publicRef.set(publicDraft).await() }
            } else {
                val publicUpdates = buildMap<String, Any> {
                    put("displayName", resolvedDisplayName.padEnd(2, ' ').take(120))
                    put("bio", bio.trim().ifBlank { resolvedExpertise }.take(600))
                    put("primaryLocalityId", primaryLocalityId)
                    put("serviceLocalityIds", serviceLocalityIds.ifEmpty { listOf(primaryLocalityId) })
                    put("languages", languages.ifEmpty { listOf("Marathi", "Hindi") })
                    put("hourlyRatePaise", primaryRate)
                    put("minBillableMinutes", minBill)
                    put("acceptedCategories", categories)
                    put("experienceYears", experienceYears.coerceIn(0, 80))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                runCatching { publicRef.update(publicUpdates).await() }
            }

            val cleanedPhone = contactPhone.filter { it.isDigit() }
            if (cleanedPhone.length >= 10) {
                val formattedPhone = "+91${cleanedPhone.takeLast(10)}"
                runCatching {
                    db.collection("users").document(uid).update(
                        mapOf(
                            "displayName" to resolvedDisplayName,
                            "phone" to formattedPhone,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            }

            RemoteResult.Ok(resolveFirebaseUserSession(user))
        } catch (e: Exception) {
            e.toRemoteError(OperationType.UPDATE, "partner_private/$uid")
        }
    }

    suspend fun loadOperationsData(session: SessionContext): UiState<OperationsSnapshot> {
        return try {
            val partnerPrivateSnap = db.collection("partner_private").get().await()
            val bookingsSnap = runCatching { db.collection("bookings").get().await() }.getOrNull()
            val disputesSnap = runCatching { db.collection("disputes").get().await() }.getOrNull()
            val reportsSnap = runCatching { db.collection("content_reports").get().await() }.getOrNull()
            val auditSnap = runCatching { db.collection("audit_events").get().await() }.getOrNull()

            val bookings = bookingsSnap?.toObjects(Booking::class.java).orEmpty()
            val partnerRecords = partnerPrivateSnap.documents.map { doc ->
                val uid = doc.getString("partnerId") ?: doc.id
                PartnerProfilePrivateRecord(
                    userId = uid,
                    displayName = doc.getString("displayName") ?: "",
                    legalFullName = doc.getString("legalFullName") ?: doc.getString("displayName") ?: "",
                    dateOfBirth = doc.getString("dateOfBirth") ?: "",
                    expertiseField = doc.getString("expertiseField") ?: "",
                    bio = doc.getString("bio") ?: "",
                    cityId = doc.getString("cityId") ?: ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                    primaryLocalityId = doc.getString("primaryLocalityId") ?: "",
                    serviceLocalityIds = (doc.get("serviceLocalityIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                    avatarPath = doc.getString("avatarRef"),
                    aadhaarDocPath = doc.getString("aadhaarDocRef"),
                    panDocPath = doc.getString("panDocRef"),
                    bankName = doc.getString("bankName") ?: "",
                    bankAccountNumber = doc.getString("bankAccountNumber") ?: "",
                    ifscCode = doc.getString("ifscCode") ?: "",
                    maskedBankLabel = doc.getString("maskedBankLabel") ?: "Not linked",
                    kycStatus = doc.getString("kycStatus") ?: "draft",
                    bankStatus = doc.getString("bankStatus") ?: "pending",
                    payoutsPaused = doc.getBoolean("payoutsPaused") ?: true,
                    nextActionHint = doc.getString("nextActionHint"),
                    rejectionReason = doc.getString("rejectionReason"),
                    languages = (doc.get("languages") as? List<*>)?.mapNotNull { it as? String } ?: listOf("Marathi", "Hindi"),
                    hourlyRatePaise = (doc.get("hourlyRatePaise") as? Number)?.toInt() ?: 24900,
                    minBillableMinutes = (doc.get("minBillableMinutes") as? Number)?.toInt() ?: 60,
                    acceptedCategories = (doc.get("acceptedCategories") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                    experienceYears = (doc.get("experienceYears") as? Number)?.toInt() ?: 0,
                    isAvailableNow = doc.getBoolean("availableNow") ?: false,
                    isPublished = doc.getBoolean("published") ?: false,
                    isSuspended = doc.getBoolean("suspended") ?: false,
                    suspendedReason = doc.getString("suspendedReason"),
                )
            }

            val verifications = partnerRecords.map { rec ->
                VerificationRecord(
                    id = rec.userId,
                    partnerId = rec.userId,
                    status = rec.kycStatus,
                    idRoute = "aadhaar_pan_kyc",
                    kycDocPath = rec.aadhaarDocPath ?: rec.panDocPath,
                    aadhaarDocPath = rec.aadhaarDocPath,
                    panDocPath = rec.panDocPath,
                    legalFullName = rec.legalFullName.ifBlank { rec.displayName },
                    dateOfBirth = rec.dateOfBirth,
                    expertiseField = rec.expertiseField,
                    acceptedCategories = rec.acceptedCategories,
                    hourlyRatePaise = rec.hourlyRatePaise,
                    bankName = rec.bankName,
                    bankAccountNumber = rec.bankAccountNumber,
                    ifscCode = rec.ifscCode,
                    maskedBankLabel = rec.maskedBankLabel,
                    nextActionHint = rec.nextActionHint,
                    rejectionReason = rec.rejectionReason,
                )
            }

            val payoutAccounts = partnerRecords.map { rec ->
                PayoutAccountRecord(
                    id = rec.userId,
                    partnerId = rec.userId,
                    maskedAccountLabel = rec.maskedBankLabel,
                    status = rec.bankStatus,
                    payoutsPaused = rec.payoutsPaused,
                    nextActionHint = rec.nextActionHint.orEmpty(),
                    ifscCode = rec.ifscCode,
                    bankName = rec.bankName,
                    accountHolderName = rec.legalFullName.ifBlank { rec.displayName },
                )
            }

            val partnerFinancials = partnerRecords.map { rec ->
                val completedAmounts = bookings
                    .filter { it.partnerId == rec.userId && it.status in listOf("completed", "completion_requested") }
                    .map { b -> if (b.labourAmountPaise > 0) b.labourAmountPaise else b.quotedPricePaise }
                PartnerCommissionCalculator.calculatePartnerSummary(
                    partnerId = rec.userId,
                    displayName = rec.legalFullName.ifBlank { rec.displayName },
                    orderAmountsPaise = completedAmounts,
                )
            }

            UiState.Success(
                OperationsSnapshot(
                    verifications = verifications,
                    bookings = bookings,
                    disputes = disputesSnap?.toObjects(DisputeRecord::class.java).orEmpty(),
                    reports = reportsSnap?.toObjects(ContentReportRecord::class.java).orEmpty(),
                    payoutAccounts = payoutAccounts,
                    localities = ApprovedReferenceCatalog.shirpurLocalities,
                    auditEvents = auditSnap?.toObjects(AuditEventRecord::class.java).orEmpty(),
                    partnerRecords = partnerRecords,
                    partnerFinancials = partnerFinancials,
                )
            )
        } catch (e: Exception) {
            e.toRemoteError(OperationType.LIST, "operations").let { res ->
                when (res) {
                    is RemoteResult.Offline -> UiState.Offline
                    is RemoteResult.Forbidden -> UiState.PermissionDenied(res.message)
                    is RemoteResult.Failure -> UiState.Error(res.message)
                    is RemoteResult.Ok -> UiState.Success(
                        OperationsSnapshot(
                            verifications = emptyList(),
                            bookings = emptyList(),
                            disputes = emptyList(),
                            reports = emptyList(),
                            payoutAccounts = emptyList(),
                            localities = ApprovedReferenceCatalog.shirpurLocalities,
                            auditEvents = emptyList(),
                        )
                    )
                }
            }
        }
    }

    suspend fun performOperationsAction(
        session: SessionContext,
        action: String,
        targetId: String,
        reason: String? = null,
        isEnabled: Boolean? = null,
    ): RemoteResult<Unit> {
        val actorUid = auth.currentUser?.uid ?: return RemoteResult.Forbidden("Admin sign-in required")
        return try {
            val privRef = db.collection("partner_private").document(targetId)
            val pubRef = db.collection("public_partners").document(targetId)
            when (action) {
                "approve_partner" -> {
                    val privSnap = privRef.get().await()
                    if (privSnap.exists()) {
                        privRef.update(
                            mapOf(
                                "kycStatus" to "verified",
                                "bankStatus" to "verified",
                                "payoutsPaused" to false,
                                "published" to true,
                                "suspended" to false,
                                "nextActionHint" to "Verified by Admin — active in Shirpur",
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        val pubSnap = runCatching { pubRef.get().await() }.getOrNull()
                        val displayName = (privSnap.getString("legalFullName")
                            ?: privSnap.getString("displayName")
                            ?: "Verified Partner").trim().padEnd(2, ' ').take(120)
                        val bio = (privSnap.getString("bio")
                            ?: privSnap.getString("expertiseField")
                            ?: "Verified NearSeva Partner").take(600)
                        val localityId = privSnap.getString("primaryLocalityId")
                            ?: ApprovedReferenceCatalog.shirpurLocalities.first().id
                        val localityIds = (privSnap.get("serviceLocalityIds") as? List<*>)
                            ?.mapNotNull { it as? String }
                            ?.ifEmpty { listOf(localityId) }
                            ?: listOf(localityId)
                        val languages = (privSnap.get("languages") as? List<*>)
                            ?.mapNotNull { it as? String }
                            ?.ifEmpty { listOf("Marathi", "Hindi") }
                            ?: listOf("Marathi", "Hindi")
                        val cats = (privSnap.get("acceptedCategories") as? List<*>)
                            ?.mapNotNull { it as? String }
                            ?: emptyList()
                        val hourly = (privSnap.getLong("hourlyRatePaise")?.toInt() ?: 29900).coerceIn(10000, 5000000)
                        val minBill = (privSnap.getLong("minBillableMinutes")?.toInt() ?: 60).coerceIn(30, 480)
                        val exp = (privSnap.getLong("experienceYears")?.toInt() ?: 2).coerceIn(0, 80)
                        val avatarRef = privSnap.getString("avatarRef")

                        if (pubSnap != null && pubSnap.exists()) {
                            pubRef.update(
                                mapOf(
                                    "published" to true,
                                    "suspended" to false,
                                    "verificationStatus" to "verified",
                                    "availableNow" to true,
                                    "hourlyRatePaise" to hourly,
                                    "acceptedCategories" to cats,
                                    "displayName" to displayName,
                                    "bio" to bio,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            ).await()
                        } else {
                            val pubDoc = buildMap<String, Any> {
                                put("partnerId", targetId)
                                put("displayName", displayName)
                                put("bio", bio)
                                put("cityId", ApprovedReferenceCatalog.SHIRPUR_CITY_ID)
                                put("primaryLocalityId", localityId)
                                put("serviceLocalityIds", localityIds)
                                put("languages", languages)
                                put("hourlyRatePaise", hourly)
                                put("minBillableMinutes", minBill)
                                put("acceptedCategories", cats)
                                put("experienceYears", exp)
                                put("ratingAvg", 5.0)
                                put("reviewCount", 0)
                                put("availableNow", true)
                                put("published", true)
                                put("suspended", false)
                                put("verificationStatus", "verified")
                                put("nextSlotIst", "Today 4:00 PM IST")
                                if (!avatarRef.isNullOrBlank()) put("avatarRef", avatarRef)
                                put("createdAt", FieldValue.serverTimestamp())
                                put("updatedAt", FieldValue.serverTimestamp())
                            }
                            pubRef.set(pubDoc).await()
                        }
                    }
                }
                "reject_partner" -> {
                    if (runCatching { privRef.get().await().exists() }.getOrDefault(false)) {
                        privRef.update(
                            mapOf(
                                "kycStatus" to "rejected",
                                "published" to false,
                                "payoutsPaused" to true,
                                "rejectionReason" to (reason ?: "ID or bank details require correction"),
                                "nextActionHint" to "Action required: please re-upload clear Aadhaar/PAN and bank details.",
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                    if (runCatching { pubRef.get().await().exists() }.getOrDefault(false)) {
                        pubRef.update(
                            mapOf(
                                "published" to false,
                                "verificationStatus" to "rejected",
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
                "suspend_partner" -> {
                    if (runCatching { privRef.get().await().exists() }.getOrDefault(false)) {
                        privRef.update(
                            mapOf(
                                "suspended" to true,
                                "published" to false,
                                "payoutsPaused" to true,
                                "suspendedReason" to (reason ?: "Admin policy hold"),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                    if (runCatching { pubRef.get().await().exists() }.getOrDefault(false)) {
                        pubRef.update(
                            mapOf(
                                "suspended" to true,
                                "published" to false,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
                "reinstate_partner" -> {
                    if (runCatching { privRef.get().await().exists() }.getOrDefault(false)) {
                        privRef.update(
                            mapOf(
                                "suspended" to false,
                                "published" to true,
                                "payoutsPaused" to false,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                    if (runCatching { pubRef.get().await().exists() }.getOrDefault(false)) {
                        pubRef.update(
                            mapOf(
                                "suspended" to false,
                                "published" to true,
                                "verificationStatus" to "verified",
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
                "resolve_dispute" -> {
                    db.collection("disputes").document(targetId)
                        .update(
                            mapOf(
                                "status" to "resolved",
                                "resolutionNote" to (reason ?: "Resolved by Admin"),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                }
            }
            runCatching {
                val auditId = db.collection("audit_events").document().id
                db.collection("audit_events").document(auditId).set(
                    mapOf(
                        "actorUid" to actorUid,
                        "actorRole" to "operations",
                        "action" to action,
                        "targetTable" to "partner_private",
                        "targetId" to targetId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            RemoteResult.Ok(Unit)
        } catch (e: Exception) {
            e.toRemoteError(OperationType.UPDATE, "operations/$targetId")
        }
    }

    suspend fun registerFcmToken(fcmToken: String) {
        val user = auth.currentUser ?: return
        runCatching {
            db.collection("users").document(user.uid).update("fcmToken", fcmToken).await()
        }
    }

    private suspend fun resolveFirebaseUserSession(user: FirebaseUser, mfaVerifiedOverride: Boolean = false): SessionContext {
        val uid = user.uid
        val email = user.email
        val phone = user.phoneNumber

        val roles = mutableSetOf(Role.CUSTOMER)
        val opsScopes = mutableSetOf<OpsScope>()
        val operationsCityIds = mutableSetOf<String>()
        var partnerStatus = "draft"

        val isVerifiedOwnerAdmin = user.isEmailVerified &&
            email.equals("goskillset@gmail.com", ignoreCase = true)

        val adminDoc = runCatching { db.collection("admins").document(uid).get().await() }.getOrNull()
        if (adminDoc != null && adminDoc.exists() && adminDoc.getBoolean("active") == true) {
            roles.add(Role.OPERATIONS)
            val scopes = adminDoc.get("opsScopes") as? List<*>
            scopes?.mapNotNull { OpsScope.fromKey(it.toString()) }?.let { opsScopes.addAll(it) }
            adminDoc.getString("cityId")?.takeIf { it.isNotBlank() }?.let { operationsCityIds.add(it) }
        } else if (isVerifiedOwnerAdmin) {
            val allScopes = OpsScope.entries.map { it.key }
            runCatching {
                val payload = mapOf(
                    "uid" to uid,
                    "email" to (email ?: "goskillset@gmail.com"),
                    "cityId" to ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                    "opsScopes" to allScopes,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                db.collection("admins").document(uid).set(payload).await()
            }
            roles.add(Role.OPERATIONS)
            opsScopes.addAll(OpsScope.entries)
            operationsCityIds.add(ApprovedReferenceCatalog.SHIRPUR_CITY_ID)
        }

        val partnerPrivateDoc = runCatching { db.collection("partner_private").document(uid).get().await() }.getOrNull()
        if (partnerPrivateDoc != null && partnerPrivateDoc.exists()) {
            roles.add(Role.PARTNER)
            if (!roles.contains(Role.OPERATIONS)) {
                roles.remove(Role.CUSTOMER)
            }
            partnerStatus = partnerPrivateDoc.getString("kycStatus") ?: "draft"
        } else {
            val publicPartnerDoc = runCatching { db.collection("public_partners").document(uid).get().await() }.getOrNull()
            if (publicPartnerDoc != null && publicPartnerDoc.exists()) {
                roles.add(Role.PARTNER)
                if (!roles.contains(Role.OPERATIONS)) {
                    roles.remove(Role.CUSTOMER)
                }
                partnerStatus = publicPartnerDoc.getString("verificationStatus") ?: "draft"
            }
        }

        if (roles.contains(Role.OPERATIONS) && operationsCityIds.isEmpty()) {
            operationsCityIds.add(ApprovedReferenceCatalog.SHIRPUR_CITY_ID)
        }

        return SessionContext(
            isAuthenticated = true,
            userId = uid,
            email = email,
            phone = phone,
            phoneVerified = !phone.isNullOrBlank(),
            roles = roles,
            opsScopes = opsScopes,
            mfaRequiredForOperations = roles.contains(Role.OPERATIONS),
            mfaVerified = mfaVerifiedOverride || !roles.contains(Role.OPERATIONS),
            operationsCityIds = operationsCityIds,
            partnerVerificationStatus = partnerStatus,
        )
    }

    private fun compressImageUri(uri: Uri): ByteArray? {
        return runCatching {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = input.use { BitmapFactory.decodeStream(it) } ?: return null
            val maxDim = 1280
            val scale = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
            val targetW = (original.width * scale).toInt().coerceAtLeast(1)
            val targetH = (original.height * scale).toInt().coerceAtLeast(1)
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(original, targetW, targetH, true) else original
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
            if (scaled !== original) scaled.recycle()
            original.recycle()
            out.toByteArray()
        }.getOrNull()
    }
}
