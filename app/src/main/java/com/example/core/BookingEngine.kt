package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class ServiceabilityResult(
    val isServiceable: Boolean,
    val matchedLocalityId: String?,
    val message: String,
)

object ShirpurServiceability {
    private val knownAreas = mapOf(
        "karvand" to "22222222-2222-4222-8222-222222222001",
        "nimzari" to "22222222-2222-4222-8222-222222222002",
        "main road" to "22222222-2222-4222-8222-222222222003",
        "market yard" to "22222222-2222-4222-8222-222222222003",
        "shivaji" to "22222222-2222-4222-8222-222222222004",
        "patel" to "22222222-2222-4222-8222-222222222005",
        "varvade" to "22222222-2222-4222-8222-222222222006",
        "shirpur" to "22222222-2222-4222-8222-222222222001",
        "425405" to "22222222-2222-4222-8222-222222222001",
    )

    fun checkManualInput(query: String): ServiceabilityResult {
        val norm = query.trim().lowercase()
        if (norm.isBlank()) {
            return ServiceabilityResult(false, null, "Enter a Shirpur locality or pincode 425405.")
        }
        val match = knownAreas.entries.firstOrNull { norm.contains(it.key) }
        return if (match != null) {
            ServiceabilityResult(true, match.value, "Serviceable in Shirpur (425405), Dhule district.")
        } else {
            ServiceabilityResult(
                false,
                null,
                "Outside Shirpur coverage. NearSeva currently serves Shirpur (425405) only.",
            )
        }
    }

    fun checkCoordinates(lat: Double, lng: Double): ServiceabilityResult {
        val insideShirpur = lat in 21.25..21.45 && lng in 74.75..75.05
        return if (insideShirpur) {
            ServiceabilityResult(true, "22222222-2222-4222-8222-222222222001", "Shirpur area detected (425405).")
        } else {
            ServiceabilityResult(
                false,
                null,
                "Current approximate location is outside Shirpur coverage (425405).",
            )
        }
    }
}

data class PricingRuleSnapshot(
    val version: Int = 1,
    val commissionBps: Int = 800, // 8% launch default
    val platformFeePaise: Int = 2900,
    val urgencyFeePaise: Int = 4900,
    val taxBps: Int = 1800,
    val urgencyEnabled: Boolean = true,
    val premiumListingsEnabled: Boolean = false,
    val subscriptionPlansEnabled: Boolean = false,
    val liveCheckoutEnabled: Boolean = false,
)

data class CheckoutBreakdown(
    val hourlyRatePaise: Int,
    val billedMinutes: Int,
    val labourPaise: Int,
    val platformFeePaise: Int,
    val urgencyFeePaise: Int,
    val taxPaise: Int,
    val totalPaise: Int,
    val partnerCommissionPaise: Int,
    val expectedPartnerNetPaise: Int,
    val quoteVersion: Int = 1,
    val ruleSnapshot: PricingRuleSnapshot = PricingRuleSnapshot(),
)

data class QuoteRevisionCalculation(
    val addedMinutes: Int,
    val addedLabourPaise: Int,
    val materialsPaise: Int,
    val taxDeltaPaise: Int,
    val newTotalPaise: Int,
    val nextQuoteVersion: Int,
)

object CheckoutCalculator {
    fun calculate(
        hourlyRatePaise: Int,
        requestedMinutes: Int,
        minBillableMinutes: Int,
        isUrgent: Boolean,
        rule: PricingRuleSnapshot = PricingRuleSnapshot(),
    ): CheckoutBreakdown {
        val billed = maxOf(requestedMinutes, minBillableMinutes.coerceAtLeast(30))
        val labour = roundHalfUp((hourlyRatePaise.toLong() * billed) / 60.0)
        val urgency = if (isUrgent && rule.urgencyEnabled) rule.urgencyFeePaise else 0
        val taxable = labour + rule.platformFeePaise + urgency
        val tax = roundHalfUp((taxable.toLong() * rule.taxBps) / 10_000.0)
        val total = taxable + tax
        val commission = roundHalfUp((labour.toLong() * rule.commissionBps) / 10_000.0)
        val partnerNet = (labour - commission).coerceAtLeast(0)
        return CheckoutBreakdown(
            hourlyRatePaise = hourlyRatePaise,
            billedMinutes = billed,
            labourPaise = labour,
            platformFeePaise = rule.platformFeePaise,
            urgencyFeePaise = urgency,
            taxPaise = tax,
            totalPaise = total,
            partnerCommissionPaise = commission,
            expectedPartnerNetPaise = partnerNet,
            ruleSnapshot = rule,
        )
    }

