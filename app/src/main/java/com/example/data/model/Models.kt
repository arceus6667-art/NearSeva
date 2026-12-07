package com.example.data.model

import androidx.annotation.Keep
import com.example.core.AppLanguage
import com.example.core.LocalizationManager
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class City(
    val id: String = "",
    val slug: String = "",
    val nameEn: String = "",
    val nameMr: String = "",
    val nameHi: String = "",
    val district: String = "",
    val state: String = "",
    val timezone: String = "Asia/Kolkata",
    val isActive: Boolean = false,
) {
    fun label(language: AppLanguage): String = LocalizationManager.localizedText(language, nameEn, nameMr, nameHi)
}

@Keep
@IgnoreExtraProperties
data class Locality(
    val id: String = "",
    val cityId: String = "",
    val slug: String = "",
    val nameEn: String = "",
    val nameMr: String = "",
    val nameHi: String = "",
    val pincode: String = "",
    val isServiceable: Boolean = true,
) {
    fun label(language: AppLanguage): String = LocalizationManager.localizedText(language, nameEn, nameMr, nameHi)
}

@Keep
@IgnoreExtraProperties
data class ServiceCategory(
    val id: String = "",
    val slug: String = "",
    val nameEn: String = "",
    val nameMr: String = "",
    val nameHi: String = "",
    val iconKey: String = "build",
    val basePricePaise: Int = 19900,
    val sortOrder: Int = 0,
    val isPublished: Boolean = true,
    val isNonMedicalDisclaimer: Boolean = false,
    val serviceGroup: String = "repairs",
    val estimatedDurationMinutes: Int = 60,
    val warrantyDays: Int = 30,
    val includedItems: List<String> = listOf("Professional service", "Inspection", "Basic cleanup"),
    val excludedItems: List<String> = listOf("Spare parts (if replaced)", "Heavy structural repair"),
) {
    fun label(language: AppLanguage): String = LocalizationManager.localizedText(language, nameEn, nameMr, nameHi)
}

@Keep
@IgnoreExtraProperties
data class PublicPartner(
    val partnerId: String = "",
    val displayName: String = "",
    val bio: String = "",
    val cityId: String = "",
    val primaryLocalityId: String = "",
    val serviceLocalityIds: List<String> = emptyList(),
    val ratingAvg: Double = 0.0,
    val reviewCount: Int = 0,
    val isAvailableNow: Boolean = false,
    val avatarPath: String? = null,
    val languages: List<String> = listOf("Marathi", "Hindi"),
    val hourlyRatePaise: Int = 24900,
    val minBillableMinutes: Int = 60,
    val acceptedCategories: List<String> = emptyList(),
    val experienceYears: Int = 0,
    val verificationStatus: String = "approved",
    val nextSlotIst: String = "Today 4:00 PM IST",
    val approxDistanceKm: Double? = null,
    val gstinNumber: String = "",
    val panNumber: String = "",
    val policeVerificationStatus: String = "verified",
    val insuranceCoverPaise: Int = 10000000, // 1 Lakh INR insurance
    val completedJobsCount: Int = 0,
    val responseRatePercent: Int = 98,
)

@Keep
@IgnoreExtraProperties
data class Booking(
    val id: String = "",
    val bookingCode: String = "",
    val bookingToken: String? = null,
    val customerId: String = "",
    val partnerId: String = "",
    val cityId: String = "",
    val localityId: String = "",
    val categoryId: String = "",
    val serviceAddress: String = "",
    val scheduledStartUtc: String = "",
    val scheduledEndUtc: String = "",
    val status: String = "requested",
    val isUrgent: Boolean = false,
    val durationMinutes: Int = 60,
    val acceptedRatePaise: Int = 0,
    val labourAmountPaise: Int = 0,
    val platformFeePaise: Int = 0,
    val urgencyFeePaise: Int = 0,
    val taxAmountPaise: Int = 0,
    val cancellationFeePaise: Int = 0,
    val quotedPricePaise: Int = 0,
    val quoteVersion: Int = 1,
    val acceptanceDeadlineUtc: String? = null,
    val enRouteSharingActive: Boolean = false,
    val enRouteLat: Double? = null,
    val enRouteLng: Double? = null,
    val enRouteUpdatedAtUtc: String? = null,
    val notes: String? = null,
    val otpCodeHash: String? = null,
    val otpExpiresAtUtc: String? = null,
    val otpAttemptCount: Int = 0,
    val createdAt: String = "",
    val materialCostPaise: Int = 0,
    val discountPaise: Int = 0,
    val cancellationReason: String? = null,
    val customerPhone: String = "",
    val partnerPhone: String = "",
) {
    val displayToken: String get() = bookingToken ?: bookingCode
}

