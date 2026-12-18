package com.example.ui.session

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.core.UiState
import com.example.data.ai.SafePlateAiService
import com.example.data.auth.signOutWithCredentialClear
import com.example.data.model.UserProfile
import com.example.data.repository.CatalogRepository
import com.example.data.repository.OrderRepository
import com.example.data.repository.SessionRepository
import com.example.domain.health.AnalyzedMenuItem
import com.example.domain.health.HealthRuleEngine
import com.example.ui.about.AboutSafetyScreen
import com.example.ui.admin.AdminCatalogViewModel
import com.example.ui.admin.AdminDishAssistantViewModel
import com.example.ui.admin.AdminOrdersViewModel
import com.example.ui.admin.AdminWorkspaceScreen
import com.example.ui.components.RoleBadge
import com.example.ui.components.SafePlateBrandMark
import com.example.ui.health.HealthOnboardingScreen
import com.example.ui.health.HealthProfileScreen
import com.example.ui.health.ReportErrorStrings
import com.example.ui.health.ReportExtractionViewModel
import com.example.ui.menu.DishExplanationViewModel
import com.example.ui.menu.MenuCatalogSnapshot
import com.example.ui.menu.MenuItemDetailScreen
import com.example.ui.menu.MenuScreen
import com.example.ui.menu.MenuViewModel
import com.example.ui.orders.CartAndOrdersViewModel
import com.example.ui.orders.CartCheckoutScreen
import com.example.ui.orders.MyOrdersScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_MENU = "menu"
const val ROUTE_MENU_DETAIL = "menu/{itemId}"
const val ROUTE_ORDERS = "orders"
const val ROUTE_CART = "cart"
const val ROUTE_HEALTH = "health"
const val ROUTE_ACCOUNT = "account"
const val ROUTE_ADMIN = "admin"
const val ROUTE_ABOUT = "about"

private fun menuDetailRoute(itemId: String): String = "menu/${Uri.encode(itemId)}"