    fun calculateRevision(
        currentTotalPaise: Int,
        currentQuoteVersion: Int,
        lockedHourlyRatePaise: Int,
        addedMinutes: Int,
        materialsPaise: Int,
        rule: PricingRuleSnapshot = PricingRuleSnapshot(),
    ): QuoteRevisionCalculation {
        val safeMins = addedMinutes.coerceAtLeast(0)
        val safeMats = materialsPaise.coerceAtLeast(0)
        val addedLabour = roundHalfUp((lockedHourlyRatePaise.toLong() * safeMins) / 60.0)
        val taxDelta = roundHalfUp(((addedLabour + safeMats).toLong() * rule.taxBps) / 10_000.0)
        return QuoteRevisionCalculation(
            addedMinutes = safeMins,
            addedLabourPaise = addedLabour,
            materialsPaise = safeMats,
            taxDeltaPaise = taxDelta,
            newTotalPaise = currentTotalPaise + addedLabour + safeMats + taxDelta,
            nextQuoteVersion = currentQuoteVersion + 1,
        )
    }

    fun calculatePartialRefundNetPayout(
        grossLabourAndExtrasPaise: Int,
        refundAmountPaise: Int,
        commissionBps: Int = 800,
    ): Pair<Int, Int> {
        val netGross = (grossLabourAndExtrasPaise - refundAmountPaise).coerceAtLeast(0)
        val adjustedCommission = roundHalfUp((netGross.toLong() * commissionBps) / 10_000.0)
        val netPayout = (netGross - adjustedCommission).coerceAtLeast(0)
        return adjustedCommission to netPayout
    }

    fun cancellationFeePaise(status: String, isCustomer: Boolean): Int {
        if (!isCustomer) return 0
        return when (status) {
            "accepted", "en_route", "arrived" -> 4900
            else -> 0
        }
    }

    private fun roundHalfUp(value: Double): Int =
        BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP).toInt()
}

object BookingStateMachine {
    private val allowedTransitions = mapOf(
        "requested" to setOf("accepted", "declined", "expired", "cancelled"),
        "accepted" to setOf("en_route", "cancelled"),
        "en_route" to setOf("arrived", "cancelled"),
        "arrived" to setOf("in_progress", "cancelled"),
        "in_progress" to setOf("completion_requested", "disputed"),
        "completion_requested" to setOf("completed", "disputed"),
        "completed" to setOf("disputed"),
    )

    private val activeSlotStatuses = setOf(
        "requested", "accepted", "en_route", "arrived", "in_progress", "completion_requested",
    )

    fun hasSlotOverlap(
        existingPartnerId: String,
        existingStartUtcMillis: Long,
        existingEndUtcMillis: Long,
        existingStatus: String,
        candidatePartnerId: String,
        candidateStartUtcMillis: Long,
        candidateEndUtcMillis: Long,
    ): Boolean {
        if (existingPartnerId != candidatePartnerId) return false
        if (existingStatus !in activeSlotStatuses) return false
        return candidateStartUtcMillis < existingEndUtcMillis && candidateEndUtcMillis > existingStartUtcMillis
    }

    fun isAddressReleasedToPartner(status: String): Boolean = status in setOf(
        "accepted", "en_route", "arrived", "in_progress", "completion_requested", "completed", "disputed",
    )

    fun shouldStopLocationSharing(status: String): Boolean = status !in setOf("en_route")

    fun isRequestExpired(
        status: String,
        acceptanceDeadlineUtcMillis: Long?,
        nowMillis: Long,
    ): Boolean {
        if (status == "expired") return true
        return status == "requested" && acceptanceDeadlineUtcMillis != null && nowMillis >= acceptanceDeadlineUtcMillis
    }

