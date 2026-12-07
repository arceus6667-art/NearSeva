package com.example

import com.example.core.BookingStateMachine
import com.example.core.CheckoutCalculator
import com.example.core.JobOtpChallenge
import com.example.core.JobOtpEngine
import com.example.core.OtpValidationOutcome
import com.example.core.PricingRuleSnapshot
import com.example.core.Role
import com.example.core.ShirpurServiceability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingLifecycleTest {

    @Test
    fun `slot overlap detection blocks double booking and expired slots do not block`() {
        val partnerId = "partner-1"
        val start = 1_700_000_000_000L
        val end = start + 60 * 60 * 1000L

        assertTrue(
            BookingStateMachine.hasSlotOverlap(
                existingPartnerId = partnerId,
                existingStartUtcMillis = start,
                existingEndUtcMillis = end,
                existingStatus = "accepted",
                candidatePartnerId = partnerId,
                candidateStartUtcMillis = start + 15 * 60 * 1000L,
                candidateEndUtcMillis = end + 15 * 60 * 1000L,
            ),
        )

        // Expired or cancelled slots must allow new requests
        assertFalse(
            BookingStateMachine.hasSlotOverlap(
                existingPartnerId = partnerId,
                existingStartUtcMillis = start,
                existingEndUtcMillis = end,
                existingStatus = "expired",
                candidatePartnerId = partnerId,
                candidateStartUtcMillis = start,
                candidateEndUtcMillis = end,
            ),
        )
    }

    @Test
    fun `job start otp rejects wrong partner wrong status wrong code lockout replay and resend`() {
        val secret = "test-hmac-secret-shirpur"
        val otp = "482910"
        val now = 1_700_000_000_000L
        val challenge = JobOtpChallenge(
            bookingId = "bk-1",
            customerId = "cust-1",
            partnerId = "partner-a",
            otpHmacSha256 = JobOtpEngine.hmacSha256(secret, "bk-1", "partner-a", "job_start", otp),
            expiresAtMillis = now + 10 * 60 * 1000L,
        )

        // Wrong partner cannot verify
        val (_, wrongPartner) = JobOtpEngine.verify(challenge, "partner-b", "arrived", otp, secret, now + 1000)
        assertEquals(OtpValidationOutcome.Rejected("wrong_partner"), wrongPartner)

        // Must mark arrived first
        val (_, notArrived) = JobOtpEngine.verify(challenge, "partner-a", "en_route", otp, secret, now + 1000)
        assertEquals(OtpValidationOutcome.Rejected("must_mark_arrived_first"), notArrived)

        // Expired OTP rejected
        val (_, expired) = JobOtpEngine.verify(challenge, "partner-a", "arrived", otp, secret, now + 11 * 60 * 1000L)
        assertEquals(OtpValidationOutcome.Rejected("otp_expired"), expired)

        // 5 wrong attempts invalidate challenge
        var c = challenge
        repeat(5) {
            val (next, res) = JobOtpEngine.verify(c, "partner-a", "arrived", "000000", secret, now + 1000)
            c = next
            assertEquals(OtpValidationOutcome.Rejected("invalid_otp"), res)
        }
        assertTrue(c.invalidated)
        val (_, afterLockout) = JobOtpEngine.verify(c, "partner-a", "arrived", otp, secret, now + 2000)
        assertEquals(OtpValidationOutcome.Rejected("otp_invalidated_by_resend"), afterLockout)

        // Valid verification consumes OTP and prevents replay
        val (consumed, ok) = JobOtpEngine.verify(challenge, "partner-a", "arrived", otp, secret, now + 5000)
        assertEquals(OtpValidationOutcome.Verified, ok)
        val (_, replay) = JobOtpEngine.verify(consumed, "partner-a", "arrived", otp, secret, now + 6000)
        assertEquals(OtpValidationOutcome.Rejected("otp_already_used"), replay)
    }

    @Test
    fun `delayed address release and role transition constraints enforce workflow security`() {
        assertFalse(BookingStateMachine.isAddressReleasedToPartner("requested"))
        assertTrue(BookingStateMachine.isAddressReleasedToPartner("accepted"))
        assertTrue(BookingStateMachine.shouldStopLocationSharing("arrived"))
        assertFalse(BookingStateMachine.shouldStopLocationSharing("en_route"))

        // Partner cannot jump accepted -> in_progress without verified OTP or mark completed
        assertFalse(BookingStateMachine.canRoleTransition("arrived", "in_progress", Role.PARTNER, otpVerified = false))
        assertTrue(BookingStateMachine.canRoleTransition("arrived", "in_progress", Role.PARTNER, otpVerified = true))
        assertFalse(BookingStateMachine.canRoleTransition("completion_requested", "completed", Role.PARTNER))
        assertTrue(BookingStateMachine.canRoleTransition("completion_requested", "completed", Role.CUSTOMER))
    }

    @Test
    fun `quote calculation revision and cancellation fees compute exact paise`() {
        val breakdown = CheckoutCalculator.calculate(
            hourlyRatePaise = 24900,
            requestedMinutes = 30,
            minBillableMinutes = 60, // enforced minimum billable duration
            isUrgent = true,
            rule = PricingRuleSnapshot(),
        )
        assertEquals(60, breakdown.billedMinutes)
        assertEquals(24900, breakdown.labourPaise)
        assertEquals(2900, breakdown.platformFeePaise)
        assertEquals(4900, breakdown.urgencyFeePaise)
        // Taxable = 24900 + 2900 + 4900 = 32700; 18% GST = 5886; total = 38586
        assertEquals(5886, breakdown.taxPaise)
        assertEquals(38586, breakdown.totalPaise)
        // 8% of 24900 = 1992 commission -> net 22908
        assertEquals(1992, breakdown.partnerCommissionPaise)
        assertEquals(22908, breakdown.expectedPartnerNetPaise)

        // Revised quote increments quote version & adds labour + materials + GST
        val rev = CheckoutCalculator.calculateRevision(
            currentTotalPaise = breakdown.totalPaise,
            currentQuoteVersion = 1,
            lockedHourlyRatePaise = 24900,
            addedMinutes = 30,
            materialsPaise = 10000,
        )
        assertEquals(2, rev.nextQuoteVersion)
        assertEquals(12450, rev.addedLabourPaise)
        assertTrue(rev.newTotalPaise > breakdown.totalPaise)

        // Cancellation fees
        assertEquals(0, CheckoutCalculator.cancellationFeePaise("requested", isCustomer = true))
        assertEquals(4900, CheckoutCalculator.cancellationFeePaise("accepted", isCustomer = true))
        assertEquals(0, CheckoutCalculator.cancellationFeePaise("accepted", isCustomer = false))
    }

    @Test
    fun `shirpur serviceability detects 425405 and rejects outside cities`() {
        val ok = ShirpurServiceability.checkManualInput("Karvand Naka 425405")
        assertTrue(ok.isServiceable)

        val outside = ShirpurServiceability.checkManualInput("Pune 411001")
        assertFalse(outside.isServiceable)
        assertTrue(outside.message.contains("Shirpur", ignoreCase = true))

        val coordsInside = ShirpurServiceability.checkCoordinates(21.35, 74.88)
        assertTrue(coordsInside.isServiceable)
        val coordsOutside = ShirpurServiceability.checkCoordinates(19.07, 72.87)
        assertFalse(coordsOutside.isServiceable)

        val tokenA = JobOtpEngine.generateBookingToken()
        val tokenB = JobOtpEngine.generateBookingToken()
        assertTrue(tokenA.startsWith("NS-"))
        assertNotEquals(tokenA, tokenB)
    }

    @Test
    fun `partner commission policy calculates 5 percent admin only plus 20 app base and 1000 owner slab above 15000`() {
        val singleOrder = com.example.core.PartnerCommissionCalculator.calculatePerOrder(orderAmountPaise = 100_000) // ₹1,000
        assertEquals(5_000, singleOrder.adminFivePercentPaise) // ₹50 (5% Admin)
        assertEquals(2_000, singleOrder.ownerFixedPaise)       // ₹20 (App base)
        assertEquals(0, singleOrder.adminFixedPaise)           // ₹0 (Admin gets only 5%)
        assertEquals(7_000, singleOrder.totalDeductionPaise)   // ₹70 total
        assertEquals(93_000, singleOrder.partnerNetPaise)      // ₹930 net

        // At exactly ₹15,000 (1,500,000 paise), threshold commission is NOT triggered (strictly > ₹15,000)
        val atThreshold = com.example.core.PartnerCommissionCalculator.calculatePartnerSummary(
            partnerId = "partner-1",
            displayName = "Ramesh",
            orderAmountsPaise = listOf(1_000_000, 500_000), // ₹10,000 + ₹5,000 = ₹15,000
        )
        assertFalse(atThreshold.thresholdBonusTriggered)
        assertEquals(0, atThreshold.ownerThresholdCommissionPaise)
        assertEquals(75_000, atThreshold.totalAdminSharePaise) // ₹750 (5% only)
        assertEquals(4_000, atThreshold.totalOwnerSharePaise)  // ₹40 (2*₹20 base)

        // Above ₹15,000 (e.g. ₹16,000), ₹1,000 Owner slab commission triggers
        val aboveThreshold = com.example.core.PartnerCommissionCalculator.calculatePartnerSummary(
            partnerId = "partner-1",
            displayName = "Ramesh",
            orderAmountsPaise = listOf(1_000_000, 600_000), // ₹16,000
        )
        assertTrue(aboveThreshold.thresholdBonusTriggered)
        assertEquals(100_000, aboveThreshold.ownerThresholdCommissionPaise) // ₹1,000
        assertEquals(80_000, aboveThreshold.totalAdminSharePaise)           // ₹800 (5% only)
        assertEquals(4_000 + 100_000, aboveThreshold.totalOwnerSharePaise)  // ₹40 + ₹1,000 = ₹1,040
        assertEquals(1_600_000 - (80_000 + 104_000), aboveThreshold.partnerNetEarningsPaise)
    }

    @Test
    fun `customer catalog starts with electrician plumber carpenter and includes tv cable repair`() {
        val cats = com.example.data.model.ApprovedReferenceCatalog.publishedCategories
        assertTrue(cats.size >= 7)
        assertEquals(listOf("Electrician", "Plumber", "Carpenter"), cats.take(3).map { it.nameEn })

        val expandedNames = cats.drop(3).map { it.nameEn }.toSet()
        assertTrue(expandedNames.contains("AC & Appliance Repair"))
        assertTrue(expandedNames.contains("CCTV Installation & Repair"))
        assertTrue(expandedNames.contains("Smart Home Setup"))
        assertTrue(expandedNames.contains("TV & Cable Repair"))

        val tvCat = cats.first { it.slug == "tv-cable-repair" }
        val partners = com.example.data.model.DemoPreviewCatalog.samplePartners
        assertTrue(partners.all { it.acceptedCategories.distinct().size <= 3 })
        assertTrue(partners.any { tvCat.id in it.acceptedCategories })
    }

    @Test
    fun `partner service category validator enforces max 3 distinct services`() {
        val cats = com.example.data.model.ApprovedReferenceCatalog.publishedCategories
        val empty = com.example.core.PartnerServiceCategoryValidator.validate(emptyList())
        assertTrue(empty is com.example.core.PartnerServiceValidationResult.Invalid)

        val threeUnique = com.example.core.PartnerServiceCategoryValidator.validate(cats.take(3).map { it.id })
        assertTrue(threeUnique is com.example.core.PartnerServiceValidationResult.Valid)
        assertEquals(3, (threeUnique as com.example.core.PartnerServiceValidationResult.Valid).distinctCategoryIds.size)

        // Duplicates are deduplicated before enforcing limit
        val dupWithinLimit = com.example.core.PartnerServiceCategoryValidator.validate(
            listOf(cats[0].id, cats[1].id, cats[0].id, cats[2].id),
        )
        assertTrue(dupWithinLimit is com.example.core.PartnerServiceValidationResult.Valid)

        // 4 distinct categories must be rejected
        val fourDistinct = com.example.core.PartnerServiceCategoryValidator.validate(cats.take(4).map { it.id })
        assertTrue(fourDistinct is com.example.core.PartnerServiceValidationResult.Invalid)
    }
}
