package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.firebase.AiListingDraft
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.IdDocType
import com.example.data.model.PricingType
import com.example.data.model.Review
import com.example.data.model.ServiceCategory
import com.example.data.model.ServiceListing
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WorkerVerification
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.VerifiedBadgeChip
import com.example.ui.components.formatMoney
import com.example.ui.components.formatPriceWithUnit
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.AiActionState

@Composable
fun WorkerDashboardScreen(
    currentUserId: String,
    profile: UserProfile?,
    myListingsState: UiState<List<ServiceListing>>,
    myBookingsState: UiState<List<Booking>>,
    publicReviewsState: UiState<List<Review>>,
    verificationState: UiState<WorkerVerification?>,
    isBusy: Boolean,
    listingDraftState: AiActionState<AiListingDraft>,
    onSaveListing: (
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
        hasVerification: Boolean
    ) -> Unit,
    onUpdateBookingStatus: (Booking, BookingStatus) -> Unit,
    onOpenChat: (String) -> Unit,
    onSubmitVerification: (String, String, String) -> Unit,
    onDraftListing: (String, String, String) -> Unit,
    onClearListingDraft: () -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0=Requests, 1=Listings, 2=Verify & Stats
    var editingListing by remember { mutableStateOf<ServiceListing?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }

    val listings = (myListingsState as? UiState.Success)?.data ?: emptyList()
    val workerBookings = ((myBookingsState as? UiState.Success)?.data ?: emptyList())
        .filter { it.workerId == currentUserId }
    val myReviews = ((publicReviewsState as? UiState.Success)?.data ?: emptyList())
        .filter { it.workerId == currentUserId }
    val verification = (verificationState as? UiState.Success)?.data

    val completedBookings = workerBookings.filter { it.status == BookingStatus.COMPLETED.key }
    val totalEarnings = completedBookings.sumOf { it.totalPrice }
    val pendingRequestsCount = workerBookings.count { it.status == BookingStatus.PENDING.key }
    val avgRating = if (myReviews.isEmpty()) 0.0 else myReviews.map { it.rating.toDouble() }.average()

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Worker Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Manage listings, bookings & earnings",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        editingListing = null
                        showCreateSheet = true
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("new_listing_button")
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Listing")
                }
            }

            // Earnings & Performance KPIs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkerKpiCard(
                    label = "Earned",
                    value = formatMoney(totalEarnings),
                    modifier = Modifier.weight(1f)
                )
                WorkerKpiCard(
                    label = "Requests",
                    value = pendingRequestsCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                WorkerKpiCard(
                    label = "Completed",
                    value = completedBookings.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                WorkerKpiCard(
                    label = "Rating",
                    value = if (avgRating > 0) String.format("%.1f★", avgRating) else "—",
                    modifier = Modifier.weight(1f)
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Jobs ($pendingRequestsCount)", "Listings (${listings.size})", "ID & Reviews").forEachIndexed { i, title ->
                    SegmentedButton(
                        selected = selectedSubTab == i,
                        onClick = { selectedSubTab = i },
                        shape = SegmentedButtonDefaults.itemShape(i, 3)
                    ) {
                        Text(title, maxLines = 1)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedSubTab) {
                0 -> {
                    if (workerBookings.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.WorkOutline,
                                title = "No incoming job requests yet",
                                subtitle = "Once employers book your service listing, you can accept, schedule, and chat right here."
                            )
                        }
                    } else {
                        items(workerBookings, key = { "w_job_${it.id}" }) { booking ->
                            WorkerBookingActionCard(
                                booking = booking,
                                onUpdateStatus = { st -> onUpdateBookingStatus(booking, st) },
                                onOpenChat = { onOpenChat(booking.id) }
                            )
                        }
                    }
                }
                1 -> {
                    if (listings.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.WorkOutline,
                                title = "Publish your first service",
                                subtitle = "Create a House Cleaning, Laundry, or Landscaping listing to start receiving bookings.",
                                action = {
                                    Button(onClick = { showCreateSheet = true }) {
                                        Text("Create Service Listing")
                                    }
                                }
                            )
                        }
                    } else {
                        items(listings, key = { "my_l_${it.id}" }) { listing ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), MaterialTheme.shapes.large),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CategoryBadge(categoryKey = listing.category)
                                            VerifiedBadgeChip(statusKey = listing.verificationStatus)
                                        }
                                        IconButton(
                                            onClick = {
                                                editingListing = listing
                                                showCreateSheet = true
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit listing")
                                        }
                                    }
                                    Text(listing.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(listing.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = formatPriceWithUnit(listing.priceAmount, listing.pricingType),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (listing.active) "Live in Marketplace" else "Paused",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (listing.active) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        WorkerVerificationCard(
                            workerName = profile?.displayName ?: "HomeKazi Pro",
                            verification = verification,
                            isBusy = isBusy,
                            onSubmitVerification = onSubmitVerification
                        )
                    }
                    item {
                        Text(
                            text = "Reviews Received (${myReviews.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (myReviews.isEmpty()) {
                        item {
                            Text(
                                text = "Completed jobs reviewed by employers will show up here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(myReviews, key = { "w_rev_${it.id}" }) { rev ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), MaterialTheme.shapes.medium),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${rev.employerName} • ${rev.rating}★", fontWeight = FontWeight.Bold)
                                    Text(rev.comment, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        ListingEditorSheet(
            initial = editingListing,
            defaultWorkerName = profile?.displayName ?: "",
            defaultArea = profile?.location ?: "",
            hasSubmittedVerification = verification != null,
            isBusy = isBusy,
            listingDraftState = listingDraftState,
            onDraftListing = onDraftListing,
            onDismiss = {
                showCreateSheet = false
                onClearListingDraft()
            },
            onSave = { cat, title, desc, bio, pType, price, area, days, tags, active ->
                onSaveListing(
                    editingListing?.id,
                    profile?.displayName?.ifBlank { "HomeKazi Pro" } ?: "HomeKazi Pro",
                    cat, title, desc, bio, pType, price, area, days, tags, active,
                    verification != null
                )
                showCreateSheet = false
                onClearListingDraft()
            }
        )
    }
}

@Composable
private fun WorkerKpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), MaterialTheme.shapes.medium),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WorkerBookingActionCard(
    booking: Booking,
    onUpdateStatus: (BookingStatus) -> Unit,
    onOpenChat: () -> Unit
) {
    val status = BookingStatus.fromKey(booking.status)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), MaterialTheme.shapes.large),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(booking.serviceTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                BookingStatusPill(statusKey = booking.status)
            }
            Text("Client: ${booking.employerName} • ${formatMoney(booking.totalPrice)}", style = MaterialTheme.typography.bodyMedium)
            Text("${booking.scheduledDate} at ${booking.scheduledTime} • ${booking.serviceAddress}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenChat,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chat")
                }
                when (status) {
                    BookingStatus.PENDING -> {
                        OutlinedButton(
                            onClick = { onUpdateStatus(BookingStatus.DECLINED) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) { Text("Decline") }
                        Button(
                            onClick = { onUpdateStatus(BookingStatus.ACCEPTED) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) { Text("Accept") }
                    }
                    BookingStatus.ACCEPTED -> {
                        Button(
                            onClick = { onUpdateStatus(BookingStatus.IN_PROGRESS) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) { Text("Start Job") }
                    }
                    BookingStatus.IN_PROGRESS -> {
                        Button(
                            onClick = { onUpdateStatus(BookingStatus.COMPLETED) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) { Text("Complete Job") }
                    }
                    else -> Unit
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkerVerificationCard(
    workerName: String,
    verification: WorkerVerification?,
    isBusy: Boolean,
    onSubmitVerification: (String, String, String) -> Unit
) {
    var idType by remember { mutableStateOf(IdDocType.NATIONAL_ID) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) pickedUri = uri }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), MaterialTheme.shapes.large),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Verified, null, tint = MaterialTheme.colorScheme.primary)
                Text("Trust & ID Verification", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (verification != null) {
                Text(
                    text = "Current Status: ${verification.status.uppercase()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (verification.status == "approved") VerifiedEmerald else MaterialTheme.colorScheme.primary
                )
                if (verification.adminNotes.isNotBlank()) {
                    Text("Reviewer Note: ${verification.adminNotes}", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text(
                    text = "Upload an official ID photo to earn the Verified Pro badge and boost bookings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IdDocType.entries.forEach { t ->
                    FilterChip(
                        selected = idType == t,
                        onClick = { idType = t },
                        label = { Text(t.label) }
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Badge, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (pickedUri != null) "Change ID Image" else "Select ID Photo")
                }

                pickedUri?.let { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected ID image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(MaterialTheme.shapes.small)
                    )
                }
            }

            Button(
                onClick = {
                    val label = pickedUri?.lastPathSegment ?: "id_upload_${idType.key}"
                    onSubmitVerification(workerName, idType.key, label)
                },
                enabled = !isBusy && pickedUri != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("submit_verification_button")
            ) {
                Text(if (verification == null) "Submit for Verification" else "Resubmit Verification")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ListingEditorSheet(
    initial: ServiceListing?,
    defaultWorkerName: String,
    defaultArea: String,
    hasSubmittedVerification: Boolean,
    isBusy: Boolean,
    listingDraftState: AiActionState<AiListingDraft>,
    onDraftListing: (String, String, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        category: String,
        title: String,
        description: String,
        bio: String,
        pricingType: String,
        priceAmount: Double,
        serviceArea: String,
        availabilityDays: List<String>,
        portfolioTags: List<String>,
        active: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var category by remember { mutableStateOf(ServiceCategory.fromKey(initial?.category)) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var bio by remember { mutableStateOf(initial?.bio ?: "") }
    var pricingType by remember { mutableStateOf(PricingType.fromKey(initial?.pricingType)) }
    var priceText by remember { mutableStateOf(initial?.priceAmount?.toString() ?: "30") }
    var area by remember { mutableStateOf(initial?.serviceArea ?: defaultArea) }
    val days = remember {
        mutableStateListOf<String>().apply {
            addAll(initial?.availabilityDays ?: listOf("Mon", "Tue", "Wed", "Thu", "Fri"))
        }
    }
    var tagsText by remember { mutableStateOf(initial?.portfolioTags?.joinToString(", ") ?: "") }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var pickedPortfolioUri by remember { mutableStateOf<Uri?>(null) }
    var aiNotes by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(listingDraftState) {
        if (listingDraftState is AiActionState.Success) {
            val draft = listingDraftState.data
            if (draft.title.isNotBlank()) title = draft.title
            if (draft.description.isNotBlank()) description = draft.description
            if (draft.bio.isNotBlank()) bio = draft.bio
            priceText = draft.suggestedPrice.toString()
            if (draft.portfolioTags.isNotEmpty()) {
                tagsText = draft.portfolioTags.joinToString(", ")
            }
        }
    }

    val portfolioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) pickedPortfolioUri = uri }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "Create Service Listing" else "Edit Service Listing",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ServiceCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.displayName) }
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = aiNotes,
                        onValueChange = { aiNotes = it },
                        label = { Text("Quick notes for AI writer (optional)") },
                        placeholder = { Text("e.g., 5 yrs experience, eco supplies, apartments") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            val combinedNotes = listOf(aiNotes, description, bio)
                                .filter { it.isNotBlank() }
                                .joinToString(". ")
                            onDraftListing(category.key, combinedNotes, pricingType.key)
                        },
                        enabled = listingDraftState !is AiActionState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ai_draft_listing_button")
                    ) {
                        if (listingDraftState is AiActionState.Loading) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Drafting listing...")
                        } else {
                            Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Draft with Gemini")
                        }
                    }
                    if (listingDraftState is AiActionState.Error) {
                        Text(
                            text = listingDraftState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Service Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (min 10 chars)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Bio & Experience") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PricingType.entries.forEach { pt ->
                        FilterChip(
                            selected = pricingType == pt,
                            onClick = { pricingType = pt },
                            label = { Text(pt.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Price ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.width(110.dp)
                )
            }

            OutlinedTextField(
                value = area,
                onValueChange = { area = it },
                label = { Text("Service Area") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { d ->
                    val on = d in days
                    FilterChip(
                        selected = on,
                        onClick = {
                            if (on && days.size > 1) days.remove(d)
                            else if (!on) days.add(d)
                        },
                        label = { Text(d) }
                    )
                }
            }

            OutlinedTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                label = { Text("Portfolio Highlights (comma-separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        portfolioPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (pickedPortfolioUri != null) "Photo Selected" else "Attach Work Photo")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Active", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }

            if (err != null) {
                Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    val price = priceText.toDoubleOrNull()
                    if (title.trim().length < 3 || description.trim().length < 10) {
                        err = "Enter a valid title and description (10+ characters)."
                        return@Button
                    }
                    if (price == null || price <= 0.0) {
                        err = "Enter a valid price above 0."
                        return@Button
                    }
                    if (area.trim().length < 2) {
                        err = "Enter a valid service area."
                        return@Button
                    }
                    err = null
                    val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(6)
                    onSave(
                        category.key,
                        title.trim(),
                        description.trim(),
                        bio.trim(),
                        pricingType.key,
                        price,
                        area.trim(),
                        days.toList(),
                        tags,
                        active
                    )
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                if (isBusy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else Text(if (initial == null) "Publish Listing" else "Save Changes")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