    fun calculatePartnerFeePreview(
        grossLabourPaise: Int,
        commissionBps: Int = 800,
    ): Triple<Int, Int, Int> {
        val safeGross = grossLabourPaise.coerceAtLeast(0)
        val fee = BigDecimal.valueOf((safeGross.toLong() * commissionBps) / 10_000.0)
            .setScale(0, RoundingMode.HALF_UP)
            .toInt()
        val net = (safeGross - fee).coerceAtLeast(0)
        return Triple(safeGross, fee, net)
    }

    fun canRoleTransition(
        fromStatus: String,
        toStatus: String,
        actorRole: Role,
        otpVerified: Boolean = false,
    ): Boolean {
        if (allowedTransitions[fromStatus]?.contains(toStatus) != true) return false
        return when (toStatus) {
            "accepted", "declined", "en_route", "arrived", "completion_requested" -> actorRole == Role.PARTNER
            "in_progress" -> actorRole == Role.PARTNER && otpVerified
            "completed" -> actorRole == Role.CUSTOMER
            "cancelled", "disputed" -> actorRole == Role.CUSTOMER || actorRole == Role.PARTNER
            "expired" -> actorRole == Role.OPERATIONS
            else -> false
        }
    }
}

enum class PartnerVerificationState(val key: String) {
    DRAFT("draft"),
    PENDING("pending"),
    UNDER_REVIEW("under_review"),
    ACTION_REQUIRED("action_required"),
    VERIFIED("verified"),
    REJECTED("rejected"),
    ;

    companion object {
        fun fromKey(raw: String?): PartnerVerificationState = when (raw?.trim()?.lowercase()) {
            "verified", "approved" -> VERIFIED
            "pending" -> PENDING
            "under_review", "submitted" -> UNDER_REVIEW
            "action_required" -> ACTION_REQUIRED
            "rejected" -> REJECTED
            else -> DRAFT
        }

        fun nextActionDescription(state: PartnerVerificationState, isBank: Boolean = false): String = when (state) {
            DRAFT -> if (isBank) {
                "Complete hosted bank verification to receive payouts."
            } else {
                "Review KYC consent, choose your ID route, and upload your document."
            }
            PENDING -> if (isBank) {
                "Hosted bank check is pending. You can finish profile, rates, and availability meanwhile."
            } else {
                "Identity check pending. You may continue editing your profile and IST schedule."
            }
            UNDER_REVIEW -> if (isBank) {
                "Bank beneficiary name mismatch or exception is under NearSeva Finance review. Payouts stay paused."
            } else {
                "Submitted for Shirpur Operations review. You may refine rates and availability while waiting."
            }
            ACTION_REQUIRED -> if (isBank) {
                "Bank verification failed or changed. Re-link your bank account via hosted checkout to resume payouts."
            } else {
                "Action required: upload a clear Govt ID matching your profile display name."
            }
            VERIFIED -> if (isBank) "Payout bank account verified and active." else "Identity verified."
            REJECTED -> if (isBank) {
                "Bank account rejected. Link an active bank account in your own legal name."
            } else {
                "Identity rejected. Review feedback, upload valid Govt ID, or contact Shirpur Support."
            }
        }
    }
}

data class PartnerPublishGateResult(
    val canPublish: Boolean,
    val showVerifiedBadge: Boolean,
    val blockingReasons: List<String>,
)

object PartnerPublishGate {
    fun evaluate(
        phoneVerified: Boolean,
        identityStatus: PartnerVerificationState,
        bankStatus: PartnerVerificationState,
        opsApproved: Boolean,
        hasActiveService: Boolean,
        hasActiveSlot: Boolean,
        isSuspended: Boolean,
    ): PartnerPublishGateResult {
        val blockers = buildList {
            if (isSuspended) add("Account suspended by Operations")
            if (!phoneVerified) add("Verified mobile number required")
            if (identityStatus != PartnerVerificationState.VERIFIED) add("Identity verification not verified")
            if (bankStatus != PartnerVerificationState.VERIFIED) add("Payout bank account not verified")
            if (!opsApproved) add("Operations review approval pending")
            if (!hasActiveService) add("At least one active service & ₹/hr rate required")
            if (!hasActiveSlot) add("At least one active availability slot required")
        }
        val publishable = blockers.isEmpty()
        val verifiedBadge = opsApproved && !isSuspended && identityStatus == PartnerVerificationState.VERIFIED
        return PartnerPublishGateResult(
            canPublish = publishable,
            showVerifiedBadge = verifiedBadge,
            blockingReasons = blockers,
        )
    }
}

