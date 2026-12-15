package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.IdDocType
import com.example.data.model.PricingType
import com.example.data.model.ServiceCategory
import com.example.data.model.UserRole
import com.example.viewmodel.WorkerOnboardingDraft

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialName: String,
    initialRole: UserRole,
    isBusy: Boolean,
    onRoleChanged: (UserRole) -> Unit,
    onSubmit: (
        displayName: String,
        role: UserRole,
        location: String,
        interests: List<String>,
        workerDraft: WorkerOnboardingDraft?,
        idDocType: String?,
        idDocLabel: String?
    ) -> Unit
) {
    var role by remember(initialRole) { mutableStateOf(initialRole) }
    var displayName by remember { mutableStateOf(initialName.ifBlank { "" }) }
    var location by remember { mutableStateOf("Westlands") }
    val interests = remember { mutableStateListOf(ServiceCategory.HOUSE_CLEANING.key) }

    // Worker-specific fields
    var workerCategory by remember { mutableStateOf(ServiceCategory.HOUSE_CLEANING) }
    var pricingType by remember { mutableStateOf(PricingType.HOURLY) }
    var priceText by remember { mutableStateOf("28") }
    var serviceTitle by remember { mutableStateOf("Sparkling Home Cleaning & Reset") }
    var serviceDescription by remember {
        mutableStateOf("Detailed apartment and family home cleaning using safe, eco-friendly products.")
    }
    var workerBio by remember { mutableStateOf("Reliable home care pro with attention to every detail.") }
    val selectedDays = remember { mutableStateListOf("Mon", "Tue", "Wed", "Thu", "Fri") }
    var portfolioTagInput by remember { mutableStateOf("Eco Products, Deep Kitchen Clean") }
    var selectedIdType by remember { mutableStateOf(IdDocType.NATIONAL_ID) }
    var pickedIdUri by remember { mutableStateOf<Uri?>(null) }
    var pickedPortfolioUri by remember { mutableStateOf<Uri?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val idPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) pickedIdUri = uri }

    val portfolioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) pickedPortfolioUri = uri }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Set Up Your HomeKazi Account",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Choose how you'll use HomeKazi first. You can switch between Employer and Worker anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    UserRole.entries.forEachIndexed { index, r ->
                        SegmentedButton(
                            selected = role == r,
                            onClick = {
                                role = r
                                onRoleChanged(r)
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, UserRole.entries.size),
                            modifier = Modifier.testTag("onboarding_role_${r.key}")
                        ) {
                            Text(if (r == UserRole.EMPLOYER) "Employer" else "Worker")
                        }
                    }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), MaterialTheme.shapes.large),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Full Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_name_input")
                        )

                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it },
                            label = { Text(if (role == UserRole.EMPLOYER) "Your Neighborhood / City" else "Primary Service Area") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_location_input")
                        )

                        if (role == UserRole.EMPLOYER) {
                            Text(
                                text = "Services you're interested in",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ServiceCategory.entries.forEach { cat ->
                                    val selected = cat.key in interests
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            if (selected && interests.size > 1) interests.remove(cat.key)
                                            else if (!selected) interests.add(cat.key)
                                        },
                                        label = { Text(cat.displayName) },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                                        } else null
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Your Primary Service Category",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ServiceCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = workerCategory == cat,
                                        onClick = { workerCategory = cat },
                                        label = { Text(cat.displayName) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = serviceTitle,
                                onValueChange = { serviceTitle = it },
                                label = { Text("Service Headline") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = serviceDescription,
                                onValueChange = { serviceDescription = it },
                                label = { Text("Service Description (min 10 chars)") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = workerBio,
                                onValueChange = { workerBio = it },
                                label = { Text("Short Bio & Experience") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text(
                                text = "Pricing Model & Rate (USD)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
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
                                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                    label = { Text("Price ($)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.width(110.dp)
                                )
                            }

                            Text(
                                text = "Weekly Availability",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { day ->
                                    val on = day in selectedDays
                                    FilterChip(
                                        selected = on,
                                        onClick = {
                                            if (on && selectedDays.size > 1) selectedDays.remove(day)
                                            else if (!on) selectedDays.add(day)
                                        },
                                        label = { Text(day) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = portfolioTagInput,
                                onValueChange = { portfolioTagInput = it },
                                label = { Text("Portfolio Highlights (comma-separated)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        portfolioPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (pickedPortfolioUri != null) "Portfolio Added" else "Add Portfolio Photo")
                                }
                                OutlinedButton(
                                    onClick = {
                                        idPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Badge, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (pickedIdUri != null) "ID Attached" else "Upload ID (Optional)")
                                }
                            }

                            if (pickedPortfolioUri != null || pickedIdUri != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    pickedPortfolioUri?.let { uri ->
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = "Selected portfolio photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(MaterialTheme.shapes.small)
                                        )
                                    }
                                    pickedIdUri?.let { uri ->
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = "Selected ID document",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(MaterialTheme.shapes.small)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Button(
                    onClick = {
                        val cleanName = displayName.trim()
                        val cleanLoc = location.trim()
                        if (cleanName.length < 2) {
                            errorMsg = "Please enter your name (at least 2 characters)."
                            return@Button
                        }
                        if (cleanLoc.length < 2) {
                            errorMsg = "Please enter your neighborhood or service area."
                            return@Button
                        }

                        if (role == UserRole.EMPLOYER) {
                            errorMsg = null
                            onSubmit(cleanName, role, cleanLoc, interests.toList(), null, null, null)
                        } else {
                            val price = priceText.toDoubleOrNull()
                            if (price == null || price <= 0.0) {
                                errorMsg = "Please enter a valid price greater than 0."
                                return@Button
                            }
                            if (serviceTitle.trim().length < 3 || serviceDescription.trim().length < 10) {
                                errorMsg = "Please enter a clear service headline and description (10+ characters)."
                                return@Button
                            }
                            errorMsg = null
                            val tags = portfolioTagInput
                                .split(",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .take(6)
                            val draft = WorkerOnboardingDraft(
                                category = workerCategory.key,
                                title = serviceTitle.trim(),
                                description = serviceDescription.trim(),
                                bio = workerBio.trim(),
                                pricingType = pricingType.key,
                                priceAmount = price,
                                serviceArea = cleanLoc,
                                availabilityDays = selectedDays.toList(),
                                portfolioTags = tags
                            )
                            val idLabel = pickedIdUri?.lastPathSegment ?: pickedIdUri?.toString()
                            onSubmit(
                                cleanName,
                                role,
                                cleanLoc,
                                listOf(workerCategory.key),
                                draft,
                                if (idLabel != null) selectedIdType.key else null,
                                idLabel
                            )
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("onboarding_complete_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (role == UserRole.EMPLOYER) "Start Browsing Pros" else "Publish My Listing",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