@Keep
@IgnoreExtraProperties
data class BookingEvent(
    val id: String = "",
    val bookingId: String = "",
    val actorRole: String = "customer",
    val fromStatus: String? = null,
    val toStatus: String = "",
    val note: String? = null,
    val createdAt: String = "",
)

@Keep
@IgnoreExtraProperties
data class PaymentEvent(
    val id: String = "",
    val bookingId: String = "",
    val amountPaise: Int = 0,
    val currency: String = "INR",
    val method: String = "pay_after_service",
    val status: String = "pending",
    val createdAt: String = "",
)

@Keep
@IgnoreExtraProperties
data class QuoteRevisionRecord(
    val id: String = "",
    val bookingId: String = "",
    val quoteVersion: Int = 2,
    val addedMinutes: Int = 0,
    val addedLabourPaise: Int = 0,
    val materialsPaise: Int = 0,
    val materialsDescription: String = "",
    val newTotalPaise: Int = 0,
    val status: String = "pending_customer_approval",
)

@Keep
@IgnoreExtraProperties
data class VerificationRecord(
    val id: String = "",
    val partnerId: String = "",
    val status: String = "draft",
    val idRoute: String = "alt_govt_id",
    val kycDocPath: String? = null,
    val aadhaarDocPath: String? = null,
    val panDocPath: String? = null,
    val legalFullName: String = "",
    val dateOfBirth: String = "",
    val expertiseField: String = "",
    val acceptedCategories: List<String> = emptyList(),
    val hourlyRatePaise: Int = 24900,
    val bankName: String = "",
    val bankAccountNumber: String = "",
    val ifscCode: String = "",
    val maskedBankLabel: String = "Not linked",
    val opaqueProviderRef: String? = null,
    val nextActionHint: String? = null,
    val rejectionReason: String? = null,
    val updatedAt: String = "",
)

@Keep
@IgnoreExtraProperties
data class PayoutAccountRecord(
    val id: String = "",
    val partnerId: String = "",
    val maskedAccountLabel: String = "Not linked",
    val status: String = "pending",
    val payoutsPaused: Boolean = true,
    val nextActionHint: String = "",
    val ifscCode: String = "",
    val bankName: String = "",
    val accountHolderName: String = "",
    val branchName: String = "",
)

@Keep
@IgnoreExtraProperties
data class AppNotificationRecord(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "system",
    val referenceId: String? = null,
    val isRead: Boolean = false,
    val createdAt: String = "",
)

@Keep
@IgnoreExtraProperties
data class DisputeRecord(
    val id: String = "",
    val bookingId: String = "",
    val cityId: String = "",
    val reason: String = "",
    val description: String = "",
    val status: String = "open",
    val resolutionNote: String? = null,
    val createdAt: String = "",
)

@Keep
@IgnoreExtraProperties
data class ContentReportRecord(
    val id: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "open",
)

@Keep
@IgnoreExtraProperties
data class AuditEventRecord(
    val id: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetTable: String = "",
    val targetId: String? = null,
    val createdAt: String = "",
)

@Keep
@IgnoreExtraProperties
data class PartnerAvailabilitySlot(
    val id: String = "",
    val partnerId: String = "",
    val dayOfWeek: Int = 1,
    val startTimeIst: String = "09:00",
    val endTimeIst: String = "19:00",
    val isAvailable: Boolean = true,
)

@Keep
@IgnoreExtraProperties
data class OneOffAvailabilityRecord(
    val id: String = "",
    val partnerId: String = "",
    val dateIst: String = "",
    val startTimeIst: String = "09:00",
    val endTimeIst: String = "19:00",
    val isAvailable: Boolean = true,
    val note: String? = null,
)

@Keep
@IgnoreExtraProperties
data class PartnerServiceRateRecord(
    val id: String = "",
    val partnerId: String = "",
    val categoryId: String = "",
    val localityId: String = "",
    val pricePaise: Int = 24900,
    val durationMinutes: Int = 60,
    val isActive: Boolean = true,
)