sealed class KycSubmissionDecision {
    data class Accepted(
        val idRoute: String,
        val opaqueProviderRef: String,
        val outcomeState: PartnerVerificationState,
    ) : KycSubmissionDecision()

    data class Rejected(val code: String, val reason: String) : KycSubmissionDecision()
}

object KycVerificationEngine {
    fun submitKycCheck(
        idRoute: String,
        consentAccepted: Boolean,
        aadhaarEnabled: Boolean = false,
        rawAadhaarNumberOrOtpPresent: Boolean = false,
        docPath: String?,
        opaqueProviderRef: String = "kyc_req_pending",
    ): KycSubmissionDecision {
        if (!consentAccepted) {
            return KycSubmissionDecision.Rejected(
                code = "consent_required",
                reason = "Explicit consent in your selected language is required before verification.",
            )
        }
        if (rawAadhaarNumberOrOtpPresent) {
            return KycSubmissionDecision.Rejected(
                code = "aadhaar_raw_data_prohibited",
                reason = "NearSeva never collects or stores Aadhaar numbers, OTPs, biometrics, or raw Aadhaar files.",
            )
        }
        if (idRoute == "aadhaar_voluntary" && !aadhaarEnabled) {
            return KycSubmissionDecision.Rejected(
                code = "aadhaar_uidai_approval_required",
                reason = "Voluntary Aadhaar verification is disabled until UIDAI AUA/KUA approval is completed.",
            )
        }
        if (idRoute == "alt_govt_id" && docPath.isNullOrBlank()) {
            return KycSubmissionDecision.Rejected(
                code = "doc_required",
                reason = "Upload a clear photo of an approved Government ID (Driving Licence, Voter ID, or Passport).",
            )
        }
        return KycSubmissionDecision.Accepted(
            idRoute = idRoute,
            opaqueProviderRef = opaqueProviderRef,
            outcomeState = PartnerVerificationState.UNDER_REVIEW,
        )
    }
}

data class BankAccountState(
    val maskedAccountLabel: String = "Not linked",
    val beneficiaryMatchStatus: String = "pending",
    val status: PartnerVerificationState = PartnerVerificationState.PENDING,
    val payoutsPaused: Boolean = true,
    val lastEventTimestampUtcMillis: Long = 0L,
    val processedEventIds: Set<String> = emptySet(),
    val routedToFinanceReview: Boolean = false,
)

