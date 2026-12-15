package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AiJobEstimate
import com.example.data.firebase.AiListingDraft
import com.example.data.firebase.HomeKaziAiRepository
import com.example.data.firebase.HomeKaziRepository
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.ChatMessage
import com.example.data.model.ListingWithRating
import com.example.data.model.Review
import com.example.data.model.ServiceCategory
import com.example.data.model.ServiceListing
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus
import com.example.data.model.WorkerVerification
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiActionState<out T> {
    data object Idle : AiActionState<Nothing>
    data object Loading : AiActionState<Nothing>
    data class Streaming(val partialText: String) : AiActionState<Nothing>
    data class Success<T>(val data: T) : AiActionState<T>
    data class Error(val message: String) : AiActionState<Nothing>
}

enum class ListingSortOption(val label: String) {
    RECOMMENDED("Recommended"),
    RATING_HIGH("Top Rated"),
    PRICE_LOW("Price: Low to High"),
    PRICE_HIGH("Price: High to Low")
}

data class MarketplaceFilterState(
    val query: String = "",
    val selectedCategory: String? = null,
    val verifiedOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
    val maxPrice: Double? = null,
    val sortBy: ListingSortOption = ListingSortOption.RECOMMENDED
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class HomeKaziViewModel(
    private val repository: HomeKaziRepository,
    private val aiRepository: HomeKaziAiRepository,
    val currentUserId: String,
    val userEmail: String?,
    val userDisplayName: String?
) : ViewModel() {

    val isAdmin: Boolean = userEmail.equals("LanceTyller@gmail.com", ignoreCase = true)

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages = _toastMessages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _filterState = MutableStateFlow(MarketplaceFilterState())
    val filterState: StateFlow<MarketplaceFilterState> = _filterState.asStateFlow()

    private val _activeChatBookingId = MutableStateFlow<String?>(null)

    private val _jobEstimateState = MutableStateFlow<AiActionState<AiJobEstimate>>(AiActionState.Idle)
    val jobEstimateState: StateFlow<AiActionState<AiJobEstimate>> = _jobEstimateState.asStateFlow()

    private val _suggestedBookingNotes = MutableStateFlow("")
    val suggestedBookingNotes: StateFlow<String> = _suggestedBookingNotes.asStateFlow()

    private val _listingDraftState = MutableStateFlow<AiActionState<AiListingDraft>>(AiActionState.Idle)
    val listingDraftState: StateFlow<AiActionState<AiListingDraft>> = _listingDraftState.asStateFlow()

    private val _chatDraftState = MutableStateFlow<AiActionState<String>>(AiActionState.Idle)
    val chatDraftState: StateFlow<AiActionState<String>> = _chatDraftState.asStateFlow()

    private fun <T> Flow<T>.toUiStateFlow(
        tag: String,
        fallbackError: String
    ): StateFlow<UiState<T>> = map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(tag, fallbackError, rootError)
            emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiStateFlow(TAG, "Unable to load profile")

    val activeListingsState: StateFlow<UiState<List<ServiceListing>>> =
        repository.observeActiveListings()
            .toUiStateFlow(TAG, "Unable to load marketplace listings")

    val myListingsState: StateFlow<UiState<List<ServiceListing>>> =
        repository.observeMyListings(currentUserId)
            .toUiStateFlow(TAG, "Unable to load your service listings")

    val myBookingsState: StateFlow<UiState<List<Booking>>> =
        repository.observeMyBookings(currentUserId)
            .toUiStateFlow(TAG, "Unable to load bookings")

    val publicReviewsState: StateFlow<UiState<List<Review>>> =
        repository.observePublicReviews()
            .toUiStateFlow(TAG, "Unable to load reviews")

    val myVerificationState: StateFlow<UiState<WorkerVerification?>> =
        repository.observeMyVerification(currentUserId)
            .toUiStateFlow(TAG, "Unable to load verification status")

    // Admin streams (only subscribe when isAdmin is true)
    val adminVerificationsState: StateFlow<UiState<List<WorkerVerification>>> =
        (if (isAdmin) repository.observeAllVerificationsAdmin() else flowOf(emptyList()))
            .toUiStateFlow(TAG, "Unable to load verification queue")

    val adminListingsState: StateFlow<UiState<List<ServiceListing>>> =
        (if (isAdmin) repository.observeAllListingsAdmin() else flowOf(emptyList()))
            .toUiStateFlow(TAG, "Unable to load admin listings")

    val adminBookingsState: StateFlow<UiState<List<Booking>>> =
        (if (isAdmin) repository.observeAllBookingsAdmin() else flowOf(emptyList()))
            .toUiStateFlow(TAG, "Unable to load admin bookings")

    val adminReviewsState: StateFlow<UiState<List<Review>>> =
        (if (isAdmin) repository.observeAllReviewsAdmin() else flowOf(emptyList()))
            .toUiStateFlow(TAG, "Unable to load admin reviews")

    // Debounced instant search + filtering combined with live listings, reviews, and favorites
    private val debouncedFilters = _filterState
        .debounce(180)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MarketplaceFilterState())

    val filteredMarketplaceState: StateFlow<UiState<List<ListingWithRating>>> = combine(
        activeListingsState,
        publicReviewsState,
        userProfileState,
        debouncedFilters
    ) { listingsState, reviewsState, profileState, filters ->
        when (listingsState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(listingsState.message)
            is UiState.Success -> {
                val reviews = (reviewsState as? UiState.Success)?.data ?: emptyList()
                val favorites = (profileState as? UiState.Success)?.data?.favoriteWorkerIds ?: emptyList()
                val reviewsByListing = reviews.groupBy { it.listingId }

                val enriched = listingsState.data.map { listing ->
                    val listReviews = reviewsByListing[listing.id].orEmpty()
                    val avg = if (listReviews.isEmpty()) {
                        if (listing.completedJobsCount > 0) 4.9 else 0.0
                    } else {
                        listReviews.map { it.rating.toDouble() }.average()
                    }
                    ListingWithRating(
                        listing = listing,
                        averageRating = avg,
                        reviewCount = listReviews.size,
                        reviews = listReviews
                    )
                }

                val q = filters.query.trim().lowercase()
                val filtered = enriched.filter { item ->
                    val l = item.listing
                    val matchesQuery = q.isEmpty() ||
                        l.title.lowercase().contains(q) ||
                        l.workerName.lowercase().contains(q) ||
                        l.serviceArea.lowercase().contains(q) ||
                        l.description.lowercase().contains(q) ||
                        ServiceCategory.fromKey(l.category).displayName.lowercase().contains(q)

                    val matchesCategory = filters.selectedCategory == null || l.category == filters.selectedCategory
                    val matchesVerified = !filters.verifiedOnly || l.verificationStatus == VerificationStatus.VERIFIED.key
                    val matchesFavorites = !filters.favoritesOnly || l.workerId in favorites
                    val matchesPrice = filters.maxPrice == null || l.priceAmount <= filters.maxPrice

                    matchesQuery && matchesCategory && matchesVerified && matchesFavorites && matchesPrice
                }

                val sorted = when (filters.sortBy) {
                    ListingSortOption.RECOMMENDED -> filtered.sortedWith(
                        compareByDescending<ListingWithRating> { it.listing.featured }
                            .thenByDescending { it.listing.verificationStatus == VerificationStatus.VERIFIED.key }
                            .thenByDescending { it.averageRating }
                    )
                    ListingSortOption.RATING_HIGH -> filtered.sortedByDescending { it.averageRating }
                    ListingSortOption.PRICE_LOW -> filtered.sortedBy { it.listing.priceAmount }
                    ListingSortOption.PRICE_HIGH -> filtered.sortedByDescending { it.listing.priceAmount }
                }
                UiState.Success(sorted)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val chatMessagesState: StateFlow<UiState<List<ChatMessage>>> = _activeChatBookingId
        .flatMapLatest { bookingId ->
            if (bookingId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeBookingMessages(bookingId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load chat"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    fun setActiveChatBooking(bookingId: String?) {
        _activeChatBookingId.value = bookingId
    }

    // --- FILTER MUTATIONS ---

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(query = query)
    }

    fun selectCategory(categoryKey: String?) {
        _filterState.value = _filterState.value.copy(selectedCategory = categoryKey)
    }

    fun toggleVerifiedOnly() {
        _filterState.value = _filterState.value.copy(verifiedOnly = !_filterState.value.verifiedOnly)
    }

    fun toggleFavoritesOnly() {
        _filterState.value = _filterState.value.copy(favoritesOnly = !_filterState.value.favoritesOnly)
    }

    fun setMaxPrice(maxPrice: Double?) {
        _filterState.value = _filterState.value.copy(maxPrice = maxPrice)
    }

    fun setSortOption(option: ListingSortOption) {
        _filterState.value = _filterState.value.copy(sortBy = option)
    }

    fun clearFilters() {
        _filterState.value = MarketplaceFilterState()
    }

    // --- ACTIONS ---

    private fun runAction(
        successMessage: String? = null,
        block: suspend () -> Result<*>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.onSuccess {
                if (!successMessage.isNullOrBlank()) {
                    _toastMessages.tryEmit(successMessage)
                }
            }.onFailure { error ->
                _toastMessages.tryEmit(error.localizedMessage ?: "Action failed. Please try again.")
            }
        }
    }

    fun completeOnboarding(
        displayName: String,
        role: UserRole,
        location: String,
        interests: List<String>,
        workerListingDraft: WorkerOnboardingDraft? = null,
        idDocType: String? = null,
        idDocLabel: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val profileResult = repository.saveUserProfile(
                displayName = displayName,
                email = userEmail,
                activeRole = role.key,
                location = location,
                serviceInterests = interests,
                onboardingDone = true
            )
            if (profileResult.isFailure) {
                _isBusy.value = false
                _toastMessages.tryEmit(profileResult.exceptionOrNull()?.localizedMessage ?: "Failed to save profile")
                return@launch
            }

            if (role == UserRole.WORKER && workerListingDraft != null) {
                var submittedId = false
                if (!idDocLabel.isNullOrBlank() && !idDocType.isNullOrBlank()) {
                    val verRes = repository.submitWorkerVerification(
                        workerName = displayName,
                        idType = idDocType,
                        documentRefLabel = idDocLabel
                    )
                    submittedId = verRes.isSuccess
                }
                val listingRes = repository.saveServiceListing(
                    listingId = null,
                    workerName = displayName,
                    category = workerListingDraft.category,
                    title = workerListingDraft.title,
                    description = workerListingDraft.description,
                    bio = workerListingDraft.bio,
                    pricingType = workerListingDraft.pricingType,
                    priceAmount = workerListingDraft.priceAmount,
                    serviceArea = location.ifBlank { workerListingDraft.serviceArea },
                    availabilityDays = workerListingDraft.availabilityDays,
                    portfolioTags = workerListingDraft.portfolioTags,
                    active = true,
                    hasSubmittedVerification = submittedId
                )
                if (listingRes.isFailure) {
                    _isBusy.value = false
                    _toastMessages.tryEmit(listingRes.exceptionOrNull()?.localizedMessage ?: "Saved profile, but listing failed")
                    onDone()
                    return@launch
                }
            }
            _isBusy.value = false
            _toastMessages.tryEmit("Welcome to HomeKazi!")
            onDone()
        }
    }

    fun updateProfileLocation(displayName: String, location: String, currentRole: String, interests: List<String>) {
        runAction("Profile updated") {
            repository.saveUserProfile(
                displayName = displayName,
                email = userEmail,
                activeRole = currentRole,
                location = location,
                serviceInterests = interests,
                onboardingDone = true
            )
        }
    }

    fun switchRole(newRole: UserRole) {
        runAction("Switched to ${newRole.label} mode") {
            repository.switchRole(newRole)
        }
    }

    fun toggleFavoriteWorker(workerId: String, currentFavorites: List<String>) {
        val adding = workerId !in currentFavorites
        runAction(if (adding) "Saved to favorites" else "Removed from favorites") {
            repository.toggleFavoriteWorker(workerId, currentFavorites)
        }
    }

    fun saveServiceListing(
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
        hasSubmittedVerification: Boolean,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveServiceListing(
                listingId = listingId,
                workerName = workerName,
                category = category,
                title = title,
                description = description,
                bio = bio,
                pricingType = pricingType,
                priceAmount = priceAmount,
                serviceArea = serviceArea,
                availabilityDays = availabilityDays,
                portfolioTags = portfolioTags,
                active = active,
                hasSubmittedVerification = hasSubmittedVerification
            )
            _isBusy.value = false
            res.onSuccess {
                _toastMessages.tryEmit(if (listingId == null) "Listing published!" else "Listing updated!")
                onSaved()
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Failed to save listing")
            }
        }
    }

    fun submitVerification(workerName: String, idType: String, documentRefLabel: String) {
        runAction("Verification submitted for review") {
            repository.submitWorkerVerification(workerName, idType, documentRefLabel)
        }
    }

    fun createBooking(
        employerName: String,
        listing: ServiceListing,
        scheduledDate: String,
        scheduledTime: String,
        serviceAddress: String,
        notes: String,
        totalPrice: Double,
        paymentMethod: String,
        onBooked: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createBooking(
                employerName = employerName,
                listing = listing,
                scheduledDate = scheduledDate,
                scheduledTime = scheduledTime,
                serviceAddress = serviceAddress,
                notes = notes,
                totalPrice = totalPrice,
                paymentMethod = paymentMethod
            )
            _isBusy.value = false
            res.onSuccess { bookingId ->
                _suggestedBookingNotes.value = ""
                _toastMessages.tryEmit("Booking request sent to ${listing.workerName}!")
                onBooked(bookingId)
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Booking failed")
            }
        }
    }

    fun updateBookingStatus(booking: Booking, newStatus: BookingStatus) {
        runAction("Booking marked ${newStatus.label}") {
            repository.updateBookingStatus(booking, newStatus)
        }
    }

    fun flagDispute(bookingId: String, reason: String) {
        runAction("Dispute reported to support") {
            repository.flagBookingDispute(bookingId, reason)
        }
    }

    fun sendChatMessage(booking: Booking, senderName: String, text: String, onSent: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.sendMessage(booking, senderName, text)
            res.onSuccess { onSent() }
                .onFailure { err ->
                    _toastMessages.tryEmit(err.localizedMessage ?: "Message failed to send")
                }
        }
    }

    fun submitReview(booking: Booking, employerName: String, rating: Int, comment: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitReviewAndMarkBooking(booking, employerName, rating, comment)
            _isBusy.value = false
            res.onSuccess {
                _toastMessages.tryEmit("Thank you for your review!")
                onDone()
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Could not submit review")
            }
        }
    }

    // --- ADMIN ---

    fun adminReviewVerification(workerId: String, approved: Boolean, notes: String) {
        runAction(if (approved) "Worker verified" else "Verification rejected") {
            repository.adminReviewVerification(workerId, approved, notes)
        }
    }

    fun adminUpdateListingFlags(listingId: String, featured: Boolean, verificationStatus: String) {
        runAction("Listing updated") {
            repository.adminUpdateListingFlags(listingId, featured, verificationStatus)
        }
    }

    fun adminResolveDispute(bookingId: String) {
        runAction("Dispute resolved") {
            repository.adminResolveDispute(bookingId)
        }
    }

    fun adminToggleReviewVisibility(reviewId: String, visible: Boolean) {
        runAction(if (visible) "Review restored" else "Review hidden") {
            repository.adminToggleReviewVisibility(reviewId, visible)
        }
    }

    fun adminSeedSampleMarketplace() {
        runAction("Sample marketplace pros added") {
            repository.adminSeedSampleMarketplace()
        }
    }

    // --- GEMINI AI FEATURES ---

    fun estimateHomeJob(prompt: String, photoBitmap: Bitmap?) {
        viewModelScope.launch {
            _jobEstimateState.value = AiActionState.Loading
            try {
                val estimate = aiRepository.estimateHomeJob(prompt, photoBitmap)
                _jobEstimateState.value = AiActionState.Success(estimate)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI job estimate timed out", e)
                _jobEstimateState.value = AiActionState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI job estimate failed", e)
                _jobEstimateState.value = AiActionState.Error(
                    e.localizedMessage ?: "Unable to estimate job right now."
                )
            }
        }
    }

    fun applyJobEstimate(estimate: AiJobEstimate) {
        _filterState.value = _filterState.value.copy(selectedCategory = estimate.recommendedCategory)
        val notesSummary = buildString {
            append("Estimated ${estimate.estimatedHours} hrs (${estimate.estimatedPriceRange})")
            if (estimate.checklistTasks.isNotEmpty()) {
                append("\nChecklist:\n")
                estimate.checklistTasks.forEach { task ->
                    append("• ").append(task).append('\n')
                }
            }
        }.trim()
        _suggestedBookingNotes.value = notesSummary
        _toastMessages.tryEmit("Filtered for ${ServiceCategory.fromKey(estimate.recommendedCategory).displayName} & saved scope notes!")
    }

    fun clearJobEstimate() {
        _jobEstimateState.value = AiActionState.Idle
    }

    fun clearSuggestedBookingNotes() {
        _suggestedBookingNotes.value = ""
    }

    fun draftWorkerListing(categoryKey: String, notes: String, pricingTypeKey: String) {
        viewModelScope.launch {
            _listingDraftState.value = AiActionState.Loading
            try {
                val draft = aiRepository.generateWorkerListingDraft(
                    categoryKey = categoryKey,
                    workerNotes = notes,
                    pricingTypeKey = pricingTypeKey
                )
                _listingDraftState.value = AiActionState.Success(draft)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI listing draft timed out", e)
                _listingDraftState.value = AiActionState.Error("Drafting timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI listing draft failed", e)
                _listingDraftState.value = AiActionState.Error(
                    e.localizedMessage ?: "Unable to draft listing right now."
                )
            }
        }
    }

    fun clearListingDraft() {
        _listingDraftState.value = AiActionState.Idle
    }

    fun draftChatReply(booking: Booking, recentMessages: List<ChatMessage>) {
        viewModelScope.launch {
            _chatDraftState.value = AiActionState.Loading
            try {
                val isWorker = booking.workerId == currentUserId
                val finalReply = aiRepository.streamSuggestedChatReply(
                    booking = booking,
                    recentMessages = recentMessages,
                    isWorkerSender = isWorker,
                    onPartial = { partial ->
                        _chatDraftState.value = AiActionState.Streaming(partial)
                    }
                )
                _chatDraftState.value = AiActionState.Success(finalReply)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat reply timed out", e)
                _chatDraftState.value = AiActionState.Error("Reply draft timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat reply failed", e)
                _chatDraftState.value = AiActionState.Error(
                    e.localizedMessage ?: "Unable to draft reply right now."
                )
            }
        }
    }

    fun clearChatDraft() {
        _chatDraftState.value = AiActionState.Idle
    }

    private companion object {
        const val TAG = "HomeKaziVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

data class WorkerOnboardingDraft(
    val category: String,
    val title: String,
    val description: String,
    val bio: String,
    val pricingType: String,
    val priceAmount: Double,
    val serviceArea: String,
    val availabilityDays: List<String>,
    val portfolioTags: List<String>
)
