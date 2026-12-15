package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Booking
import com.example.data.model.Review
import com.example.data.model.ServiceListing
import com.example.data.model.UiState
import com.example.data.model.VerificationStatus
import com.example.data.model.WorkerVerification
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.VerifiedBadgeChip
import com.example.ui.components.formatMoney

@Composable
fun AdminPanelScreen(
    verificationsState: UiState<List<WorkerVerification>>,
    listingsState: UiState<List<ServiceListing>>,
    bookingsState: UiState<List<Booking>>,
    reviewsState: UiState<List<Review>>,
    onReviewVerification: (workerId: String, approved: Boolean, notes: String) -> Unit,
    onUpdateListingFlags: (listingId: String, featured: Boolean, verificationStatus: String) -> Unit,
    onResolveDispute: (bookingId: String) -> Unit,
    onToggleReviewVisibility: (reviewId: String, visible: Boolean) -> Unit,
    onSeedSamplePros: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Analytics/Verify, 1=Listings, 2=Disputes/Reviews

    val verifications = (verificationsState as? UiState.Success)?.data ?: emptyList()
    val listings = (listingsState as? UiState.Success)?.data ?: emptyList()
    val bookings = (bookingsState as? UiState.Success)?.data ?: emptyList()
    val reviews = (reviewsState as? UiState.Success)?.data ?: emptyList()

    val pendingVerifications = verifications.filter { it.status == "pending" }
    val flaggedBookings = bookings.filter { it.disputeFlagged }
    val grossVolume = bookings.sumOf { it.totalPrice }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Platform Admin",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Trust, moderation & marketplace analytics",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onSeedSamplePros,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Seed Pros")
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf(
                    "Verify (${pendingVerifications.size})",
                    "Listings (${listings.size})",
                    "Disputes (${flaggedBookings.size})"
                ).forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = selectedTab == i,
                        onClick = { selectedTab = i },
                        shape = SegmentedButtonDefaults.itemShape(i, 3)
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminMetricCard("Bookings", bookings.size.toString(), Modifier.weight(1f))
                            AdminMetricCard("GMV", formatMoney(grossVolume), Modifier.weight(1f))
                            AdminMetricCard("Listings", listings.size.toString(), Modifier.weight(1f))
                        }
                    }
                    item {
                        Text(
                            text = "ID Verification Queue",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (verifications.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.AdminPanelSettings,
                                title = "No verification requests",
                                subtitle = "Worker ID submissions will appear here for approval."
                            )
                        }
                    } else {
                        items(verifications, key = { "ver_${it.workerId}" }) { v ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), MaterialTheme.shapes.large),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(v.workerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("ID Type: ${v.idType} • Ref: ${v.documentRefLabel}", style = MaterialTheme.typography.bodySmall)
                                    Text("Status: ${v.status.uppercase()}", style = MaterialTheme.typography.labelMedium)
                                    if (v.status == "pending") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { onReviewVerification(v.workerId, false, "Document unclear") },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Close, null, Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Reject")
                                            }
                                            Button(
                                                onClick = { onReviewVerification(v.workerId, true, "Verified by HomeKazi") },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Check, null, Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Approve")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    items(listings, key = { "adm_l_${it.id}" }) { l ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), MaterialTheme.shapes.large),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(l.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${l.workerName} • ${l.serviceArea}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    VerifiedBadgeChip(statusKey = l.verificationStatus)
                                }
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Star, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Featured", style = MaterialTheme.typography.bodySmall)
                                        Spacer(Modifier.width(8.dp))
                                        Switch(
                                            checked = l.featured,
                                            onCheckedChange = { onUpdateListingFlags(l.id, it, l.verificationStatus) }
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Verified, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Verified", style = MaterialTheme.typography.bodySmall)
                                        Spacer(Modifier.width(8.dp))
                                        Switch(
                                            checked = l.verificationStatus == VerificationStatus.VERIFIED.key,
                                            onCheckedChange = { checked ->
                                                val next = if (checked) VerificationStatus.VERIFIED.key else VerificationStatus.UNVERIFIED.key
                                                onUpdateListingFlags(l.id, l.featured, next)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        Text("Flagged Disputes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    if (flaggedBookings.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Flag,
                                title = "No open disputes",
                                subtitle = "Flagged bookings from employers or workers appear here."
                            )
                        }
                    } else {
                        items(flaggedBookings, key = { "disp_${it.id}" }) { b ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), MaterialTheme.shapes.large),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(b.serviceTitle, fontWeight = FontWeight.Bold)
                                    Text("${b.employerName} vs ${b.workerName}", style = MaterialTheme.typography.bodySmall)
                                    Text("Reason: ${b.disputeReason}", color = MaterialTheme.colorScheme.error)
                                    Button(
                                        onClick = { onResolveDispute(b.id) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Mark Resolved")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Review Moderation (${reviews.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(reviews, key = { "mod_rev_${it.id}" }) { r ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), MaterialTheme.shapes.medium),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${r.employerName} (${r.rating}★)", fontWeight = FontWeight.Bold)
                                    Text(r.comment, style = MaterialTheme.typography.bodySmall)
                                }
                                Switch(
                                    checked = r.visible,
                                    onCheckedChange = { onToggleReviewVisibility(r.id, it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), MaterialTheme.shapes.medium),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