object PayoutBankEngine {
    fun verifyCallbackSignature(secret: String, rawBody: String, providedSignature: String): Boolean {
        if (secret.isBlank() || providedSignature.isBlank()) return false
        val expected = PaymentLedgerEngine.signPayload(secret, rawBody)
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            providedSignature.toByteArray(Charsets.UTF_8),
        )
    }

    fun initiateAccountChange(
        current: BankAccountState,
        newMaskedHint: String,
        eventTimestampUtcMillis: Long,
    ): BankAccountState {
        return current.copy(
            maskedAccountLabel = newMaskedHint.ifBlank { "Pending Reverification" },
            beneficiaryMatchStatus = "pending",
            status = PartnerVerificationState.PENDING,
            payoutsPaused = true,
            routedToFinanceReview = false,
            lastEventTimestampUtcMillis = maxOf(current.lastEventTimestampUtcMillis, eventTimestampUtcMillis),
        )
    }

    fun applyBankCallback(
        current: BankAccountState,
        eventId: String,
        eventType: String,
        eventTimestampUtcMillis: Long,
        maskedLabel: String?,
        signatureValid: Boolean,
    ): Pair<BankAccountState, Boolean> {
        if (!signatureValid) return current to false
        if (current.processedEventIds.contains(eventId)) return current to true
        if (eventTimestampUtcMillis < current.lastEventTimestampUtcMillis) {
            return current.copy(processedEventIds = current.processedEventIds + eventId) to true
        }
        val updated = when (eventType) {
            "bank.verified" -> current.copy(
                maskedAccountLabel = maskedLabel ?: current.maskedAccountLabel,
                beneficiaryMatchStatus = "matched",
                status = PartnerVerificationState.VERIFIED,
                payoutsPaused = false,
                routedToFinanceReview = false,
            )
            "bank.name_mismatch" -> current.copy(
                maskedAccountLabel = maskedLabel ?: current.maskedAccountLabel,
                beneficiaryMatchStatus = "name_mismatch",
                status = PartnerVerificationState.UNDER_REVIEW,
                payoutsPaused = true,
                routedToFinanceReview = true,
            )
            "bank.failed" -> current.copy(
                maskedAccountLabel = maskedLabel ?: current.maskedAccountLabel,
                beneficiaryMatchStatus = "failed",
                status = PartnerVerificationState.ACTION_REQUIRED,
                payoutsPaused = true,
                routedToFinanceReview = true,
            )
            "bank.account_changed" -> current.copy(
                maskedAccountLabel = maskedLabel ?: "Pending Reverification",
                beneficiaryMatchStatus = "pending",
                status = PartnerVerificationState.PENDING,
                payoutsPaused = true,
                routedToFinanceReview = false,
            )
            "bank.rejected" -> current.copy(
                maskedAccountLabel = maskedLabel ?: current.maskedAccountLabel,
                beneficiaryMatchStatus = "failed",
                status = PartnerVerificationState.REJECTED,
                payoutsPaused = true,
                routedToFinanceReview = true,
            )
            else -> current
        }
        return updated.copy(
            lastEventTimestampUtcMillis = eventTimestampUtcMillis,
            processedEventIds = current.processedEventIds + eventId,
        ) to true
    }
}

data class JobOtpChallenge(
    val bookingId: String,
    val customerId: String,
    val partnerId: String,
    val purpose: String = "job_start",
    val otpHmacSha256: String,
    val expiresAtMillis: Long,
    val attemptCount: Int = 0,
    val maxAttempts: Int = 5,
    val consumed: Boolean = false,
    val invalidated: Boolean = false,
)

sealed class OtpValidationOutcome {
    data object Verified : OtpValidationOutcome()
    data class Rejected(val code: String) : OtpValidationOutcome()
}

object JobOtpEngine {
    private val rng = SecureRandom()

    fun generateSixDigitCode(): String = (rng.nextInt(1_000_000)).toString().padStart(6, '0')

    fun generateBookingToken(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val sb = StringBuilder("NS-")
        repeat(8) { idx ->
            if (idx == 4) sb.append('-')
            sb.append(alphabet[rng.nextInt(alphabet.length)])
        }
        return sb.toString()
    }

