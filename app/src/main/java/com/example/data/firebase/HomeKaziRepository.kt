package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.ChatMessage
import com.example.data.model.PaymentStatus
import com.example.data.model.Review
import com.example.data.model.ServiceCategory
import com.example.data.model.ServiceListing
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus
import com.example.data.model.WorkerVerification
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class HomeKaziRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logAndRethrowIfSignedIn(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- REALTIME SNAPSHOT STREAMS ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Profile observation must match signed-in user." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrowIfSignedIn(uid, OperationType.GET, path)
        )
    }

    fun observeActiveListings(): Flow<List<ServiceListing>> = flow {
        val uid = requireUserId()
        val path = "service_listings"
        emitAll(
            db.collection("service_listings")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ServiceListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<ServiceListing> { it.featured }
                                .thenByDescending { it.verificationStatus == VerificationStatus.VERIFIED.key }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observeMyListings(workerId: String): Flow<List<ServiceListing>> = flow {
        val uid = requireUserId()
        require(uid == workerId) { "My listings query must match signed-in user." }
        val path = "service_listings"
        emitAll(
            db.collection("service_listings")
                .whereEqualTo("workerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ServiceListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observeAllListingsAdmin(): Flow<List<ServiceListing>> = flow {
        val uid = requireUserId()
        val path = "service_listings"
        emitAll(
            db.collection("service_listings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ServiceListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observeMyBookings(userId: String): Flow<List<Booking>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Booking query must match signed-in user." }
        val path = "bookings"
        emitAll(
            db.collection("bookings")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observeAllBookingsAdmin(): Flow<List<Booking>> = flow {
        val uid = requireUserId()
        val path = "bookings"
        emitAll(
            db.collection("bookings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observeBookingMessages(bookingId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        require(bookingId.isNotBlank()) { "Booking ID cannot be blank." }
        val path = "bookings/$bookingId/messages"
        emitAll(
            db.collection("bookings").document(bookingId)
                .collection("messages")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observePublicReviews(): Flow<List<Review>> = flow {
        val uid = requireUserId()
        val path = "reviews"
        emitAll(
            db.collection("reviews")
                .whereEqualTo("visible", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observeAllReviewsAdmin(): Flow<List<Review>> = flow {
        val uid = requireUserId()
        val path = "reviews"
        emitAll(
            db.collection("reviews")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observeMyVerification(workerId: String): Flow<WorkerVerification?> = flow {
        val uid = requireUserId()
        require(uid == workerId) { "Verification observation must match signed-in worker." }
        val path = "worker_verifications/$uid"
        emitAll(
            db.collection("worker_verifications").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(WorkerVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrowIfSignedIn(uid, OperationType.GET, path)
        )
    }

    fun observeAllVerificationsAdmin(): Flow<List<WorkerVerification>> = flow {
        val uid = requireUserId()
        val path = "worker_verifications"
        emitAll(
            db.collection("worker_verifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WorkerVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    // --- MUTATIONS ---

    suspend fun saveUserProfile(
        displayName: String,
        email: String?,
        activeRole: String,
        location: String,
        serviceInterests: List<String>,
        onboardingDone: Boolean
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            require(cleanName.length >= 2) { "Display name must be at least 2 characters." }
            val cleanRole = UserRole.fromKey(activeRole).key
            val cleanLocation = location.trim().take(80)
            val cleanInterests = serviceInterests.take(6).map { it.take(40) }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "activeRole" to cleanRole,
                    "location" to cleanLocation,
                    "serviceInterests" to cleanInterests,
                    "onboardingDone" to onboardingDone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!email.isNullOrBlank()) {
                    updatePayload["email"] = email.trim().take(120)
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to (email?.trim()?.take(120)),
                    "activeRole" to cleanRole,
                    "location" to cleanLocation,
                    "serviceInterests" to cleanInterests,
                    "favoriteWorkerIds" to emptyList<String>(),
                    "onboardingDone" to onboardingDone,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun switchRole(newRole: UserRole): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "activeRole" to newRole.key,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFavoriteWorker(workerId: String, currentFavorites: List<String>): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            require(workerId.isNotBlank()) { "Worker ID cannot be blank." }
            val updated = if (workerId in currentFavorites) {
                currentFavorites.filterNot { it == workerId }
            } else {
                (currentFavorites + workerId).distinct().take(50)
            }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "favoriteWorkerIds" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveServiceListing(
        listingId: String?,
        workerName: String,
        category: String,
        title: String,
        description: String,
        bio: String,
        pricingType: String,
        priceAmount: Double,
        serviceArea: String,
        availabilityDays: List<String>,
        portfolioTags: List<String>,
        active: Boolean,
        hasSubmittedVerification: Boolean
    ): Result<String> {
        var docPath = "service_listings"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanDesc = description.trim().take(600)
            val cleanArea = serviceArea.trim().take(80)
            val cleanWorkerName = workerName.trim().take(60)
            require(cleanWorkerName.length >= 2) { "Worker name must be at least 2 characters." }
            require(cleanTitle.length >= 3) { "Service title must be at least 3 characters." }
            require(cleanDesc.length >= 10) { "Description must be at least 10 characters." }
            require(cleanArea.length >= 2) { "Service area must be at least 2 characters." }
            require(priceAmount > 0.0 && priceAmount <= 100000.0) { "Price must be between $1 and $100,000." }

            val cleanDays = availabilityDays.take(7).map { it.take(20) }
            val cleanPortfolio = portfolioTags.take(6).map { it.take(120) }
            val cleanBio = bio.trim().take(400)

            if (listingId.isNullOrBlank()) {
                val docRef = db.collection("service_listings").document()
                docPath = docRef.path
                val payload = mapOf(
                    "workerId" to uid,
                    "workerName" to cleanWorkerName,
                    "category" to category,
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "bio" to cleanBio.ifBlank { null },
                    "pricingType" to pricingType,
                    "priceAmount" to priceAmount,
                    "serviceArea" to cleanArea,
                    "availabilityDays" to cleanDays,
                    "portfolioTags" to cleanPortfolio.ifEmpty { null },
                    "verificationStatus" to if (hasSubmittedVerification) VerificationStatus.PENDING.key else VerificationStatus.UNVERIFIED.key,
                    "featured" to false,
                    "active" to active,
                    "completedJobsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = db.collection("service_listings").document(listingId)
                docPath = docRef.path
                val updatePayload = mutableMapOf<String, Any>(
                    "workerName" to cleanWorkerName,
                    "category" to category,
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "pricingType" to pricingType,
                    "priceAmount" to priceAmount,
                    "serviceArea" to cleanArea,
                    "availabilityDays" to cleanDays,
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanBio.isNotBlank()) updatePayload["bio"] = cleanBio
                if (cleanPortfolio.isNotEmpty()) updatePayload["portfolioTags"] = cleanPortfolio
                docRef.update(updatePayload).await()
                Result.success(listingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitWorkerVerification(
        workerName: String,
        idType: String,
        documentRefLabel: String
    ): Result<Unit> {
        var docPath = "worker_verifications"
        return try {
            val uid = requireUserId()
            val cleanName = workerName.trim().take(60)
            val cleanDoc = documentRefLabel.trim().take(160)
            require(cleanName.length >= 2) { "Name is required." }
            require(cleanDoc.isNotBlank()) { "Please select an ID document image." }

            val docRef = db.collection("worker_verifications").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "workerName" to cleanName,
                        "idType" to idType,
                        "documentRefLabel" to cleanDoc,
                        "status" to "pending",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "workerId" to uid,
                        "workerName" to cleanName,
                        "idType" to idType,
                        "documentRefLabel" to cleanDoc,
                        "status" to "pending",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createBooking(
        employerName: String,
        listing: ServiceListing,
        scheduledDate: String,
        scheduledTime: String,
        serviceAddress: String,
        notes: String,
        totalPrice: Double,
        paymentMethod: String
    ): Result<String> {
        var docPath = "bookings"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "Listing ID is required." }
            require(listing.workerId != uid) { "You cannot book your own service listing." }
            val cleanAddress = serviceAddress.trim().take(160)
            require(cleanAddress.length >= 3) { "Please enter a valid service address." }
            require(totalPrice > 0.0 && totalPrice <= 100000.0) { "Total price must be valid." }

            val cleanEmployerName = employerName.trim().ifBlank { "HomeKazi Client" }.take(60)
            val paymentStatus = if (paymentMethod == "cash_on_arrival") PaymentStatus.PENDING.key else PaymentStatus.PAID.key

            val docRef = db.collection("bookings").document()
            docPath = docRef.path
            val payload = mapOf(
                "employerId" to uid,
                "employerName" to cleanEmployerName,
                "workerId" to listing.workerId,
                "workerName" to listing.workerName.take(60),
                "listingId" to listing.id,
                "serviceTitle" to listing.title.take(100),
                "category" to listing.category,
                "scheduledDate" to scheduledDate.trim().take(40),
                "scheduledTime" to scheduledTime.trim().take(30),
                "serviceAddress" to cleanAddress,
                "notes" to notes.trim().take(400).ifBlank { null },
                "totalPrice" to totalPrice,
                "pricingType" to listing.pricingType,
                "paymentMethod" to paymentMethod,
                "paymentStatus" to paymentStatus,
                "status" to BookingStatus.PENDING.key,
                "reviewed" to false,
                "disputeFlagged" to false,
                "participantIds" to listOf(uid, listing.workerId),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBookingStatus(
        booking: Booking,
        newStatus: BookingStatus
    ): Result<Unit> {
        var docPath = "bookings/${booking.id}"
        return try {
            val uid = requireUserId()
            require(booking.id.isNotBlank()) { "Booking ID cannot be blank." }
            val docRef = db.collection("bookings").document(booking.id)
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "status" to newStatus.key,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == BookingStatus.COMPLETED) {
                payload["paymentStatus"] = PaymentStatus.PAID.key
            }
            docRef.update(payload).await()

            // If worker completed their own job, increment completedJobsCount on their listing
            if (newStatus == BookingStatus.COMPLETED && booking.workerId == uid && booking.listingId.isNotBlank()) {
                try {
                    db.collection("service_listings").document(booking.listingId)
                        .update(
                            mapOf(
                                "completedJobsCount" to FieldValue.increment(1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                } catch (_: Exception) {
                    // Non-fatal if listing was removed
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun flagBookingDispute(bookingId: String, reason: String): Result<Unit> {
        var docPath = "bookings/$bookingId"
        return try {
            requireUserId()
            require(bookingId.isNotBlank()) { "Booking ID cannot be blank." }
            val cleanReason = reason.trim().take(300)
            require(cleanReason.length >= 4) { "Please describe the issue (at least 4 characters)." }
            val docRef = db.collection("bookings").document(bookingId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "disputeFlagged" to true,
                    "disputeReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        booking: Booking,
        senderName: String,
        text: String
    ): Result<Unit> {
        var docPath = "bookings/${booking.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            require(uid in booking.participantIds) { "Only booking participants can chat." }

            val senderRole = if (uid == booking.workerId) UserRole.WORKER.key else UserRole.EMPLOYER.key
            val cleanSender = senderName.trim().ifBlank { "HomeKazi User" }.take(60)
            val msgRef = db.collection("bookings").document(booking.id).collection("messages").document()
            docPath = msgRef.path
            msgRef.set(
                mapOf(
                    "bookingId" to booking.id,
                    "senderId" to uid,
                    "senderName" to cleanSender,
                    "senderRole" to senderRole,
                    "text" to cleanText,
                    "participantIds" to booking.participantIds,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitReviewAndMarkBooking(
        booking: Booking,
        employerName: String,
        rating: Int,
        comment: String
    ): Result<Unit> {
        var docPath = "reviews"
        return try {
            val uid = requireUserId()
            require(booking.employerId == uid) { "Only the employer can review this booking." }
            require(booking.status == BookingStatus.COMPLETED.key) { "Reviews can only be submitted after job completion." }
            val cleanComment = comment.trim().take(500)
            require(cleanComment.length >= 2) { "Please write a brief review comment." }
            val clampedRating = rating.coerceIn(1, 5)

            val reviewRef = db.collection("reviews").document()
            docPath = reviewRef.path
            reviewRef.set(
                mapOf(
                    "bookingId" to booking.id,
                    "listingId" to booking.listingId,
                    "workerId" to booking.workerId,
                    "employerId" to uid,
                    "employerName" to employerName.trim().ifBlank { "HomeKazi Client" }.take(60),
                    "rating" to clampedRating.toLong(),
                    "comment" to cleanComment,
                    "visible" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val bookingRef = db.collection("bookings").document(booking.id)
            docPath = bookingRef.path
            bookingRef.update(
                mapOf(
                    "reviewed" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- ADMIN ACTIONS ---

    suspend fun adminReviewVerification(
        workerId: String,
        approved: Boolean,
        notes: String
    ): Result<Unit> {
        var docPath = "worker_verifications/$workerId"
        return try {
            requireUserId()
            val newStatus = if (approved) "approved" else "rejected"
            val listingBadge = if (approved) VerificationStatus.VERIFIED.key else VerificationStatus.UNVERIFIED.key
            val cleanNotes = notes.trim().take(300)

            db.collection("worker_verifications").document(workerId).update(
                mapOf(
                    "status" to newStatus,
                    "adminNotes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Propagate verified status to worker's listings
            val workerListings = db.collection("service_listings")
                .whereEqualTo("workerId", workerId)
                .get()
                .await()
            for (doc in workerListings.documents) {
                doc.reference.update(
                    mapOf(
                        "verificationStatus" to listingBadge,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateListingFlags(
        listingId: String,
        featured: Boolean,
        verificationStatus: String
    ): Result<Unit> {
        var docPath = "service_listings/$listingId"
        return try {
            requireUserId()
            db.collection("service_listings").document(listingId).update(
                mapOf(
                    "featured" to featured,
                    "verificationStatus" to verificationStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminResolveDispute(bookingId: String): Result<Unit> {
        var docPath = "bookings/$bookingId"
        return try {
            requireUserId()
            db.collection("bookings").document(bookingId).update(
                mapOf(
                    "disputeFlagged" to false,
                    "disputeReason" to "Resolved by HomeKazi Support",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminToggleReviewVisibility(reviewId: String, visible: Boolean): Result<Unit> {
        var docPath = "reviews/$reviewId"
        return try {
            requireUserId()
            db.collection("reviews").document(reviewId).update(
                mapOf("visible" to visible)
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminSeedSampleMarketplace(): Result<Unit> {
        var docPath = "service_listings"
        return try {
            requireUserId()
            val samplePros = listOf(
                mapOf(
                    "id" to "sample_clean_amina",
                    "workerId" to "sample_worker_amina",
                    "workerName" to "Amina Wanjiku",
                    "category" to ServiceCategory.HOUSE_CLEANING.key,
                    "title" to "Eco-Safe Deep Home & Kitchen Clean",
                    "description" to "Thorough room-by-room sanitization using plant-based, pet-safe solutions. Includes oven, fridge interior, windows, and bathroom descaling.",
                    "bio" to "6+ years helping busy households keep spotless living spaces with eco-certified products.",
                    "pricingType" to "hourly",
                    "priceAmount" to 28.0,
                    "serviceArea" to "Westlands & Kilimani",
                    "availabilityDays" to listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat"),
                    "portfolioTags" to listOf("Deep Kitchen Reset", "Pet-Safe Products", "Move-Out Clean"),
                    "verificationStatus" to VerificationStatus.VERIFIED.key,
                    "featured" to true,
                    "active" to true,
                    "completedJobsCount" to 42L
                ),
                mapOf(
                    "id" to "sample_clean_marcus",
                    "workerId" to "sample_worker_marcus",
                    "workerName" to "Marcus Otieno",
                    "category" to ServiceCategory.HOUSE_CLEANING.key,
                    "title" to "Same-Day Apartment Refresh & Upkeep",
                    "description" to "Fast, reliable 2-hour or full-day residential tidy, vacuuming, mopping, and linen turnover for apartments and townhomes.",
                    "bio" to "Detail-oriented home specialist rated 4.9 stars for punctuality and care.",
                    "pricingType" to "fixed",
                    "priceAmount" to 55.0,
                    "serviceArea" to "Lavington & Kileleshwa",
                    "availabilityDays" to listOf("Mon", "Wed", "Fri", "Sat", "Sun"),
                    "portfolioTags" to listOf("Airbnb Turnovers", "2-Hour Express", "Floor Polish"),
                    "verificationStatus" to VerificationStatus.VERIFIED.key,
                    "featured" to false,
                    "active" to true,
                    "completedJobsCount" to 29L
                ),
                mapOf(
                    "id" to "sample_laundry_grace",
                    "workerId" to "sample_worker_grace",
                    "workerName" to "Grace Mutua",
                    "category" to ServiceCategory.LAUNDRY.key,
                    "title" to "Doorstep Wash, Crisp Fold & Steam Press",
                    "description" to "In-home or pickup laundry care sorted by fabric and color, gentle stain treatment, steam pressing for workwear, and closet-ready folding.",
                    "bio" to "Garment care specialist with commercial steamer and hypoallergenic detergent options.",
                    "pricingType" to "per_job",
                    "priceAmount" to 22.0,
                    "serviceArea" to "Karen & Langata",
                    "availabilityDays" to listOf("Tue", "Wed", "Thu", "Fri", "Sat"),
                    "portfolioTags" to listOf("Delicate Fabrics", "Shirt Steam Press", "Stain Removal"),
                    "verificationStatus" to VerificationStatus.VERIFIED.key,
                    "featured" to true,
                    "active" to true,
                    "completedJobsCount" to 64L
                ),
                mapOf(
                    "id" to "sample_laundry_david",
                    "workerId" to "sample_worker_david",
                    "workerName" to "David Kamau",
                    "category" to ServiceCategory.LAUNDRY.key,
                    "title" to "Family Basket & Bedding Care",
                    "description" to "Large-load washing, duvet and curtain care, gentle spin drying, and neatly bundled delivery within 24 hours.",
                    "bio" to "Helping large households stay ahead of weekly laundry piles.",
                    "pricingType" to "fixed",
                    "priceAmount" to 32.0,
                    "serviceArea" to "Runda & Gigiri",
                    "availabilityDays" to listOf("Mon", "Tue", "Thu", "Sat"),
                    "portfolioTags" to listOf("Duvet & Curtains", "24h Turnaround", "Fragrance-Free"),
                    "verificationStatus" to VerificationStatus.VERIFIED.key,
                    "featured" to false,
                    "active" to true,
                    "completedJobsCount" to 37L
                ),
                mapOf(
                    "id" to "sample_garden_samuel",
                    "workerId" to "sample_worker_samuel",
                    "workerName" to "Samuel Kiprop",
                    "category" to ServiceCategory.LANDSCAPING.key,
                    "title" to "Precision Lawn Mowing & Hedge Sculpting",
                    "description" to "Complete yard maintenance including turf mowing, clean edging, hedge trimming, weed clearing, and green-waste cleanup.",
                    "bio" to "Horticulture technician transforming home gardens and courtyards for 8 years.",
                    "pricingType" to "per_job",
                    "priceAmount" to 45.0,
                    "serviceArea" to "Karen, Westlands & Kitisuru",
                    "availabilityDays" to listOf("Mon", "Tue", "Wed", "Fri", "Sat"),
                    "portfolioTags" to listOf("Lawn Striping", "Hedge Shaping", "Organic Mulch"),
                    "verificationStatus" to VerificationStatus.VERIFIED.key,
                    "featured" to true,
                    "active" to true,
                    "completedJobsCount" to 51L
                ),
                mapOf(
                    "id" to "sample_garden_elena",
                    "workerId" to "sample_worker_elena",
                    "workerName" to "Elena Njoroge",
                    "category" to ServiceCategory.LANDSCAPING.key,
                    "title" to "Patio Garden Design & Seasonal Pruning",
                    "description" to "Balcony planters, flowerbed weeding, drip-line checkup, and restorative pruning for fruit trees and ornamentals.",
                    "bio" to "Urban garden designer focused on low-water native plants and vibrant patios.",
                    "pricingType" to "hourly",
                    "priceAmount" to 35.0,
                    "serviceArea" to "Kilimani & Lavington",
                    "availabilityDays" to listOf("Wed", "Thu", "Fri", "Sat", "Sun"),
                    "portfolioTags" to listOf("Patio Planters", "Rose Pruning", "Native Beds"),
                    "verificationStatus" to VerificationStatus.VERIFIED.key,
                    "featured" to false,
                    "active" to true,
                    "completedJobsCount" to 19L
                )
            )

            for (item in samplePros) {
                val id = item["id"] as String
                val docRef = db.collection("service_listings").document(id)
                docPath = docRef.path
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    val payload = item.filterKeys { it != "id" }.toMutableMap()
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    payload["updatedAt"] = FieldValue.serverTimestamp()
                    docRef.set(payload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
