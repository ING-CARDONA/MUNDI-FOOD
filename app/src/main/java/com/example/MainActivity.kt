package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.data.AuthManager
import com.example.core.data.MundiFirestoreRepository
import com.example.core.data.authStateFlow
import com.example.core.local.MundiRoomDatabase
import com.example.core.local.PreferencesDataStore
import com.example.core.model.UserProfile
import com.example.core.util.friendlyFirestoreErrorMessage
import com.example.ui.components.AppUpdateDialog
import com.example.ui.navigation.AdminRoute
import com.example.ui.navigation.BusinessRoute
import com.example.ui.navigation.DiscoverRoute
import com.example.ui.navigation.EstablishmentDetailRoute
import com.example.ui.navigation.FavoritesRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.MapsRoute
import com.example.ui.navigation.MundiMainViewModel
import com.example.ui.navigation.NotificationsRoute
import com.example.ui.navigation.ProfileRoute
import com.example.ui.navigation.ReservationsRoute
import com.example.ui.screens.AccountSetupScreen
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EstablishmentDetailScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MapsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReservationsScreen
import com.example.ui.theme.MundiFoodTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MundiFoodTheme {
                MundiFoodRoot()
            }
        }
    }
}

private data class BottomNavTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainTabs = listOf(
    BottomNavTab(HomeRoute, "Inicio", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavTab(MapsRoute, "Maps", Icons.Filled.Map, Icons.Outlined.Map, "nav_maps"),
    BottomNavTab(DiscoverRoute, "Descubre", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_discover"),
    BottomNavTab(FavoritesRoute, "Favoritos", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder, "nav_favorites"),
    BottomNavTab(ProfileRoute, "Perfil", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

private sealed interface ProfileGateState {
    data object Loading : ProfileGateState
    data class Error(val message: String) : ProfileGateState
    data class NeedsSetup(
        val existingProfile: UserProfile?,
        val initialAccountType: String
    ) : ProfileGateState
    data class Ready(val openBusinessPortalInitially: Boolean) : ProfileGateState
}

@Composable
fun MundiFoodRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    var selectedLoginAccountType by rememberSaveable { mutableStateOf("personal") }
    var explicitLoginChoice by rememberSaveable { mutableStateOf(false) }

    if (user == null) {
        AuthScreen(
            selectedAccountType = selectedLoginAccountType,
            onSelectAccountType = { selectedLoginAccountType = it },
            onAuthSuccess = { explicit -> explicitLoginChoice = explicit }
        )
    } else {
        key(user.uid) {
            MundiProfileGate(
                user = user,
                preferredAccountType = selectedLoginAccountType,
                explicitLoginChoice = explicitLoginChoice
            )
        }
    }
}

@Composable
private fun MundiProfileGate(
    user: FirebaseUser,
    preferredAccountType: String,
    explicitLoginChoice: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val repository = remember(context) {
        val dbId = context.getString(R.string.firestore_database_id)
        MundiFirestoreRepository(FirebaseFirestore.getInstance(dbId))
    }

    var gateState by remember { mutableStateOf<ProfileGateState>(ProfileGateState.Loading) }
    var retryCounter by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(user.uid, retryCounter) {
        gateState = ProfileGateState.Loading
        val result = repository.fetchUserProfileOnce(user.uid)
        result.fold(
            onSuccess = { profile ->
                gateState = when {
                    profile == null -> ProfileGateState.NeedsSetup(
                        existingProfile = null,
                        initialAccountType = preferredAccountType
                    )
                    explicitLoginChoice && preferredAccountType == "empresa" && profile.accountType != "empresa" ->
                        ProfileGateState.NeedsSetup(
                            existingProfile = profile,
                            initialAccountType = "empresa"
                        )
                    explicitLoginChoice && preferredAccountType == "empresa" && profile.accountType == "empresa" ->
                        ProfileGateState.Ready(openBusinessPortalInitially = true)
                    else ->
                        ProfileGateState.Ready(openBusinessPortalInitially = false)
                }
            },
            onFailure = { error ->
                gateState = ProfileGateState.Error(
                    friendlyFirestoreErrorMessage(error)
                )
            }
        )
    }

    when (val state = gateState) {
        is ProfileGateState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Preparando tu cuenta...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is ProfileGateState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "No se pudo cargar tu perfil",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(onClick = { retryCounter++ }) {
                        Text("Reintentar")
                    }
                    OutlinedButton(onClick = {
                        AuthManager.signOut(credentialManager, scope)
                    }) {
                        Text("Cerrar sesión")
                    }
                }
            }
        }

        is ProfileGateState.NeedsSetup -> {
            AccountSetupScreen(
                googleEmail = user.email.orEmpty(),
                initialDisplayName = state.existingProfile?.displayName
                    ?.ifBlank { user.displayName.orEmpty() }
                    ?: user.displayName.orEmpty(),
                initialAccountType = state.initialAccountType,
                initialCompanyName = state.existingProfile?.companyName.orEmpty(),
                initialCompanyNit = state.existingProfile?.companyNit.orEmpty(),
                initialCompanyDescription = state.existingProfile?.companyDescription.orEmpty(),
                isUpgradingExistingUser = state.existingProfile != null,
                isSaving = isSaving,
                externalError = saveError,
                onSave = { accountType, displayName, companyName, companyNit, companyDescription ->
                    saveError = null
                    isSaving = true
                    scope.launch {
                        val existing = state.existingProfile
                        val saveResult = if (existing == null) {
                            repository.createUserProfileWithType(
                                user = user,
                                accountType = accountType,
                                displayName = displayName,
                                companyName = companyName,
                                companyNit = companyNit,
                                companyDescription = companyDescription
                            )
                        } else {
                            val nameResult = repository.updateUserProfile(
                                displayName = displayName,
                                phone = existing.phone,
                                city = existing.city,
                                bio = existing.bio,
                                preferredRadiusKm = existing.preferredRadiusKm.toInt(),
                                favoriteCategories = existing.favoriteCategories,
                                notificationsReservations = existing.notificationsReservations,
                                notificationsPromotions = existing.notificationsPromotions,
                                notificationsNews = existing.notificationsNews
                            )
                            if (nameResult.isFailure) {
                                nameResult
                            } else {
                                repository.updateBusinessAccount(
                                    accountType = accountType,
                                    companyName = companyName,
                                    companyNit = companyNit,
                                    companyDescription = companyDescription
                                )
                            }
                        }
                        isSaving = false
                        saveResult.fold(
                            onSuccess = {
                                gateState = ProfileGateState.Ready(
                                    openBusinessPortalInitially = (accountType == "empresa")
                                )
                            },
                            onFailure = { error ->
                                saveError = error.localizedMessage
                                    ?: friendlyFirestoreErrorMessage(error)
                            }
                        )
                    }
                },
                onSignOut = {
                    AuthManager.signOut(credentialManager, scope)
                }
            )
        }

        is ProfileGateState.Ready -> {
            MundiAppShell(
                currentUserId = user.uid,
                startInBusinessPortal = state.openBusinessPortalInitially
            )
        }
    }
}