@Keep
@IgnoreExtraProperties
data class PartnerProfilePrivateRecord(
    val userId: String = "",
    val displayName: String = "",
    val legalFullName: String = "",
    val dateOfBirth: String = "",
    val expertiseField: String = "",
    val bio: String = "",
    val cityId: String = "",
    val primaryLocalityId: String = "",
    val serviceLocalityIds: List<String> = emptyList(),
    val avatarPath: String? = null,
    val aadhaarDocPath: String? = null,
    val panDocPath: String? = null,
    val bankName: String = "",
    val bankAccountNumber: String = "",
    val ifscCode: String = "",
    val maskedBankLabel: String = "Not linked",
    val kycStatus: String = "draft",
    val bankStatus: String = "pending",
    val payoutsPaused: Boolean = true,
    val nextActionHint: String? = null,
    val rejectionReason: String? = null,
    val languages: List<String> = listOf("Marathi", "Hindi"),
    val hourlyRatePaise: Int = 24900,
    val minBillableMinutes: Int = 60,
    val acceptedCategories: List<String> = emptyList(),
    val experienceYears: Int = 0,
    val isAvailableNow: Boolean = false,
    val isPublished: Boolean = false,
    val isSuspended: Boolean = false,
    val suspendedReason: String? = null,
    val gstinNumber: String = "",
    val panNumber: String = "",
    val policeVerificationStatus: String = "verified",
    val insuranceCoverPaise: Int = 10000000,
    val completedJobsCount: Int = 0,
    val responseRatePercent: Int = 98,
)

@Keep
@IgnoreExtraProperties
data class PayoutEventRecord(
    val id: String = "",
    val partnerId: String = "",
    val bookingId: String? = null,
    val eventType: String = "",
    val amountPaise: Int = 0,
    val maskedDestination: String? = null,
    val providerRef: String? = null,
    val detail: String? = null,
    val createdAt: String = "",
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data object Offline : UiState<Nothing>
    data class PermissionDenied(val reason: String) : UiState<Nothing>
    data class Error(val message: String) : UiState<Nothing>
}

object ApprovedReferenceCatalog {
    const val SHIRPUR_CITY_ID = "11111111-1111-4111-8111-111111111001"

    val shirpurCity = City(
        id = SHIRPUR_CITY_ID,
        slug = "shirpur",
        nameEn = "Shirpur",
        nameMr = "शिरपूर",
        nameHi = "शिरपुर",
        district = "Dhule",
        state = "Maharashtra",
        timezone = "Asia/Kolkata",
        isActive = true,
    )

    val shirpurLocalities = listOf(
        Locality("22222222-2222-4222-8222-222222222001", SHIRPUR_CITY_ID, "karvand-naka", "Karvand Naka", "करवंद नाका", "करवंद नाका", "425405", true),
        Locality("22222222-2222-4222-8222-222222222002", SHIRPUR_CITY_ID, "nimzari-naka", "Nimzari Naka", "निमझरी नाका", "निमझरी नाका", "425405", true),
        Locality("22222222-2222-4222-8222-222222222003", SHIRPUR_CITY_ID, "main-road-market", "Main Road & Market Yard", "मेन रोड आणि मार्केट यार्ड", "मेन रोड और मार्केट यार्ड", "425405", true),
        Locality("22222222-2222-4222-8222-222222222004", SHIRPUR_CITY_ID, "shivaji-nagar", "Shivaji Nagar", "शिवाजी नगर", "शिवाजी नगर", "425405", true),
        Locality("22222222-2222-4222-8222-222222222005", SHIRPUR_CITY_ID, "patel-nagar", "Patel Nagar", "पटेल नगर", "पटेल नगर", "425405", true),
        Locality("22222222-2222-4222-8222-222222222006", SHIRPUR_CITY_ID, "varvade-road", "Varvade Road", "वरवाडे रोड", "वरवाडे रोड", "425405", true),
    )

