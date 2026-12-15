package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.firebase.HomeKaziAiRepository
import com.example.data.firebase.HomeKaziRepository
import com.example.data.firebase.configureAppCheck
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.BookingChatScreen
import com.example.ui.screens.BookingsAndInvoicesScreen
import com.example.ui.screens.EmployerMarketplaceScreen
import com.example.ui.screens.LandingAuthScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.WorkerDashboardScreen
import com.example.ui.screens.WorkerProfileAndBookingScreen
import com.example.ui.theme.HomeKaziTheme
import com.example.viewmodel.HomeKaziViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_DISCOVER = "discover"
private const val ROUTE_BOOKINGS = "bookings"
private const val ROUTE_WORKER_STUDIO = "worker_studio"
private const val ROUTE_ADMIN = "admin"
private const val ROUTE_PROFILE = "profile"
private const val ROUTE_WORKER_DETAIL = "worker_detail/{listingId}"
private const val ROUTE_CHAT = "chat/{bookingId}"

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            HomeKaziAppRoot()
        }
    }
}

@Composable
fun HomeKaziAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var preferredRole by rememberSaveable { mutableStateOf(UserRole.EMPLOYER) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        HomeKaziTheme(isWorkerMode = preferredRole == UserRole.WORKER) {
            LandingAuthScreen(
                selectedRole = preferredRole,
                onRoleSelected = { preferredRole = it },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        key(user.uid) {
            val viewModel: HomeKaziViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        HomeKaziViewModel(
                            repository = HomeKaziRepository(db),
                            aiRepository = HomeKaziAiRepository(),
                            currentUserId = user.uid,
                            userEmail = user.email,
                            userDisplayName = user.displayName
                        )
                    }
                }
            )
            AuthenticatedHomeKaziShell(
                viewModel = viewModel,
                initialPreferredRole = preferredRole,
                onUpdatePreferredRole = { preferredRole = it },
                onSignOut = {
                    signOutUser(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedHomeKaziShell(
    viewModel: HomeKaziViewModel,
    initialPreferredRole: UserRole,
    onUpdatePreferredRole: (UserRole) -> Unit,
    onSignOut: () -> Unit
) {
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val marketplaceState by viewModel.filteredMarketplaceState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()
    val myBookingsState by viewModel.myBookingsState.collectAsStateWithLifecycle()
    val publicReviewsState by viewModel.publicReviewsState.collectAsStateWithLifecycle()
    val myVerificationState by viewModel.myVerificationState.collectAsStateWithLifecycle()
    val chatMessagesState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val adminVerificationsState by viewModel.adminVerificationsState.collectAsStateWithLifecycle()
    val adminListingsState by viewModel.adminListingsState.collectAsStateWithLifecycle()
    val adminBookingsState by viewModel.adminBookingsState.collectAsStateWithLifecycle()
    val adminReviewsState by viewModel.adminReviewsState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val jobEstimateState by viewModel.jobEstimateState.collectAsStateWithLifecycle()
    val suggestedBookingNotes by viewModel.suggestedBookingNotes.collectAsStateWithLifecycle()
    val listingDraftState by viewModel.listingDraftState.collectAsStateWithLifecycle()
    val chatDraftState by viewModel.chatDraftState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val profile: UserProfile? = (profileState as? UiState.Success)?.data
    val activeRole = if (profile != null) UserRole.fromKey(profile.activeRole) else initialPreferredRole

    HomeKaziTheme(isWorkerMode = activeRole == UserRole.WORKER) {
        when (profileState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                // Allow recovery into onboarding or sign out if profile load fails
                OnboardingScreen(
                    initialName = viewModel.userDisplayName ?: "",
                    initialRole = initialPreferredRole,
                    isBusy = isBusy,
                    onRoleChanged = onUpdatePreferredRole,
                    onSubmit = { name, role, location, interests, draft, idType, idLabel ->
                        viewModel.completeOnboarding(
                            displayName = name,
                            role = role,
                            location = location,
                            interests = interests,
                            workerListingDraft = draft,
                            idDocType = idType,
                            idDocLabel = idLabel
                        )
                    }
                )
            }
            is UiState.Success -> {
                if (profile == null || !profile.onboardingDone) {
                    OnboardingScreen(
                        initialName = profile?.displayName?.ifBlank { viewModel.userDisplayName ?: "" }
                            ?: viewModel.userDisplayName ?: "",
                        initialRole = activeRole,
                        isBusy = isBusy,
                        onRoleChanged = onUpdatePreferredRole,
                        onSubmit = { name, role, location, interests, draft, idType, idLabel ->
                            viewModel.completeOnboarding(
                                displayName = name,
                                role = role,
                                location = location,
                                interests = interests,
                                workerListingDraft = draft,
                                idDocType = idType,
                                idDocLabel = idLabel
                            )
                        }
                    )
                } else {
                    val navController = rememberNavController()
                    val backStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = backStackEntry?.destination?.route

                    val tabs = remember(activeRole, viewModel.isAdmin) {
                        buildList {
                            if (activeRole == UserRole.EMPLOYER) {
                                add(NavTabItem(ROUTE_DISCOVER, "Explore", Icons.Filled.Search, Icons.Outlined.Search))
                                add(NavTabItem(ROUTE_BOOKINGS, "Bookings", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth))
                            } else {
                                add(NavTabItem(ROUTE_WORKER_STUDIO, "Studio", Icons.Filled.Work, Icons.Outlined.WorkOutline))
                                add(NavTabItem(ROUTE_DISCOVER, "Browse", Icons.Filled.Search, Icons.Outlined.Search))
                                add(NavTabItem(ROUTE_BOOKINGS, "Jobs", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth))
                            }
                            if (viewModel.isAdmin) {
                                add(NavTabItem(ROUTE_ADMIN, "Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings))
                            }
                            add(NavTabItem(ROUTE_PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person))
                        }
                    }

                    val startDestination = if (activeRole == UserRole.WORKER) ROUTE_WORKER_STUDIO else ROUTE_DISCOVER
                    val showChromeNav = tabs.any { it.route == currentRoute }

                    // Automatically navigate to role start destination when role changes
                    LaunchedEffect(activeRole) {
                        val target = if (activeRole == UserRole.WORKER) ROUTE_WORKER_STUDIO else ROUTE_DISCOVER
                        if (currentRoute != null && currentRoute in tabs.map { it.route } && currentRoute != ROUTE_PROFILE) {
                            navController.navigate(target) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 700.dp

                        Scaffold(
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                if (showChromeNav && !useRail) {
                                    NavigationBar {
                                        tabs.forEach { tab ->
                                            val selected = currentRoute == tab.route
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = {
                                                    navController.navigate(tab.route) {
                                                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label) }
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (showChromeNav && useRail) {
                                    NavigationRail(modifier = Modifier.statusBarsPadding()) {
                                        tabs.forEach { tab ->
                                            val selected = currentRoute == tab.route
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = {
                                                    navController.navigate(tab.route) {
                                                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label) }
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .let { if (showChromeNav) it.statusBarsPadding() else it }
                                ) {
                                    NavHost(
                                        navController = navController,
                                        startDestination = startDestination
                                    ) {
                                        composable(ROUTE_DISCOVER) {
                                            EmployerMarketplaceScreen(
                                                profile = profile,
                                                marketplaceState = marketplaceState,
                                                filterState = filterState,
                                                isAdmin = viewModel.isAdmin,
                                                jobEstimateState = jobEstimateState,
                                                onSearchQueryChange = viewModel::updateSearchQuery,
                                                onSelectCategory = viewModel::selectCategory,
                                                onToggleVerifiedOnly = viewModel::toggleVerifiedOnly,
                                                onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
                                                onSetMaxPrice = viewModel::setMaxPrice,
                                                onSetSortOption = viewModel::setSortOption,
                                                onClearFilters = viewModel::clearFilters,
                                                onToggleFavorite = { workerId ->
                                                    viewModel.toggleFavoriteWorker(workerId, profile.favoriteWorkerIds)
                                                },
                                                onOpenListing = { listingId ->
                                                    navController.navigate("worker_detail/$listingId")
                                                },
                                                onSeedSamplePros = viewModel::adminSeedSampleMarketplace,
                                                onSwitchToWorker = { viewModel.switchRole(UserRole.WORKER) },
                                                onEstimateJob = viewModel::estimateHomeJob,
                                                onApplyJobEstimate = viewModel::applyJobEstimate,
                                                onClearJobEstimate = viewModel::clearJobEstimate
                                            )
                                        }

                                        composable(ROUTE_BOOKINGS) {
                                            BookingsAndInvoicesScreen(
                                                currentUserId = viewModel.currentUserId,
                                                activeRole = activeRole,
                                                bookingsState = myBookingsState,
                                                onOpenChat = { bookingId ->
                                                    navController.navigate("chat/$bookingId")
                                                },
                                                onUpdateStatus = viewModel::updateBookingStatus,
                                                onSubmitReview = { booking, rating, comment ->
                                                    viewModel.submitReview(
                                                        booking = booking,
                                                        employerName = profile.displayName,
                                                        rating = rating,
                                                        comment = comment
                                                    )
                                                },
                                                onFlagDispute = viewModel::flagDispute
                                            )
                                        }

                                        composable(ROUTE_WORKER_STUDIO) {
                                            WorkerDashboardScreen(
                                                currentUserId = viewModel.currentUserId,
                                                profile = profile,
                                                myListingsState = myListingsState,
                                                myBookingsState = myBookingsState,
                                                publicReviewsState = publicReviewsState,
                                                verificationState = myVerificationState,
                                                isBusy = isBusy,
                                                listingDraftState = listingDraftState,
                                                onSaveListing = { id, wName, cat, title, desc, bio, pType, price, area, days, tags, active, hasVer ->
                                                    viewModel.saveServiceListing(
                                                        listingId = id,
                                                        workerName = wName,
                                                        category = cat,
                                                        title = title,
                                                        description = desc,
                                                        bio = bio,
                                                        pricingType = pType,
                                                        priceAmount = price,
                                                        serviceArea = area,
                                                        availabilityDays = days,
                                                        portfolioTags = tags,
                                                        active = active,
                                                        hasSubmittedVerification = hasVer
                                                    )
                                                },
                                                onUpdateBookingStatus = viewModel::updateBookingStatus,
                                                onOpenChat = { bookingId ->
                                                    navController.navigate("chat/$bookingId")
                                                },
                                                onSubmitVerification = viewModel::submitVerification,
                                                onDraftListing = viewModel::draftWorkerListing,
                                                onClearListingDraft = viewModel::clearListingDraft
                                            )
                                        }

                                        composable(ROUTE_ADMIN) {
                                            AdminPanelScreen(
                                                verificationsState = adminVerificationsState,
                                                listingsState = adminListingsState,
                                                bookingsState = adminBookingsState,
                                                reviewsState = adminReviewsState,
                                                onReviewVerification = viewModel::adminReviewVerification,
                                                onUpdateListingFlags = viewModel::adminUpdateListingFlags,
                                                onResolveDispute = viewModel::adminResolveDispute,
                                                onToggleReviewVisibility = viewModel::adminToggleReviewVisibility,
                                                onSeedSamplePros = viewModel::adminSeedSampleMarketplace
                                            )
                                        }

                                        composable(ROUTE_PROFILE) {
                                            ProfileSettingsScreen(
                                                profile = profile,
                                                userEmail = viewModel.userEmail,
                                                activeRole = activeRole,
                                                isAdmin = viewModel.isAdmin,
                                                onSwitchRole = viewModel::switchRole,
                                                onSaveProfile = { newName, newLoc ->
                                                    viewModel.updateProfileLocation(
                                                        displayName = newName,
                                                        location = newLoc,
                                                        currentRole = profile.activeRole,
                                                        interests = profile.serviceInterests
                                                    )
                                                },
                                                onSignOut = onSignOut
                                            )
                                        }

                                        composable(
                                            route = ROUTE_WORKER_DETAIL,
                                            arguments = listOf(navArgument("listingId") { type = NavType.StringType })
                                        ) { entry ->
                                            val listingId = entry.arguments?.getString("listingId").orEmpty()
                                            val item = (marketplaceState as? UiState.Success)?.data
                                                ?.firstOrNull { it.listing.id == listingId }
                                            WorkerProfileAndBookingScreen(
                                                item = item,
                                                currentUserId = viewModel.currentUserId,
                                                defaultAddress = profile.location,
                                                prefilledNotes = suggestedBookingNotes,
                                                isFavorite = item?.listing?.workerId in profile.favoriteWorkerIds,
                                                isBusy = isBusy,
                                                onBack = { navController.popBackStack() },
                                                onToggleFavorite = { workerId ->
                                                    viewModel.toggleFavoriteWorker(workerId, profile.favoriteWorkerIds)
                                                },
                                                onConfirmBooking = { listing, date, time, addr, notes, total, method ->
                                                    viewModel.createBooking(
                                                        employerName = profile.displayName,
                                                        listing = listing,
                                                        scheduledDate = date,
                                                        scheduledTime = time,
                                                        serviceAddress = addr,
                                                        notes = notes,
                                                        totalPrice = total,
                                                        paymentMethod = method
                                                    ) {
                                                        navController.navigate(ROUTE_BOOKINGS) {
                                                            popUpTo(ROUTE_DISCOVER)
                                                            launchSingleTop = true
                                                        }
                                                    }
                                                }
                                            )
                                        }

                                        composable(
                                            route = ROUTE_CHAT,
                                            arguments = listOf(navArgument("bookingId") { type = NavType.StringType })
                                        ) { entry ->
                                            val bookingId = entry.arguments?.getString("bookingId").orEmpty()
                                            LaunchedEffect(bookingId) {
                                                viewModel.setActiveChatBooking(bookingId)
                                            }
                                            val booking = (myBookingsState as? UiState.Success)?.data
                                                ?.firstOrNull { it.id == bookingId }
                                            BookingChatScreen(
                                                booking = booking,
                                                currentUserId = viewModel.currentUserId,
                                                currentUserName = profile.displayName,
                                                messagesState = chatMessagesState,
                                                chatDraftState = chatDraftState,
                                                onBack = {
                                                    viewModel.setActiveChatBooking(null)
                                                    navController.popBackStack()
                                                },
                                                onSendMessage = viewModel::sendChatMessage,
                                                onDraftAiReply = viewModel::draftChatReply,
                                                onClearChatDraft = viewModel::clearChatDraft
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