@Composable
fun MundiAppShell(
    currentUserId: String,
    startInBusinessPortal: Boolean = false
) {
    val viewModel: MundiMainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = MundiFirestoreRepository(db)
                val dao = MundiRoomDatabase.getInstance(app).mundiDao()
                val prefs = PreferencesDataStore(app)
                MundiMainViewModel(
                    repository = repo,
                    mundiDao = dao,
                    prefs = prefs,
                    appContext = app,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var consumedBusinessRedirect by rememberSaveable(currentUserId) { mutableStateOf(false) }

    LaunchedEffect(startInBusinessPortal) {
        if (startInBusinessPortal && !consumedBusinessRedirect) {
            consumedBusinessRedirect = true
            navController.navigate(BusinessRoute)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.retryInstallIfPermitted()
                viewModel.checkForAppUpdate(manual = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val appRelease by viewModel.effectiveRelease.collectAsStateWithLifecycle()
    val isUpdateAvailable by viewModel.isUpdateAvailable.collectAsStateWithLifecycle()
    val updateDownloadState by viewModel.updateDownloadState.collectAsStateWithLifecycle()
    val dismissedUpdateVersionCode by viewModel.dismissedUpdateVersionCode.collectAsStateWithLifecycle()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val showMainNav = mainTabs.any { tab ->
        when (tab.route) {
            is HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
            is MapsRoute -> currentDestination?.hasRoute<MapsRoute>() == true
            is DiscoverRoute -> currentDestination?.hasRoute<DiscoverRoute>() == true
            is FavoritesRoute -> currentDestination?.hasRoute<FavoritesRoute>() == true
            is ProfileRoute -> currentDestination?.hasRoute<ProfileRoute>() == true
            else -> false
        }
    }

    fun navigateToTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showMainNav && !useRail) {
                    NavigationBar(windowInsets = WindowInsets.safeDrawing) {
                        mainTabs.forEach { tab ->
                            val selected = when (tab.route) {
                                is HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                                is MapsRoute -> currentDestination?.hasRoute<MapsRoute>() == true
                                is DiscoverRoute -> currentDestination?.hasRoute<DiscoverRoute>() == true
                                is FavoritesRoute -> currentDestination?.hasRoute<FavoritesRoute>() == true
                                is ProfileRoute -> currentDestination?.hasRoute<ProfileRoute>() == true
                                else -> false
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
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
                    .consumeWindowInsets(innerPadding)
            ) {
                if (showMainNav && useRail) {
                    NavigationRail {
                        mainTabs.forEach { tab ->
                            val selected = when (tab.route) {
                                is HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                                is MapsRoute -> currentDestination?.hasRoute<MapsRoute>() == true
                                is DiscoverRoute -> currentDestination?.hasRoute<DiscoverRoute>() == true
                                is FavoritesRoute -> currentDestination?.hasRoute<FavoritesRoute>() == true
                                is ProfileRoute -> currentDestination?.hasRoute<ProfileRoute>() == true
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            viewModel = viewModel,
                            onOpenEstablishment = { id -> navController.navigate(EstablishmentDetailRoute(id)) },
                            onOpenNotifications = { navController.navigate(NotificationsRoute) },
                            onNavigateToDiscover = { navigateToTopLevel(DiscoverRoute) },
                            onNavigateToMaps = { navigateToTopLevel(MapsRoute) },
                            onOpenBusiness = { navController.navigate(BusinessRoute) }
                        )
                    }
                    composable<MapsRoute> {
                        MapsScreen(
                            viewModel = viewModel,
                            onOpenEstablishment = { id -> navController.navigate(EstablishmentDetailRoute(id)) }
                        )
                    }
                    composable<DiscoverRoute> {
                        DiscoverScreen(
                            viewModel = viewModel,
                            onOpenEstablishment = { id -> navController.navigate(EstablishmentDetailRoute(id)) },
                            onOpenBusiness = { navController.navigate(BusinessRoute) }
                        )
                    }
                    composable<FavoritesRoute> {
                        FavoritesScreen(
                            viewModel = viewModel,
                            onOpenEstablishment = { id -> navController.navigate(EstablishmentDetailRoute(id)) },
                            onNavigateToDiscover = { navigateToTopLevel(DiscoverRoute) }
                        )
                    }
                    composable<ProfileRoute> {
                        ProfileScreen(
                            viewModel = viewModel,
                            onOpenFavorites = { navigateToTopLevel(FavoritesRoute) },
                            onOpenReservations = { navController.navigate(ReservationsRoute) },
                            onOpenNotifications = { navController.navigate(NotificationsRoute) },
                            onOpenBusiness = { navController.navigate(BusinessRoute) },
                            onOpenAdmin = { navController.navigate(AdminRoute) },
                            onOpenEstablishment = { id -> navController.navigate(EstablishmentDetailRoute(id)) }
                        )
                    }
                    composable<EstablishmentDetailRoute> { entry ->
                        val route = entry.toRoute<EstablishmentDetailRoute>()
                        EstablishmentDetailScreen(
                            establishmentId = route.establishmentId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<NotificationsRoute> {
                        NotificationsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenEstablishment = { id -> navController.navigate(EstablishmentDetailRoute(id)) }
                        )
                    }
                    composable<ReservationsRoute> {
                        ReservationsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenEstablishment = { id -> navController.navigate(EstablishmentDetailRoute(id)) }
                        )
                    }
                    composable<AdminRoute> {
                        AdminScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<BusinessRoute> {
                        BusinessScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenEstablishment = { id -> navController.navigate(EstablishmentDetailRoute(id)) }
                        )
                    }
                }
            }
        }
    }

    val activeRelease = appRelease
    val shouldShowUpdateDialog = isUpdateAvailable &&
        activeRelease != null &&
        (activeRelease.forceUpdate || dismissedUpdateVersionCode != activeRelease.latestVersionCode)

    if (shouldShowUpdateDialog && activeRelease != null) {
        AppUpdateDialog(
            release = activeRelease,
            currentVersionName = viewModel.currentVersionName,
            currentVersionCode = viewModel.currentVersionCode,
            downloadState = updateDownloadState,
            onStartDownload = { viewModel.startAppUpdateDownload(activeRelease) },
            onCancelDownload = { viewModel.cancelAppUpdateDownload() },
            onInstallClick = { viewModel.launchPendingApkInstall() },
            onOpenInBrowser = { viewModel.openUpdateInBrowser(activeRelease) },
            onDismiss = { viewModel.dismissOptionalUpdate(activeRelease.latestVersionCode) }
        )
    }
}