    val publishedCategories = listOf(
        ServiceCategory("33333333-3333-4333-8333-333333333001", "electrical", "Electrician", "इलेक्ट्रिशियन", "इलेक्ट्रीशियन", "bolt", 19900, 1, true, false, "repairs", 60, 30, listOf("Wiring inspection", "Switch repair", "Light installation"), listOf("Heavy industrial panels")),
        ServiceCategory("33333333-3333-4333-8333-333333333002", "plumbing", "Plumber", "प्लंबर", "प्लंबर", "plumbing", 24900, 2, true, false, "repairs", 60, 30, listOf("Leak fixing", "Tap installation", "Drain cleaning"), listOf("Major underground laying")),
        ServiceCategory("33333333-3333-4333-8333-333333333005", "carpentry", "Carpenter", "सुतारकाम", "बढ़ईगीरी", "carpenter", 29900, 3, true, false, "repairs", 90, 30, listOf("Furniture assembly", "Door latch repair", "Hinges fixing"), listOf("Custom heavy woodwork manufacturing")),
        ServiceCategory("33333333-3333-4333-8333-333333333003", "ac-appliance", "AC & Appliance Repair", "एसी आणि उपकरणे दुरुस्ती", "एसी और उपकरण मरम्मत", "ac_unit", 39900, 4, true, false, "appliances", 90, 45, listOf("Gas check", "Filter wash", "Cooling test"), listOf("Compressor winding rewinding")),
        ServiceCategory("33333333-3333-4333-8333-333333333013", "cctv-smart-home", "CCTV Installation & Repair", "सीसीटीव्ही इन्स्टॉलेशन्स", "सीसीटीवी और स्मार्ट होम", "security", 44900, 5, true, false, "appliances", 120, 90, listOf("Camera mounting", "DVR config", "App setup"), listOf("Fiber optic cabling")),
        ServiceCategory("33333333-3333-4333-8333-333333333014", "smart-home", "Smart Home Setup", "स्मार्ट होम सेटअप", "स्मार्ट होम सेटअप", "home", 49900, 6, true, false, "appliances", 90, 30, listOf("Hub config", "Smart switch", "Voice assistant"), listOf("Structured wiring")),
        ServiceCategory("33333333-3333-4333-8333-333333333015", "tv-cable-repair", "TV & Cable Repair", "टीव्ही व केबल रिपेअर", "टीवी और केबल रिपेयर", "tv", 29900, 7, true, false, "appliances", 60, 30, listOf("Screen tune", "Dish alignment", "Set-top box fix"), listOf("Panel replacement")),
        ServiceCategory("33333333-3333-4333-8333-333333333006", "ro-purifier", "RO & Water Purifier", "आरओ आणि वॉटर प्युरिफायर", "आरओ और वाटर प्यूरीफायर", "water_drop", 34900, 8, true, false, "appliances", 60, 30, listOf("TDS check", "Filter flushing", "Sanitization"), listOf("Membrane replacement cost")),
        ServiceCategory("33333333-3333-4333-8333-333333333007", "home-cleaning", "Full Home Cleaning", "संपूर्ण घर स्वच्छता", "पूर्ण होम क्लीनिंग", "cleaning_services", 79900, 9, true, false, "cleaning", 180, 15, listOf("Floor scrubbing", "Dusting", "Bathroom deep clean"), listOf("Wall painting restoration")),
        ServiceCategory("33333333-3333-4333-8333-333333333008", "bathroom-kitchen", "Bathroom & Kitchen", "बाथरूम व किचन स्वच्छता", "बाथरूम और किचन", "cleaning_services", 49900, 10, true, false, "cleaning", 120, 15, listOf("Tiles cleaning", "Sink sanitizing", "Chimney outer wipe"), listOf("Civil plumbing remodeling")),
        ServiceCategory("33333333-3333-4333-8333-333333333010", "pest-control", "Pest Control", "कीटक नियंत्रण", "पेस्ट कंट्रोल", "pest_control", 69900, 11, true, false, "cleaning", 90, 60, listOf("Herbal spray", "Gel baiting", "Cockroach treatment"), listOf("Structural termite destruction")),
        ServiceCategory("33333333-3333-4333-8333-333333333011", "painting", "Home Painting", "घर रंगकाम", "होम पेंटिंग", "format_paint", 59900, 12, true, false, "repairs", 240, 90, listOf("Surface sanding", "Primer coat", "Wall painting"), listOf("Waterproofing structural leaks")),
        ServiceCategory("33333333-3333-4333-8333-333333333009", "beauty-wellness", "Salon & Wellness", "सलून व वेलनेस", "सैलून और वेलनेस", "spa", 49900, 13, true, isNonMedicalDisclaimer = true, serviceGroup = "salon", 60, 10, listOf("Haircut", "Facial", "Grooming"), listOf("Medical dermatology procedures")),
        ServiceCategory("33333333-3333-4333-8333-333333333012", "salon-grooming", "Men's Grooming", "पुरुषांचे ग्रूमिंग", "मेन्स ग्रूमिंग", "content_cut", 29900, 14, true, false, "salon", 45, 10, listOf("Beard styling", "Hair styling", "Head massage"), listOf("Hair transplant")),
    )
}

