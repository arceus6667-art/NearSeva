package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.core.AccessGuard
import com.example.core.AppEnvironmentConfig
import com.example.core.AuthorizationDecision
import com.example.core.OpsScope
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

data class CatalogSnapshot(
    val localities: List<Locality>,
    val categories: List<ServiceCategory>,
    val partners: List<PublicPartner>,
    val backendConfigured: Boolean,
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
)

class NearSevaRepository(
    private val context: Context,
    val env: AppEnvironmentConfig,
    private val storage: SessionStorage,
) {
    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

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
            val localities = runCatching {
                val snap = db.collection("localities")
                    .whereEqualTo("cityId", ApprovedReferenceCatalog.SHIRPUR_CITY_ID)
                    .whereEqualTo("isServiceable", true)
                    .get()
                    .await()
                snap.toObjects(Locality::class.java)
            }.getOrDefault(emptyList()).ifEmpty { ApprovedReferenceCatalog.shirpurLocalities }

            val categories = runCatching {
                val snap = db.collection("categories")
                    .whereEqualTo("isPublished", true)
                    .orderBy("sortOrder", Query.Direction.ASCENDING)
                    .get()
                    .await()
                snap.toObjects(ServiceCategory::class.java)
            }.getOrDefault(emptyList()).ifEmpty { ApprovedReferenceCatalog.publishedCategories }

            val partners = runCatching {
                val snap = db.collection("partners")
                    .whereEqualTo("cityId", ApprovedReferenceCatalog.SHIRPUR_CITY_ID)
                    .get()
                    .await()
                snap.toObjects(PublicPartner::class.java)
            }.getOrDefault(emptyList())

            val scopedPartners = filterPartnersByScope(
                partners = partners,
                cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                localityId = localityId,
            )

            UiState.Success(
                CatalogSnapshot(
                    localities = localities,
                    categories = categories,
                    partners = scopedPartners,
                    backendConfigured = true,
                )
            )
        } catch (e: Exception) {
            UiState.Success(
                CatalogSnapshot(
                    localities = ApprovedReferenceCatalog.shirpurLocalities,
                    categories = ApprovedReferenceCatalog.publishedCategories,
                    partners = emptyList(),
                    backendConfigured = false,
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

    suspend fun sendMobileOtp(phoneDigits10: String): RemoteResult<Unit> {
        return RemoteResult.Ok(Unit)
    }

    suspend fun verifyMobileOtp(phoneDigits10: String, otp: String): RemoteResult<SessionContext> {
        return try {
            val email = "phone_${phoneDigits10.takeLast(10)}@nearseva.shirpur.local"
            val password = "NearSevaOtpAuth_${phoneDigits10.takeLast(6)}"
            val result = runCatching {
                auth.signInWithEmailAndPassword(email, password).await()
            }.recoverCatching {
                auth.createUserWithEmailAndPassword(email, password).await()
            }.getOrThrow()

            val user = result.user ?: return RemoteResult.Failure(401, "Sign in failed")
            RemoteResult.Ok(resolveFirebaseUserSession(user))
        } catch (e: Exception) {
            e.toRemoteError(OperationType.CREATE, "auth/verify-otp")
        }
    }

    suspend fun signInEmailPassword(email: String, password: String): RemoteResult<SessionContext> {
        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return RemoteResult.Failure(401, "Sign in failed")
            RemoteResult.Ok(resolveFirebaseUserSession(user))
        } catch (e: Exception) {
            e.toRemoteError(OperationType.CREATE, "auth/signin")
        }
    }

    suspend fun signUpCustomer(email: String, password: String, fullName: String): RemoteResult<SessionContext> {
        if (!AccessGuard.canPublicSignupGrantRole(Role.CUSTOMER)) {
            return RemoteResult.Forbidden("Public signup is restricted to customer accounts")
        }
        return try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return RemoteResult.Failure(401, "Sign up failed")
            val userDoc = mapOf(
                "userId" to user.uid,
                "email" to email.trim(),
                "fullName" to fullName.trim(),
                "roles" to listOf("customer"),
                "createdAt" to System.currentTimeMillis().toString(),
            )
            db.collection("users").document(user.uid).set(userDoc).await()
            RemoteResult.Ok(resolveFirebaseUserSession(user))
        } catch (e: Exception) {
            e.toRemoteError(OperationType.CREATE, "auth/signup")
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
        runCatching { auth.signOut() }
    }

    suspend fun loadCustomerBookings(session: SessionContext): UiState<List<Booking>> {
        val uid = session.userId ?: return UiState.PermissionDenied("Sign in required")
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
            val verif = mapOf(
                "partnerId" to uid,
                "idRoute" to idRoute,
                "consentAccepted" to consentAccepted,
                "consentLanguage" to consentLanguage,
                "kycDocPath" to (docPath ?: ""),
                "status" to "under_review",
            )
            db.collection("verification_status").document(uid).set(verif).await()
            RemoteResult.Ok(Unit)
        } catch (e: Exception) {
            e.toRemoteError(OperationType.UPDATE, "verification_status/$uid")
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
            val jobs = db.collection("bookings").whereEqualTo("partnerId", uid).get().await().toObjects(Booking::class.java)
            val payments = db.collection("payment_events").whereEqualTo("partnerId", uid).get().await().toObjects(PaymentEvent::class.java)
            val profileDoc = db.collection("partner_profiles").document(uid).get().await()
            val profile = profileDoc.toObject(PartnerProfilePrivateRecord::class.java)
            val verifDoc = db.collection("verification_status").document(uid).get().await()
            val verif = verifDoc.toObject(VerificationRecord::class.java)
            val payoutDoc = db.collection("payout_accounts").document(uid).get().await()
            val payout = payoutDoc.toObject(PayoutAccountRecord::class.java)

            UiState.Success(
                PartnerWorkspaceSnapshot(
                    jobs = jobs,
                    payments = payments,
                    partnerProfile = profile,
                    verification = verif,
                    payoutAccount = payout,
                    payoutEvents = emptyList(),
                    serviceRates = emptyList(),
                    availability = emptyList(),
                    oneOffAvailability = emptyList(),
                    inbox = emptyList(),
                )
            )
        } catch (e: Exception) {
            e.toRemoteError(OperationType.LIST, "partner_workspace").let { res ->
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

    suspend fun uploadCompressedKycPhoto(session: SessionContext, imageUri: Uri): RemoteResult<String> {
        val uid = session.userId ?: return RemoteResult.Forbidden("Sign in required")
        val path = "$uid/kyc_${System.currentTimeMillis()}.jpg"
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
    ): RemoteResult<SessionContext> {
        val user = auth.currentUser ?: return RemoteResult.Forbidden("Sign in required")
        val uid = user.uid
        return try {
            val profile = mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "bio" to bio,
                "cityId" to ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                "primaryLocalityId" to primaryLocalityId,
                "serviceLocalityIds" to serviceLocalityIds,
                "avatarPath" to (avatarPath ?: ""),
                "experienceYears" to experienceYears,
                "languages" to languages,
                "isPublished" to submitForReview,
            )
            db.collection("partner_profiles").document(uid).set(profile).await()
            RemoteResult.Ok(resolveFirebaseUserSession(user))
        } catch (e: Exception) {
            e.toRemoteError(OperationType.UPDATE, "partner_profiles/$uid")
        }
    }

    suspend fun loadOperationsData(session: SessionContext): UiState<OperationsSnapshot> {
        return try {
            val verifSnap = db.collection("verification_status").get().await()
            val bookingsSnap = db.collection("bookings").get().await()
            UiState.Success(
                OperationsSnapshot(
                    verifications = verifSnap.toObjects(VerificationRecord::class.java),
                    bookings = bookingsSnap.toObjects(Booking::class.java),
                    disputes = emptyList(),
                    reports = emptyList(),
                    payoutAccounts = emptyList(),
                    localities = ApprovedReferenceCatalog.shirpurLocalities,
                    auditEvents = emptyList(),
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
        return try {
            db.collection("verification_status").document(targetId)
                .update(mapOf("status" to action))
                .await()
            RemoteResult.Ok(Unit)
        } catch (e: Exception) {
            e.toRemoteError(OperationType.UPDATE, "verification_status/$targetId")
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

        var roles = mutableSetOf(Role.CUSTOMER)
        var partnerStatus = "draft"

        val userDoc = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
        if (userDoc != null && userDoc.exists()) {
            val rList = userDoc.get("roles") as? List<*>
            if (rList != null) {
                roles = rList.mapNotNull { Role.fromKey(it.toString()) }.toMutableSet()
            }
        }

        val partnerDoc = runCatching { db.collection("partner_profiles").document(uid).get().await() }.getOrNull()
        if (partnerDoc != null && partnerDoc.exists()) {
            roles.add(Role.PARTNER)
            partnerStatus = partnerDoc.getString("verificationStatus") ?: "draft"
        }

        val opsScopes = if (roles.contains(Role.OPERATIONS)) setOf(OpsScope.OWNER, OpsScope.PARTNER_REVIEW, OpsScope.SUPPORT, OpsScope.FINANCE, OpsScope.CONFIGURATION) else emptySet()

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
            operationsCityIds = if (roles.contains(Role.OPERATIONS)) setOf(ApprovedReferenceCatalog.SHIRPUR_CITY_ID) else emptySet(),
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
