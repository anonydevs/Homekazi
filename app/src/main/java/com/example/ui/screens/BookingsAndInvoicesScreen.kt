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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SkeletonListingCard
import com.example.ui.components.formatMoney
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.VerifiedEmerald

@Composable
fun BookingsAndInvoicesScreen(
    currentUserId: String,
    activeRole: UserRole,
    bookingsState: UiState<List<Booking>>,
    onOpenChat: (String) -> Unit,
    onUpdateStatus: (Booking, BookingStatus) -> Unit,
    onSubmitReview: (Booking, Int, String) -> Unit,
    onFlagDispute: (String, String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Bookings, 1 = Invoices & Payments
    var statusFilter by remember { mutableStateOf<String?>(null) }
    var reviewTarget by remember { mutableStateOf<Booking?>(null) }
    var disputeTarget by remember { mutableStateOf<Booking?>(null) }
    var invoiceTarget by remember { mutableStateOf<Booking?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (activeRole == UserRole.EMPLOYER) "Your Bookings & Invoices" else "Job Bookings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Bookings", "Invoices & Payments").forEachIndexed { idx, title ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, 2)
                    ) {
                        Text(title)
                    }
                }
            }

            if (selectedTab == 0) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text("All") }
                        )
                    }
                    items(
                        listOf(
                            BookingStatus.PENDING,
                            BookingStatus.ACCEPTED,
                            BookingStatus.IN_PROGRESS,
                            BookingStatus.COMPLETED
                        )
                    ) { st ->
                        FilterChip(
                            selected = statusFilter == st.key,
                            onClick = { statusFilter = if (statusFilter == st.key) null else st.key },
                            label = { Text(st.label) }
                        )
                    }
                }
            }
        }

        when (bookingsState) {
            is UiState.Loading -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(3) { SkeletonListingCard() }
                }
            }
            is UiState.Error -> {
                Column(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Default.CalendarMonth,
                        title = "Couldn't load bookings",
                        subtitle = bookingsState.message
                    )
                }
            }
            is UiState.Success -> {
                val roleBookings = bookingsState.data.filter { b ->
                    if (activeRole == UserRole.EMPLOYER) b.employerId == currentUserId
                    else b.workerId == currentUserId
                }

                if (selectedTab == 1) {
                    InvoicesHistoryList(
                        bookings = roleBookings,
                        activeRole = activeRole,
                        onViewReceipt = { invoiceTarget = it }
                    )
                } else {
                    val filtered = roleBookings.filter { statusFilter == null || it.status == statusFilter }
                    if (filtered.isEmpty()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Default.CalendarMonth,
                                title = "No bookings yet",
                                subtitle = if (activeRole == UserRole.EMPLOYER) {
                                    "Explore verified cleaning, laundry, and landscaping pros to schedule your first service."
                                } else {
                                    "Incoming job requests from employers will appear here in real time."
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filtered, key = { it.id }) { booking ->
                                BookingCard(
                                    booking = booking,
                                    isEmployerView = booking.employerId == currentUserId && activeRole == UserRole.EMPLOYER,
                                    onOpenChat = { onOpenChat(booking.id) },
                                    onUpdateStatus = { st -> onUpdateStatus(booking, st) },
                                    onOpenReview = { reviewTarget = booking },
                                    onOpenDispute = { disputeTarget = booking },
                                    onViewInvoice = { invoiceTarget = booking }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Review Dialog
    reviewTarget?.let { booking ->
        ReviewDialog(
            booking = booking,
            onDismiss = { reviewTarget = null },
            onSubmit = { rating, comment ->
                onSubmitReview(booking, rating, comment)
                reviewTarget = null
            }
        )
    }

    // Dispute Dialog
    disputeTarget?.let { booking ->
        DisputeDialog(
            booking = booking,
            onDismiss = { disputeTarget = null },
            onSubmit = { reason ->
                onFlagDispute(booking.id, reason)
                disputeTarget = null
            }
        )
    }

    // Invoice Detail Dialog
    invoiceTarget?.let { booking ->
        InvoiceDialog(
            booking = booking,
            onDismiss = { invoiceTarget = null }
        )
    }
}

@Composable
private fun BookingCard(
    booking: Booking,
    isEmployerView: Boolean,
    onOpenChat: () -> Unit,
    onUpdateStatus: (BookingStatus) -> Unit,
    onOpenReview: () -> Unit,
    onOpenDispute: () -> Unit,
    onViewInvoice: () -> Unit
) {
    val status = BookingStatus.fromKey(booking.status)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), MaterialTheme.shapes.large)
            .testTag("booking_card_${booking.id}"),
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
                CategoryBadge(categoryKey = booking.category)
                BookingStatusPill(statusKey = booking.status)
            }

            Text(
                text = booking.serviceTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = if (isEmployerView) "Pro: ${booking.workerName}" else "Client: ${booking.employerName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "${booking.scheduledDate} at ${booking.scheduledTime} • ${booking.serviceAddress}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (booking.notes.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Text(
                        text = "Notes: ${booking.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            if (booking.disputeFlagged) {
                Text(
                    text = "Dispute Flagged: ${booking.disputeReason}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ErrorCrimson
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = formatMoney(booking.totalPrice),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${PaymentMethod.fromKey(booking.paymentMethod).label} • ${PaymentStatus.fromKey(booking.paymentStatus).label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onViewInvoice,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = onOpenChat,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chat_btn_${booking.id}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Chat")
                    }
                }
            }

            // Role-specific lifecycle actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isEmployerView) {
                    if (status == BookingStatus.PENDING) {
                        OutlinedButton(
                            onClick = { onUpdateStatus(BookingStatus.CANCELLED) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                    if (status == BookingStatus.COMPLETED && !booking.reviewed) {
                        Button(
                            onClick = onOpenReview,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("rate_btn_${booking.id}")
                        ) {
                            Icon(Icons.Default.Star, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Rate & Review")
                        }
                    }
                    if (!booking.disputeFlagged && (status == BookingStatus.IN_PROGRESS || status == BookingStatus.COMPLETED)) {
                        TextButton(
                            onClick = onOpenDispute,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Flag, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Report Issue")
                        }
                    }
                } else {
                    when (status) {
                        BookingStatus.PENDING -> {
                            OutlinedButton(
                                onClick = { onUpdateStatus(BookingStatus.DECLINED) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Decline")
                            }
                            Button(
                                onClick = { onUpdateStatus(BookingStatus.ACCEPTED) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Accept Job")
                            }
                        }
                        BookingStatus.ACCEPTED -> {
                            Button(
                                onClick = { onUpdateStatus(BookingStatus.IN_PROGRESS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Start Job")
                            }
                        }
                        BookingStatus.IN_PROGRESS -> {
                            Button(
                                onClick = { onUpdateStatus(BookingStatus.COMPLETED) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Mark Completed")
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoicesHistoryList(
    bookings: List<Booking>,
    activeRole: UserRole,
    onViewReceipt: (Booking) -> Unit
) {
    val totalAmount = bookings
        .filter { it.status != BookingStatus.CANCELLED.key && it.status != BookingStatus.DECLINED.key }
        .sumOf { it.totalPrice }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (activeRole == UserRole.EMPLOYER) "Total Spend" else "Total Booked Value",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = formatMoney(totalAmount),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "${bookings.size} total transactions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        if (bookings.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "No invoices yet",
                    subtitle = "Receipts for your bookings will appear here automatically."
                )
            }
        } else {
            items(bookings, key = { "inv_${it.id}" }) { b ->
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
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(b.serviceTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${b.scheduledDate} • ${PaymentMethod.fromKey(b.paymentMethod).label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "INV-${b.id.take(6).uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatMoney(b.totalPrice),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = VerifiedEmerald
                            )
                            TextButton(onClick = { onViewReceipt(b) }) {
                                Text("Receipt")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewDialog(
    booking: Booking,
    onDismiss: () -> Unit,
    onSubmit: (Int, String) -> Unit
) {
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate ${booking.workerName}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("How was your ${booking.serviceTitle} service?")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { star ->
                        IconButton(
                            onClick = { rating = star },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Default.Star else Icons.Default.StarOutline,
                                contentDescription = "$star stars",
                                tint = AmberGold,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Share your feedback") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(rating, comment.ifBlank { "Great service!" }) }
            ) {
                Text("Submit Review")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DisputeDialog(
    booking: Booking,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report an Issue", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Describe what went wrong with ${booking.serviceTitle}. Our admin team will review.")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Issue details") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (reason.trim().length >= 4) onSubmit(reason.trim()) },
                enabled = reason.trim().length >= 4
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun InvoiceDialog(
    booking: Booking,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invoice #${booking.id.take(8).uppercase()}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Service: ${booking.serviceTitle}", fontWeight = FontWeight.SemiBold)
                Text("Worker: ${booking.workerName}")
                Text("Client: ${booking.employerName}")
                Text("Schedule: ${booking.scheduledDate} at ${booking.scheduledTime}")
                Text("Address: ${booking.serviceAddress}")
                HorizontalDivider()
                Text("Payment Method: ${PaymentMethod.fromKey(booking.paymentMethod).label}")
                Text("Payment Status: ${PaymentStatus.fromKey(booking.paymentStatus).label}")
                Text(
                    text = "Total: ${formatMoney(booking.totalPrice)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        }
    )
}
