package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole(val key: String, val label: String) {
    EMPLOYER("employer", "Employer"),
    WORKER("worker", "Worker");

    companion object {
        fun fromKey(raw: String?): UserRole =
            entries.firstOrNull { it.key == raw } ?: EMPLOYER
    }
}

enum class ServiceCategory(
    val key: String,
    val displayName: String,
    val startingPriceLabel: String,
    val shortTagline: String
) {
    HOUSE_CLEANING(
        key = "house_cleaning",
        displayName = "House Cleaning",
        startingPriceLabel = "From $25/hr",
        shortTagline = "Deep cleans, move-out prep & weekly upkeep"
    ),
    LAUNDRY(
        key = "laundry",
        displayName = "Laundry Care",
        startingPriceLabel = "From $18/load",
        shortTagline = "Wash, dry, crisp folding & doorstep pressing"
    ),
    LANDSCAPING(
        key = "landscaping",
        displayName = "Landscaping",
        startingPriceLabel = "From $35/visit",
        shortTagline = "Lawn mowing, hedge shaping & garden care"
    );

    companion object {
        fun fromKey(raw: String?): ServiceCategory =
            entries.firstOrNull { it.key == raw } ?: HOUSE_CLEANING
    }
}

enum class PricingType(val key: String, val label: String, val unitSuffix: String) {
    HOURLY("hourly", "Hourly Rate", "/hr"),
    FIXED("fixed", "Fixed Rate", " fixed"),
    PER_JOB("per_job", "Per Job", "/job");

    companion object {
        fun fromKey(raw: String?): PricingType =
            entries.firstOrNull { it.key == raw } ?: HOURLY
    }
}

enum class VerificationStatus(val key: String, val label: String) {
    UNVERIFIED("unverified", "Unverified"),
    PENDING("pending", "Pending Review"),
    VERIFIED("verified", "Verified Pro");

    companion object {
        fun fromKey(raw: String?): VerificationStatus =
            entries.firstOrNull { it.key == raw } ?: UNVERIFIED
    }
}

enum class IdDocType(val key: String, val label: String) {
    NATIONAL_ID("national_id", "National ID"),
    PASSPORT("passport", "Passport"),
    DRIVERS_LICENSE("drivers_license", "Driver's License");

    companion object {
        fun fromKey(raw: String?): IdDocType =
            entries.firstOrNull { it.key == raw } ?: NATIONAL_ID
    }
}

enum class BookingStatus(val key: String, val label: String) {
    PENDING("pending", "Pending"),
    ACCEPTED("accepted", "Accepted"),
    DECLINED("declined", "Declined"),
    IN_PROGRESS("in_progress", "In Progress"),
    COMPLETED("completed", "Completed"),
    CANCELLED("cancelled", "Cancelled");

    val isTerminal: Boolean
        get() = this == COMPLETED || this == DECLINED || this == CANCELLED

    companion object {
        fun fromKey(raw: String?): BookingStatus =
            entries.firstOrNull { it.key == raw } ?: PENDING
    }
}

enum class PaymentMethod(val key: String, val label: String) {
    CARD("card", "Card"),
    MPESA("mpesa", "M-Pesa"),
    CASH_ON_ARRIVAL("cash_on_arrival", "Cash on Arrival");

    companion object {
        fun fromKey(raw: String?): PaymentMethod =
            entries.firstOrNull { it.key == raw } ?: CARD
    }
}

enum class PaymentStatus(val key: String, val label: String) {
    PENDING("pending", "Due on Arrival"),
    PAID("paid", "Paid");

    companion object {
        fun fromKey(raw: String?): PaymentStatus =
            entries.firstOrNull { it.key == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeRole: String = UserRole.EMPLOYER.key,
    val location: String = "",
    val serviceInterests: List<String> = emptyList(),
    val favoriteWorkerIds: List<String> = emptyList(),
    val onboardingDone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceListing(
    @DocumentId val id: String = "",
    val workerId: String = "",
    val workerName: String = "",
    val category: String = ServiceCategory.HOUSE_CLEANING.key,
    val title: String = "",
    val description: String = "",
    val bio: String = "",
    val pricingType: String = PricingType.HOURLY.key,
    val priceAmount: Double = 25.0,
    val serviceArea: String = "",
    val availabilityDays: List<String> = listOf("Mon", "Tue", "Wed", "Thu", "Fri"),
    val portfolioTags: List<String> = emptyList(),
    val verificationStatus: String = VerificationStatus.UNVERIFIED.key,
    val featured: Boolean = false,
    val active: Boolean = true,
    val completedJobsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkerVerification(
    val workerId: String = "",
    val workerName: String = "",
    val idType: String = IdDocType.NATIONAL_ID.key,
    val documentRefLabel: String = "",
    val status: String = "pending",
    val adminNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val employerId: String = "",
    val employerName: String = "",
    val workerId: String = "",
    val workerName: String = "",
    val listingId: String = "",
    val serviceTitle: String = "",
    val category: String = ServiceCategory.HOUSE_CLEANING.key,
    val scheduledDate: String = "",
    val scheduledTime: String = "",
    val serviceAddress: String = "",
    val notes: String = "",
    val totalPrice: Double = 0.0,
    val pricingType: String = PricingType.HOURLY.key,
    val paymentMethod: String = PaymentMethod.CARD.key,
    val paymentStatus: String = PaymentStatus.PAID.key,
    val status: String = BookingStatus.PENDING.key,
    val reviewed: Boolean = false,
    val disputeFlagged: Boolean = false,
    val disputeReason: String = "",
    val participantIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = UserRole.EMPLOYER.key,
    val text: String = "",
    val participantIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val listingId: String = "",
    val workerId: String = "",
    val employerId: String = "",
    val employerName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val visible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ListingWithRating(
    val listing: ServiceListing,
    val averageRating: Double,
    val reviewCount: Int,
    val reviews: List<Review>
)