object DemoPreviewCatalog {
    const val DEMO_CUSTOMER_UID = "demo_customer_aarav_shirpur"
    const val DEMO_CUSTOMER_NAME = "Aarav Patil (Demo User)"

    val demoCustomerSession = com.example.core.SessionContext(
        isAuthenticated = true,
        userId = DEMO_CUSTOMER_UID,
        email = "aarav.patil@nearseva.demo",
        phone = "+91 98230 11223",
        phoneVerified = true,
        roles = setOf(com.example.core.Role.CUSTOMER),
        isDemoPreview = true,
    )

    val samplePartners = listOf(
        PublicPartner(
            partnerId = "demo_partner_rajesh",
            displayName = "Rajesh Mahajan",
            bio = "Certified Electrician & AC technician serving Karvand Naka and nearby Shirpur colonies with genuine spares.",
            cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
            primaryLocalityId = "22222222-2222-4222-8222-222222222001", // Karvand Naka
            serviceLocalityIds = listOf(
                "22222222-2222-4222-8222-222222222001",
                "22222222-2222-4222-8222-222222222002",
                "22222222-2222-4222-8222-222222222003",
                "22222222-2222-4222-8222-222222222004",
            ),
            ratingAvg = 4.9,
            reviewCount = 142,
            isAvailableNow = true,
            languages = listOf("Marathi", "Hindi", "English"),
            hourlyRatePaise = 24900,
            minBillableMinutes = 60,
            acceptedCategories = listOf(
                "33333333-3333-4333-8333-333333333001", // electrical
                "33333333-3333-4333-8333-333333333003", // ac-appliance
                "33333333-3333-4333-8333-333333333013", // cctv-smart-home
            ),
            experienceYears = 8,
            verificationStatus = "verified",
            nextSlotIst = "Today 4:30 PM IST",
            approxDistanceKm = 0.6,
            completedJobsCount = 215,
            responseRatePercent = 99,
        ),
        PublicPartner(
            partnerId = "demo_partner_suresh",
            displayName = "Suresh Patil",
            bio = "Master Plumber & RO Water Purifier specialist. Fast leak fixes, motor wiring, and TDS servicing.",
            cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
            primaryLocalityId = "22222222-2222-4222-8222-222222222002", // Nimzari Naka
            serviceLocalityIds = listOf(
                "22222222-2222-4222-8222-222222222001",
                "22222222-2222-4222-8222-222222222002",
                "22222222-2222-4222-8222-222222222003",
                "22222222-2222-4222-8222-222222222005",
            ),
            ratingAvg = 4.8,
            reviewCount = 96,
            isAvailableNow = true,
            languages = listOf("Marathi", "Hindi"),
            hourlyRatePaise = 24900,
            minBillableMinutes = 60,
            acceptedCategories = listOf(
                "33333333-3333-4333-8333-333333333002", // plumbing
                "33333333-3333-4333-8333-333333333006", // ro-purifier
            ),
            experienceYears = 6,
            verificationStatus = "verified",
            nextSlotIst = "Today 5:15 PM IST",
            approxDistanceKm = 1.1,
            completedJobsCount = 148,
            responseRatePercent = 97,
        ),
        PublicPartner(
            partnerId = "demo_partner_mahesh",
            displayName = "Mahesh Sutar",
            bio = "Experienced carpenter for wardrobe hinges, modular kitchen fittings, door locks, and custom wood repairs.",
            cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
            primaryLocalityId = "22222222-2222-4222-8222-222222222003", // Main Road & Market Yard
            serviceLocalityIds = ApprovedReferenceCatalog.shirpurLocalities.map { it.id },
            ratingAvg = 4.7,
            reviewCount = 74,
            isAvailableNow = false,
            languages = listOf("Marathi", "Hindi"),
            hourlyRatePaise = 29900,
            minBillableMinutes = 60,
            acceptedCategories = listOf(
                "33333333-3333-4333-8333-333333333005", // carpentry
                "33333333-3333-4333-8333-333333333011", // painting
            ),
            experienceYears = 9,
            verificationStatus = "verified",
            nextSlotIst = "Tomorrow 10:00 AM IST",
            approxDistanceKm = 1.4,
            completedJobsCount = 112,
            responseRatePercent = 96,
        ),
        PublicPartner(
            partnerId = "demo_partner_priya",
            displayName = "Priya Deshmukh",
            bio = "Home Salon, Wellness & Deep Kitchen/Bathroom sanitization team serving families across Shirpur.",
            cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
            primaryLocalityId = "22222222-2222-4222-8222-222222222004", // Shivaji Nagar
            serviceLocalityIds = ApprovedReferenceCatalog.shirpurLocalities.map { it.id },
            ratingAvg = 4.9,
            reviewCount = 118,
            isAvailableNow = true,
            languages = listOf("Marathi", "Hindi", "English"),
            hourlyRatePaise = 49900,
            minBillableMinutes = 60,
            acceptedCategories = listOf(
                "33333333-3333-4333-8333-333333333009", // beauty-wellness
                "33333333-3333-4333-8333-333333333007", // home-cleaning
                "33333333-3333-4333-8333-333333333008", // bathroom-kitchen
            ),
            experienceYears = 5,
            verificationStatus = "verified",
            nextSlotIst = "Today 6:00 PM IST",
            approxDistanceKm = 0.9,
            completedJobsCount = 189,
            responseRatePercent = 99,
        ),
        PublicPartner(
            partnerId = "demo_partner_vikram",
            displayName = "Vikram Jadhav",
            bio = "Pest Control, Interior Painting & Home Grooming specialist for homes and shops in Shirpur.",
            cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
            primaryLocalityId = "22222222-2222-4222-8222-222222222005", // Patel Nagar
            serviceLocalityIds = ApprovedReferenceCatalog.shirpurLocalities.map { it.id },
            ratingAvg = 0.0,
            reviewCount = 0,
            isAvailableNow = true,
            languages = listOf("Marathi", "Hindi"),
            hourlyRatePaise = 39900,
            minBillableMinutes = 60,
            acceptedCategories = listOf(
                "33333333-3333-4333-8333-333333333010", // pest-control
                "33333333-3333-4333-8333-333333333011", // painting
                "33333333-3333-4333-8333-333333333012", // salon-grooming
            ),
            experienceYears = 7,
            verificationStatus = "verified",
            nextSlotIst = "Today 5:30 PM IST",
            approxDistanceKm = 1.6,
            completedJobsCount = 94,
            responseRatePercent = 98,
        ),
        PublicPartner(
            partnerId = "demo_partner_amit",
            displayName = "Amit Kulkarni",
            bio = "TV & Cable Repair, DTH dish alignment, Smart Home Setup & CCTV technician covering all Shirpur localities.",
            cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
            primaryLocalityId = "22222222-2222-4222-8222-222222222006", // Varvade Road
            serviceLocalityIds = ApprovedReferenceCatalog.shirpurLocalities.map { it.id },
            ratingAvg = 0.0,
            reviewCount = 0,
            isAvailableNow = true,
            languages = listOf("Marathi", "Hindi", "English"),
            hourlyRatePaise = 29900,
            minBillableMinutes = 60,
            acceptedCategories = listOf(
                "33333333-3333-4333-8333-333333333015", // tv-cable-repair
                "33333333-3333-4333-8333-333333333014", // smart-home
                "33333333-3333-4333-8333-333333333013", // cctv-smart-home
            ),
            experienceYears = 6,
            verificationStatus = "verified",
            nextSlotIst = "Today 5:00 PM IST",
            approxDistanceKm = 1.2,
            completedJobsCount = 82,
            responseRatePercent = 99,
        ),
    )

    val initialSampleBookings = listOf(
        Booking(
            id = "demo_booking_101",
            bookingCode = "NS-4821",
            bookingToken = "NS-4821",
            customerId = DEMO_CUSTOMER_UID,
            partnerId = "demo_partner_rajesh",
            cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
            localityId = "22222222-2222-4222-8222-222222222001",
            categoryId = "33333333-3333-4333-8333-333333333001",
            serviceAddress = "Near Karvand Naka Bus Stop, Shirpur 425405",
            scheduledStartUtc = "2026-12-07T11:30:00Z",
            scheduledEndUtc = "2026-12-07T12:30:00Z",
            status = "accepted",
            isUrgent = false,
            durationMinutes = 60,
            acceptedRatePaise = 24900,
            labourAmountPaise = 24900,
            platformFeePaise = 2900,
            taxAmountPaise = 5004,
            quotedPricePaise = 32804,
            notes = "Living room ceiling fan regulator + 2 switchboard sockets",
        ),
    )
}