    fun hmacSha256(secret: String, bookingId: String, partnerId: String, purpose: String, otp: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val digest = mac.doFinal("$bookingId:$partnerId:$purpose:$otp".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verify(
        challenge: JobOtpChallenge,
        callerPartnerId: String,
        bookingStatus: String,
        submittedOtp: String,
        serverSecret: String,
        nowMillis: Long,
    ): Pair<JobOtpChallenge, OtpValidationOutcome> {
        if (challenge.partnerId != callerPartnerId) {
            return challenge to OtpValidationOutcome.Rejected("wrong_partner")
        }
        if (bookingStatus != "arrived") {
            return challenge to OtpValidationOutcome.Rejected("must_mark_arrived_first")
        }
        if (challenge.invalidated) {
            return challenge to OtpValidationOutcome.Rejected("otp_invalidated_by_resend")
        }
        if (challenge.consumed) {
            return challenge to OtpValidationOutcome.Rejected("otp_already_used")
        }
        if (nowMillis >= challenge.expiresAtMillis) {
            return challenge to OtpValidationOutcome.Rejected("otp_expired")
        }
        if (challenge.attemptCount >= challenge.maxAttempts) {
            return challenge.copy(invalidated = true) to OtpValidationOutcome.Rejected("otp_attempts_exceeded")
        }
        val expected = hmacSha256(serverSecret, challenge.bookingId, challenge.partnerId, challenge.purpose, submittedOtp.trim())
        val matches = MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            challenge.otpHmacSha256.toByteArray(Charsets.UTF_8),
        )
        return if (matches) {
            challenge.copy(consumed = true) to OtpValidationOutcome.Verified
        } else {
            val nextAttempts = challenge.attemptCount + 1
            challenge.copy(
                attemptCount = nextAttempts,
                invalidated = nextAttempts >= challenge.maxAttempts,
            ) to OtpValidationOutcome.Rejected("invalid_otp")
        }
    }
}

data class PaymentOrderState(
    val orderId: String,
    val bookingId: String,
    val status: String, // pending, authorized, paid, failed, partially_refunded, refunded
    val settlementVerified: Boolean = false,
    val processedEventIds: Set<String> = emptySet(),
    val ledgerKeys: Set<String> = emptySet(),
)

object PaymentLedgerEngine {
    fun signPayload(secret: String, rawBody: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(rawBody.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    fun verifyWebhookSignature(secret: String, rawBody: String, providedSignature: String): Boolean {
        val expected = signPayload(secret, rawBody)
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            providedSignature.toByteArray(Charsets.UTF_8),
        )
    }

    fun applyWebhookEvent(
        order: PaymentOrderState,
        eventId: String,
        eventType: String,
        signatureValid: Boolean,
    ): Pair<PaymentOrderState, Boolean> {
        if (!signatureValid) return order to false
        if (order.processedEventIds.contains(eventId)) return order to true // idempotent duplicate

        // Out-of-order protection: do not regress refunded/paid back to authorized/pending
        val nextStatus = when (eventType) {
            "payment.authorized" -> if (order.status in setOf("paid", "partially_refunded", "refunded")) order.status else "authorized"
            "payment.captured" -> if (order.status in setOf("partially_refunded", "refunded")) order.status else "paid"
            "payment.failed" -> if (order.status == "paid") "paid" else "failed"
            "refund.processed" -> "refunded"
            else -> order.status
        }

        val updatedKeys = order.ledgerKeys.toMutableSet()
        if (eventType == "payment.captured") {
            updatedKeys.add("cap_${order.orderId}")
            updatedKeys.add("comm_${order.orderId}")
        }
        return order.copy(
            status = nextStatus,
            settlementVerified = nextStatus == "paid" || order.settlementVerified,
            processedEventIds = order.processedEventIds + eventId,
            ledgerKeys = updatedKeys,
        ) to true
    }
}

object ModerationAndComplianceEngine {
    fun canSubmitReview(
        bookingStatus: String,
        bookingCustomerId: String,
        callerId: String,
        alreadyReviewed: Boolean,
        acceptedContentRules: Boolean,
        rating: Int,
    ): Pair<Boolean, String?> {
        if (bookingCustomerId != callerId) return false to "Only the booking customer can review."
        if (bookingStatus != "completed") return false to "Reviews are allowed only after booking completion."
        if (alreadyReviewed) return false to "Only one verified review is allowed per booking."
        if (!acceptedContentRules) return false to "You must accept NearSeva content rules."
        if (rating !in 1..5) return false to "Rating must be between 1 and 5."
        return true to null
    }

    fun canDeleteAccount(hasActiveBookings: Boolean, hasPendingPayouts: Boolean): Pair<Boolean, String?> {
        return when {
            hasActiveBookings -> false to "Complete or cancel active bookings before deleting your account."
            hasPendingPayouts -> false to "Pending payouts/settlements must complete before account deletion."
            else -> true to null
        }
    }

    fun doesBlockCancelActiveBooking(bookingStatus: String): Boolean {
        // Active bookings are shielded from silent cancellation by a block.
        return false
    }

    fun redactSensitiveFieldsForSupport(rawText: String): String {
        return rawText
            .replace(Regex("\\b\\d{12}\\b"), "[REDACTED-ID]")
            .replace(Regex("\\b\\d{6}\\b"), "[REDACTED-OTP]")
    }
}