private data class ShellDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedShell(
    user: FirebaseUser,
    modifier: Modifier = Modifier,
) {
    val uid = user.uid
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SessionViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SessionViewModel(
                    repository = SessionRepository(db),
                    userId = uid,
                    userEmail = user.email,
                    emailVerified = user.isEmailVerified,
                    currentUserProvider = { Firebase.auth.currentUser },
                )
            }
        },
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val adminsState by viewModel.adminsState.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var lastSnackbarIsError by remember { mutableStateOf(false) }
    LaunchedEffect(feedback) {
        feedback?.let { event ->
            lastSnackbarIsError = event.isError
            snackbarHostState.showSnackbar(event.message)
            viewModel.clearFeedback()
        }
    }

    val healthSavedMsg = stringResource(R.string.msg_health_saved)
    val healthDeletedMsg = stringResource(R.string.msg_health_deleted)

    var onboardingSkipped by rememberSaveable(uid) { mutableStateOf(false) }
    val loadedProfile = (profileState as? UiState.Success)?.data
    val shouldShowOnboarding = loadedProfile != null && loadedProfile.consentAt == null && !onboardingSkipped

    if (shouldShowOnboarding) {
        HealthOnboardingScreen(
            isSaving = isMutating,
            snackbarHostState = snackbarHostState,
            isSnackbarError = lastSnackbarIsError,
            onSave = { input ->
                viewModel.saveHealthProfile(input, healthSavedMsg) {
                    onboardingSkipped = true
                }
            },
            onSkip = { onboardingSkipped = true },
            modifier = modifier,
        )
        return
    }

    val menuViewModel: MenuViewModel = viewModel(
        key = "menu_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MenuViewModel(CatalogRepository(db))
            }
        },
    )
    val rawCatalogState by menuViewModel.catalogState.collectAsStateWithLifecycle()

    // Never evaluate dishes against an empty fallback while the user's health profile is loading
    // or failed to load — avoids flashing false "No conflicts found" badges.
    val effectiveMenuState: UiState<MenuCatalogSnapshot> = when (val pState = profileState) {
        is UiState.Loading -> UiState.Loading
        is UiState.Error -> UiState.Error(pState.message)
        is UiState.Success -> rawCatalogState
    }
    val analyzedMenuItems: List<AnalyzedMenuItem> = remember(effectiveMenuState, loadedProfile) {
        val snapshot = (effectiveMenuState as? UiState.Success)?.data ?: return@remember emptyList()
        val activeProfile = loadedProfile ?: UserProfile()
        snapshot.items.map { item ->
            AnalyzedMenuItem(
                item = item,
                analysis = HealthRuleEngine.analyze(activeProfile, item, snapshot.ingredientsById),
            )
        }
    }

    val cartOrdersViewModel: CartAndOrdersViewModel = viewModel(
        key = "orders_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CartAndOrdersViewModel(OrderRepository(db), uid)
            }
        },
    )
    val cartQuantities by cartOrdersViewModel.cartQuantities.collectAsStateWithLifecycle()
    val myOrdersState by cartOrdersViewModel.myOrdersState.collectAsStateWithLifecycle()
    val checkoutState by cartOrdersViewModel.checkoutState.collectAsStateWithLifecycle()
    val cartItemCount = remember(cartQuantities) { cartQuantities.values.sum() }

    val aiService = remember(uid) { SafePlateAiService() }
    val reportViewModel: ReportExtractionViewModel = viewModel(
        key = "report_$uid",
        factory = viewModelFactory {
            initializer { ReportExtractionViewModel(aiService) }
        },
    )
    val reportState by reportViewModel.state.collectAsStateWithLifecycle()

    val explanationViewModel: DishExplanationViewModel = viewModel(
        key = "explain_$uid",
        factory = viewModelFactory {
            initializer { DishExplanationViewModel(aiService) }
        },
    )
    val explanationStates by explanationViewModel.states.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_MENU
    val isDetailRoute = currentRoute == ROUTE_MENU_DETAIL
    val isCartRoute = currentRoute == ROUTE_CART
    val isAboutRoute = currentRoute == ROUTE_ABOUT
    val isSubRoute = isDetailRoute || isCartRoute || isAboutRoute

    // Guard against losing admin access while viewing the admin route.
    LaunchedEffect(isAdmin, currentRoute) {
        if (!isAdmin && currentRoute == ROUTE_ADMIN) {
            navController.navigate(ROUTE_MENU) {
                popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    val destinations = remember(isAdmin) {
        buildList {
            add(
                ShellDestination(
                    route = ROUTE_MENU,
                    labelRes = R.string.nav_menu,
                    selectedIcon = Icons.Rounded.RestaurantMenu,
                    unselectedIcon = Icons.Outlined.RestaurantMenu,
                    testTag = "nav_menu_tab",
                ),
            )
            add(
                ShellDestination(
                    route = ROUTE_ORDERS,
                    labelRes = R.string.nav_orders,
                    selectedIcon = Icons.Rounded.ReceiptLong,
                    unselectedIcon = Icons.Outlined.ReceiptLong,
                    testTag = "nav_orders_tab",
                ),
            )
            add(
                ShellDestination(
                    route = ROUTE_HEALTH,
                    labelRes = R.string.nav_health,
                    selectedIcon = Icons.Rounded.Favorite,
                    unselectedIcon = Icons.Outlined.FavoriteBorder,
                    testTag = "nav_health_tab",
                ),
            )
            if (isAdmin) {
                add(
                    ShellDestination(
                        route = ROUTE_ADMIN,
                        labelRes = R.string.nav_admin,
                        selectedIcon = Icons.Rounded.AdminPanelSettings,
                        unselectedIcon = Icons.Outlined.AdminPanelSettings,
                        testTag = "nav_admin_tab",
                    ),
                )
            }
            add(
                ShellDestination(
                    route = ROUTE_ACCOUNT,
                    labelRes = R.string.nav_account,
                    selectedIcon = Icons.Rounded.Person,
                    unselectedIcon = Icons.Outlined.Person,
                    testTag = "nav_account_tab",
                ),
            )
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        when {
            route == ROUTE_MENU && isDetailRoute -> navController.popBackStack(ROUTE_MENU, inclusive = false)
            route == ROUTE_ACCOUNT && isAboutRoute -> navController.popBackStack(ROUTE_ACCOUNT, inclusive = false)
            route != currentRoute -> {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    val openCart: () -> Unit = {
        if (!isCartRoute) {
            navController.navigate(ROUTE_CART) { launchSingleTop = true }
        }
    }

    var showSignOutDialog by remember { mutableStateOf(false) }

    val nameUpdatedMsg = stringResource(R.string.msg_name_updated)
    val uidCopiedMsg = stringResource(R.string.account_uid_copied)
    val adminGrantedMsg = stringResource(R.string.msg_admin_granted)
    val adminRevokedMsg = stringResource(R.string.msg_admin_revoked)
    val orderPlacedTemplate = stringResource(R.string.msg_order_placed)
    val cartLimitMsg = stringResource(R.string.msg_cart_limit_reached)
    val explainTimeoutMsg = stringResource(R.string.detail_explain_timeout)
    val explainErrorFallbackMsg = stringResource(R.string.detail_explain_error_fallback)
    val reportErrorUnreadable = stringResource(R.string.report_error_unreadable)
    val reportErrorEmpty = stringResource(R.string.report_error_empty)
    val reportErrorTooLarge = stringResource(R.string.report_error_too_large)
    val reportErrorUnsupported = stringResource(R.string.report_error_unsupported_type)
    val reportErrorTimeout = stringResource(R.string.report_error_timeout)
    val reportErrorGeneric = stringResource(R.string.report_error_generic)
    val reportErrors = remember(
        reportErrorUnreadable,
        reportErrorEmpty,
        reportErrorTooLarge,
        reportErrorUnsupported,
        reportErrorTimeout,
        reportErrorGeneric,
    ) {
        ReportErrorStrings(
            unreadable = reportErrorUnreadable,
            empty = reportErrorEmpty,
            tooLarge = reportErrorTooLarge,
            unsupportedType = reportErrorUnsupported,
            timedOut = reportErrorTimeout,
            genericFailure = reportErrorGeneric,
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val showTopRoleBadge = maxWidth >= 420.dp && !isSubRoute

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Spacer(Modifier.size(12.dp))
                    destinations.forEach { dest ->
                        val selected = currentRoute == dest.route ||
                            (dest.route == ROUTE_MENU && isDetailRoute) ||
                            (dest.route == ROUTE_ACCOUNT && isAboutRoute)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(dest.route) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(dest.labelRes),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.testTag(dest.testTag),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = if (lastSnackbarIsError) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.inverseSurface
                            },
                            contentColor = if (lastSnackbarIsError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.inverseOnSurface
                            },
                        )
                    }
                },
                topBar = {
                    val restrictionCount = remember(loadedProfile) {
                        if (loadedProfile == null) 0 else {
                            loadedProfile.conditions.size +
                                loadedProfile.allergies.size +
                                loadedProfile.diets.size +
                                loadedProfile.avoidIngredients.size
                        }
                    }
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                scrolledContainerColor = MaterialTheme.colorScheme.surface,
                                titleContentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            navigationIcon = {
                                if (isSubRoute) {
                                    IconButton(
                                        onClick = { navController.popBackStack() },
                                        modifier = Modifier.testTag("top_bar_back_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = stringResource(R.string.action_back),
                                        )
                                    }
                                }
                            },
                            title = {
                                if (isSubRoute) {
                                    val titleRes = when {
                                        isDetailRoute -> R.string.detail_title
                                        isCartRoute -> R.string.cart_title
                                        else -> R.string.about_header_title
                                    }
                                    Text(
                                        text = stringResource(titleRes),
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable(
                                                role = Role.Button,
                                                onClick = { navigateToTab(ROUTE_HEALTH) },
                                            )
                                            .padding(end = 8.dp)
                                            .testTag("top_bar_profile_header"),
                                    ) {
                                        SafePlateBrandMark(size = 32.dp)
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = stringResource(R.string.app_name),
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Icon(
                                                    imageVector = if (restrictionCount > 0) {
                                                        Icons.Rounded.VerifiedUser
                                                    } else {
                                                        Icons.Rounded.HealthAndSafety
                                                    },
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Text(
                                                    text = if (restrictionCount > 0) {
                                                        stringResource(R.string.topbar_subtitle_checked, restrictionCount)
                                                    } else {
                                                        stringResource(R.string.topbar_subtitle_setup)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            actions = {
                                if (showTopRoleBadge) {
                                    RoleBadge(isAdmin = isAdmin)
                                    Spacer(Modifier.width(4.dp))
                                }
                                if (!isCartRoute) {
                                    IconButton(
                                        onClick = openCart,
                                        modifier = Modifier.testTag("top_bar_cart_button"),
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (cartItemCount > 0) {
                                                    Badge(
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                                    ) {
                                                        Text(
                                                            text = if (cartItemCount > 99) "99+" else cartItemCount.toString(),
                                                        )
                                                    }
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ShoppingCart,
                                                contentDescription = stringResource(R.string.cart_open_cd),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { showSignOutDialog = true },
                                    modifier = Modifier.testTag("sign_out_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = stringResource(R.string.action_sign_out),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                            ) {
                                destinations.forEach { dest ->
                                    val selected = currentRoute == dest.route ||
                                        (dest.route == ROUTE_MENU && isDetailRoute) ||
                                        (dest.route == ROUTE_ACCOUNT && isAboutRoute)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(dest.route) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes),
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_MENU,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    composable(ROUTE_MENU) {
                        MenuScreen(
                            catalogState = effectiveMenuState,
                            analyzedItems = analyzedMenuItems,
                            profile = loadedProfile,
                            isAdmin = isAdmin,
                            cartQuantities = cartQuantities,
                            onRetry = {
                                if (profileState is UiState.Error) viewModel.retrySync()
                                menuViewModel.retry()
                            },
                            onOpenDish = { itemId -> navController.navigate(menuDetailRoute(itemId)) },
                            onOpenHealthProfile = { navigateToTab(ROUTE_HEALTH) },
                            onOpenAdmin = { navigateToTab(ROUTE_ADMIN) },
                            onAddToCart = { itemId ->
                                if (!cartOrdersViewModel.addToCart(itemId)) {
                                    viewModel.showInfo(cartLimitMsg)
                                }
                            },
                            onDecrementCart = cartOrdersViewModel::decrementItem,
                            onOpenCart = openCart,
                        )
                    }
                    composable(
                        route = ROUTE_MENU_DETAIL,
                        arguments = listOf(navArgument("itemId") { type = NavType.StringType }),
                    ) { entry ->
                        val encoded = entry.arguments?.getString("itemId").orEmpty()
                        val itemId = remember(encoded) { Uri.decode(encoded) }
                        MenuItemDetailScreen(
                            itemId = itemId,
                            catalogState = effectiveMenuState,
                            analyzedItems = analyzedMenuItems,
                            profile = loadedProfile,
                            cartQty = cartQuantities[itemId] ?: 0,
                            explanationStates = explanationStates,
                            onBack = { navController.popBackStack() },
                            onRetry = {
                                if (profileState is UiState.Error) viewModel.retrySync()
                                menuViewModel.retry()
                            },
                            onOpenDish = { nextId -> navController.navigate(menuDetailRoute(nextId)) },
                            onOpenHealthProfile = { navigateToTab(ROUTE_HEALTH) },
                            onAddToCart = {
                                if (!cartOrdersViewModel.addToCart(itemId)) {
                                    viewModel.showInfo(cartLimitMsg)
                                }
                            },
                            onDecrementCart = { cartOrdersViewModel.decrementItem(itemId) },
                            onOpenCart = openCart,
                            onRequestExplanation = { cacheKey, input ->
                                explanationViewModel.explain(
                                    cacheKey = cacheKey,
                                    input = input,
                                    timeoutMessage = explainTimeoutMsg,
                                    fallbackErrorMessage = explainErrorFallbackMsg,
                                )
                            },
                        )
                    }
                    composable(ROUTE_ORDERS) {
                        MyOrdersScreen(
                            ordersState = myOrdersState,
                            onRetry = cartOrdersViewModel::retryOrders,
                            onBrowseMenu = { navigateToTab(ROUTE_MENU) },
                        )
                    }
                    composable(ROUTE_CART) {
                        CartCheckoutScreen(
                            cartQuantities = cartQuantities,
                            catalogState = effectiveMenuState,
                            analyzedItems = analyzedMenuItems,
                            profile = loadedProfile,
                            checkoutState = checkoutState,
                            onIncrement = { itemId ->
                                if (!cartOrdersViewModel.addToCart(itemId)) {
                                    viewModel.showInfo(cartLimitMsg)
                                }
                            },
                            onDecrement = cartOrdersViewModel::decrementItem,
                            onRemove = cartOrdersViewModel::removeItem,
                            onClearCart = cartOrdersViewModel::clearCart,
                            onRetryCatalog = {
                                if (profileState is UiState.Error) viewModel.retrySync()
                                menuViewModel.retry()
                            },
                            onBrowseMenu = {
                                navController.navigate(ROUTE_MENU) {
                                    popUpTo(ROUTE_CART) { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            onOpenDish = { itemId -> navController.navigate(menuDetailRoute(itemId)) },
                            onPlaceOrder = { address, phone, lines, ack, seenCartWarnings ->
                                cartOrdersViewModel.placeOrder(
                                    customerName = loadedProfile?.name ?: user.displayName,
                                    address = address,
                                    phone = phone,
                                    lines = lines,
                                    warningsAcknowledged = ack,
                                    seenCartWarningCount = seenCartWarnings,
                                )
                            },
                            onOrderPlaced = { orderId ->
                                val shortCode = orderId.takeLast(6).uppercase()
                                viewModel.showInfo(orderPlacedTemplate.format(shortCode))
                                navController.navigate(ROUTE_ORDERS) {
                                    popUpTo(ROUTE_CART) { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            onClearCheckoutState = cartOrdersViewModel::clearCheckoutState,
                        )
                    }
                    composable(ROUTE_HEALTH) {
                        HealthProfileScreen(
                            profileState = profileState,
                            isMutating = isMutating,
                            reportState = reportState,
                            onRetry = viewModel::retrySync,
                            onSave = { input ->
                                viewModel.saveHealthProfile(input, healthSavedMsg)
                            },
                            onDeleteHealthData = {
                                // Keep user on the Health tab after clearing consent instead of bouncing into onboarding.
                                reportViewModel.clear()
                                onboardingSkipped = true
                                viewModel.deleteHealthData(healthDeletedMsg)
                            },
                            onReportPicked = { uri ->
                                reportViewModel.processReport(
                                    contentResolver = context.contentResolver,
                                    uri = uri,
                                    errors = reportErrors,
                                )
                            },
                            onClearReport = reportViewModel::clear,
                            onShowMessage = { msg -> viewModel.showInfo(msg) },
                        )
                    }
                    composable(ROUTE_ACCOUNT) {
                        AccountScreen(
                            userId = uid,
                            fallbackEmail = user.email.orEmpty(),
                            emailVerified = user.isEmailVerified,
                            isAdmin = isAdmin,
                            isBootstrapAdmin = viewModel.isBootstrapAdmin,
                            profileState = profileState,
                            isMutating = isMutating,
                            onRetry = viewModel::retrySync,
                            onUpdateName = { newName ->
                                viewModel.updateDisplayName(newName, nameUpdatedMsg)
                            },
                            onUidCopied = { viewModel.showInfo(uidCopiedMsg) },
                            onOpenHealthProfile = { navigateToTab(ROUTE_HEALTH) },
                            onOpenSafety = {
                                navController.navigate(ROUTE_ABOUT) { launchSingleTop = true }
                            },
                        )
                    }
                    composable(ROUTE_ADMIN) {
                        if (isAdmin) {
                            val catalogViewModel: AdminCatalogViewModel = viewModel(
                                key = "admin_catalog_$uid",
                                factory = viewModelFactory {
                                    initializer {
                                        val app = checkNotNull(this[APPLICATION_KEY]) {
                                            "APPLICATION_KEY missing from CreationExtras"
                                        }
                                        val databaseId = app.getString(R.string.firestore_database_id)
                                        val db = FirebaseFirestore.getInstance(databaseId)
                                        AdminCatalogViewModel(CatalogRepository(db))
                                    }
                                },
                            )
                            val adminOrdersViewModel: AdminOrdersViewModel = viewModel(
                                key = "admin_orders_$uid",
                                factory = viewModelFactory {
                                    initializer {
                                        val app = checkNotNull(this[APPLICATION_KEY]) {
                                            "APPLICATION_KEY missing from CreationExtras"
                                        }
                                        val databaseId = app.getString(R.string.firestore_database_id)
                                        val db = FirebaseFirestore.getInstance(databaseId)
                                        AdminOrdersViewModel(OrderRepository(db))
                                    }
                                },
                            )
                            val assistantViewModel: AdminDishAssistantViewModel = viewModel(
                                key = "admin_ai_$uid",
                                factory = viewModelFactory {
                                    initializer { AdminDishAssistantViewModel(aiService) }
                                },
                            )
                            AdminWorkspaceScreen(
                                currentUserId = uid,
                                catalogViewModel = catalogViewModel,
                                ordersViewModel = adminOrdersViewModel,
                                assistantViewModel = assistantViewModel,
                                adminsState = adminsState,
                                isSessionMutating = isMutating,
                                onRetrySession = viewModel::retrySync,
                                onGrantAdmin = { targetUid, email, label, onDone ->
                                    viewModel.grantAdmin(targetUid, email, label, adminGrantedMsg, onDone)
                                },
                                onRevokeAdmin = { targetUid ->
                                    viewModel.revokeAdmin(targetUid, adminRevokedMsg)
                                },
                                onShowMessage = { msg, isError -> viewModel.showInfo(msg, isError) },
                            )
                        }
                    }
                    composable(ROUTE_ABOUT) {
                        AboutSafetyScreen()
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.sign_out_dialog_title)) },
            text = { Text(stringResource(R.string.sign_out_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        reportViewModel.clear()
                        signOutWithCredentialClear(credentialManager, scope)
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_sign_out),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
