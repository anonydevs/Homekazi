package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.AiJobEstimate
import com.example.data.model.ListingWithRating
import com.example.data.model.ServiceCategory
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarMonogram
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RatingPill
import com.example.ui.components.SkeletonListingCard
import com.example.ui.components.VerifiedBadgeChip
import com.example.ui.components.formatPriceWithUnit
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldBg
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.AiActionState
import com.example.viewmodel.ListingSortOption
import com.example.viewmodel.MarketplaceFilterState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun EmployerMarketplaceScreen(
    profile: UserProfile?,
    marketplaceState: UiState<List<ListingWithRating>>,
    filterState: MarketplaceFilterState,
    isAdmin: Boolean,
    jobEstimateState: AiActionState<AiJobEstimate>,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onToggleVerifiedOnly: () -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onSetMaxPrice: (Double?) -> Unit,
    onSetSortOption: (ListingSortOption) -> Unit,
    onClearFilters: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenListing: (String) -> Unit,
    onSeedSamplePros: () -> Unit,
    onSwitchToWorker: () -> Unit,
    onEstimateJob: (String, Bitmap?) -> Unit,
    onApplyJobEstimate: (AiJobEstimate) -> Unit,
    onClearJobEstimate: () -> Unit
) {
    val favoriteIds = profile?.favoriteWorkerIds ?: emptyList()
    var showSortMenu by remember { mutableStateOf(false) }
    var showEstimatorSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Greeting & Location Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Find Trusted Help",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = profile?.location?.ifBlank { "All Neighborhoods" } ?: "All Neighborhoods",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box {
                    OutlinedButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sort_button")
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = "Sort", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(filterState.sortBy.label, maxLines = 1)
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        ListingSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    onSetSortOption(option)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Instant Search Bar
        item {
            OutlinedTextField(
                value = filterState.query,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search cleaning, laundry, gardening, or area...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (filterState.query.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("marketplace_search_input")
            )
        }

        // Gemini AI Scope & Price Estimator Trigger Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable { showEstimatorSheet = true }
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        MaterialTheme.shapes.large
                    )
                    .testTag("open_ai_estimator_button"),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Job Estimator",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Scope & Price Estimator",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Describe your task or attach a photo for hours, cost & pro match",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Category + Quick Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterState.selectedCategory == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("All Services") },
                            modifier = Modifier.testTag("cat_chip_all")
                        )
                    }
                    items(ServiceCategory.entries) { cat ->
                        FilterChip(
                            selected = filterState.selectedCategory == cat.key,
                            onClick = {
                                onSelectCategory(if (filterState.selectedCategory == cat.key) null else cat.key)
                            },
                            label = { Text(cat.displayName) },
                            modifier = Modifier.testTag("cat_chip_${cat.key}")
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterState.verifiedOnly,
                            onClick = onToggleVerifiedOnly,
                            label = { Text("Verified Pros") },
                            leadingIcon = {
                                Icon(Icons.Default.Verified, null, Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("filter_verified_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.favoritesOnly,
                            onClick = onToggleFavoritesOnly,
                            label = { Text("Saved (${favoriteIds.size})") },
                            leadingIcon = {
                                Icon(Icons.Default.Favorite, null, Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("filter_saved_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.maxPrice == 35.0,
                            onClick = { onSetMaxPrice(if (filterState.maxPrice == 35.0) null else 35.0) },
                            label = { Text("Under $35") }
                        )
                    }
                }
            }
        }

        // Content States
        when (marketplaceState) {
            is UiState.Loading -> {
                items(3) {
                    SkeletonListingCard()
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Search,
                        title = "Couldn't load listings",
                        subtitle = marketplaceState.message
                    )
                }
            }
            is UiState.Success -> {
                val itemsList = marketplaceState.data
                if (itemsList.isEmpty()) {
                    val hasFilters = filterState.query.isNotBlank() ||
                        filterState.selectedCategory != null ||
                        filterState.verifiedOnly ||
                        filterState.favoritesOnly ||
                        filterState.maxPrice != null

                    item {
                        EmptyStateCard(
                            icon = Icons.Default.WorkOutline,
                            title = if (hasFilters) "No matching workers" else "Marketplace ready for pros",
                            subtitle = if (hasFilters) {
                                "Try clearing a filter or searching another neighborhood."
                            } else {
                                "No active worker listings are live yet. Publish your own service or load sample pros."
                            },
                            action = {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (hasFilters) {
                                        Button(
                                            onClick = onClearFilters,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Reset Filters")
                                        }
                                    } else {
                                        if (isAdmin) {
                                            Button(
                                                onClick = onSeedSamplePros,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("seed_sample_pros_button")
                                            ) {
                                                Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Populate Sample Pros")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = onSwitchToWorker,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Offer a Service")
                                        }
                                    }
                                }
                            }
                        )
                    }
                } else {
                    // Featured Carousel if unfiltered or has featured
                    val featured = itemsList.filter { it.listing.featured }
                    if (featured.isNotEmpty() && filterState.query.isBlank() && !filterState.favoritesOnly) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Featured Specialists",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(featured, key = { "feat_${it.listing.id}" }) { item ->
                                        FeaturedProCard(
                                            item = item,
                                            onClick = { onOpenListing(item.listing.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "${itemsList.size} Available ${if (itemsList.size == 1) "Pro" else "Pros"}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    items(itemsList, key = { it.listing.id }) { item ->
                        MarketplaceListingCard(
                            item = item,
                            isFavorite = item.listing.workerId in favoriteIds,
                            onToggleFavorite = { onToggleFavorite(item.listing.workerId) },
                            onClick = { onOpenListing(item.listing.id) }
                        )
                    }
                }
            }
        }
    }

    if (showEstimatorSheet) {
        AiJobEstimatorSheet(
            estimateState = jobEstimateState,
            onDismiss = {
                showEstimatorSheet = false
                onClearJobEstimate()
            },
            onEstimate = onEstimateJob,
            onApply = { estimate ->
                onApplyJobEstimate(estimate)
                showEstimatorSheet = false
                onClearJobEstimate()
            }
        )
    }
}

@Composable
private fun FeaturedProCard(
    item: ListingWithRating,
    onClick: () -> Unit
) {
    val l = item.listing
    Card(
        modifier = Modifier
            .width(250.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(999.dp), color = AmberGoldBg) {
                    Text(
                        text = "Featured",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                RatingPill(rating = item.averageRating, reviewCount = item.reviewCount)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AvatarMonogram(name = l.workerName, sizeDp = 40)
                Column {
                    Text(
                        text = l.workerName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = l.serviceArea,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = l.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatPriceWithUnit(l.priceAmount, l.pricingType),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MarketplaceListingCard(
    item: ListingWithRating,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val l = item.listing
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), MaterialTheme.shapes.large)
            .testTag("listing_card_${l.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AvatarMonogram(name = l.workerName, sizeDp = 48)
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = l.workerName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            VerifiedBadgeChip(statusKey = l.verificationStatus)
                        }
                        Text(
                            text = "${l.serviceArea} • ${l.completedJobsCount} jobs done",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("favorite_btn_${l.workerId}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Save worker",
                        tint = if (isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = l.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = l.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryBadge(categoryKey = l.category)
                    RatingPill(rating = item.averageRating, reviewCount = item.reviewCount)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = formatPriceWithUnit(l.priceAmount, l.pricingType),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiJobEstimatorSheet(
    estimateState: AiActionState<AiJobEstimate>,
    onDismiss: () -> Unit,
    onEstimate: (String, Bitmap?) -> Unit,
    onApply: (AiJobEstimate) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var promptText by remember { mutableStateOf("") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoDecodeError by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = decodeScaledBitmap(context, uri)
                if (decoded != null) {
                    selectedBitmap = decoded
                    photoDecodeError = null
                } else {
                    photoDecodeError = "Could not load selected photo."
                }
            }
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "AI Scope & Price Estimator",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Tell us what needs work or snap a room, laundry pile, or yard photo. We will estimate time, cost, and match the right category.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                label = { Text("Describe the job") },
                placeholder = { Text("e.g., 2-bedroom apartment deep clean, oven & balcony windows") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_estimator_prompt_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_estimator_pick_photo_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (selectedBitmap == null) "Attach Photo (Optional)" else "Change Photo")
                }

                if (selectedBitmap != null) {
                    Image(
                        bitmap = selectedBitmap!!.asImageBitmap(),
                        contentDescription = "Selected task photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    IconButton(
                        onClick = { selectedBitmap = null },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Remove photo")
                    }
                }
            }

            if (photoDecodeError != null) {
                Text(
                    text = photoDecodeError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = { onEstimate(promptText, selectedBitmap) },
                enabled = estimateState !is AiActionState.Loading && (promptText.isNotBlank() || selectedBitmap != null),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("ai_estimator_submit_button")
            ) {
                if (estimateState is AiActionState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Estimating...")
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Estimate & Match Pros")
                }
            }

            when (estimateState) {
                is AiActionState.Error -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = estimateState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is AiActionState.Success -> {
                    val est = estimateState.data
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                MaterialTheme.shapes.large
                            ),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryBadge(categoryKey = est.recommendedCategory)
                                Text(
                                    text = "${est.estimatedHours} hrs • ${est.estimatedPriceRange}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = VerifiedEmerald
                                )
                            }

                            if (est.checklistTasks.isNotEmpty()) {
                                HorizontalDivider()
                                Text(
                                    text = "Suggested Task Checklist",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                est.checklistTasks.forEach { task ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(16.dp)
                                        )
                                        Text(
                                            text = task,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }

                            if (est.matchingTip.isNotBlank()) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Tip: ${est.matchingTip}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = { onApply(est) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_estimator_apply_button")
                            ) {
                                Text("Filter Matching Pros & Save Notes")
                            }
                        }
                    }
                }
                else -> Unit
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private suspend fun decodeScaledBitmap(
    context: Context,
    uri: Uri,
    maxDimension: Int = 1024
): Bitmap? = withContext(Dispatchers.IO) {
    try {
        val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val longest = max(info.size.width, info.size.height)
                if (longest > maxDimension) {
                    val ratio = maxDimension.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                        (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } ?: return@withContext null

        val longest = max(rawBitmap.width, rawBitmap.height)
        if (longest <= maxDimension) {
            rawBitmap
        } else {
            val ratio = maxDimension.toFloat() / longest.toFloat()
            Bitmap.createScaledBitmap(
                rawBitmap,
                (rawBitmap.width * ratio).roundToInt().coerceAtLeast(1),
                (rawBitmap.height * ratio).roundToInt().coerceAtLeast(1),
                true
            )
        }
    } catch (_: Exception) {
        null
    }
}
