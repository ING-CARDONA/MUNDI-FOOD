package com.example.ui.navigation

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.data.AppUpdateDownloadState
import com.example.core.data.AppUpdateManager
import com.example.core.data.GitHubReleaseClient
import com.example.core.data.LiveMapPlace
import com.example.core.data.LocationHelper
import com.example.core.data.MundiFirestoreRepository
import com.example.core.data.OverpassPlacesClient
import com.example.core.local.CachedEstablishmentEntity
import com.example.core.local.MundiDao
import com.example.core.local.PreferencesDataStore
import com.example.core.local.RecentSearchEntity
import com.example.core.model.AppReleaseInfo
import com.example.core.model.BusinessPlan
import com.example.core.model.BusinessPlanRules
import com.example.core.model.BusinessSubscription
import com.example.core.model.activePlan
import com.example.core.model.ColombianCatalogSeed
import com.example.core.model.DaySchedule
import com.example.core.model.DiscoverFeedTab
import com.example.core.model.Establishment
import com.example.core.model.FavoriteItem
import com.example.core.model.MenuItem
import com.example.core.model.Promotion
import com.example.core.model.Reservation
import com.example.core.model.ReservationStatus
import com.example.core.model.Review
import com.example.core.model.SearchFilterState
import com.example.core.model.UiState
import com.example.core.model.UserActivity
import com.example.core.model.UserLocationState
import com.example.core.model.UserNotification
import com.example.core.model.UserProfile
import com.example.core.util.Formatters
import com.example.core.util.RecommendationEngine
import com.example.core.util.RecommendedEstablishment
import com.example.core.util.friendlyFirestoreErrorMessage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MapBoundsFilter(
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double
)

data class NearbyPlaceRadarItem(
    val id: String,
    val name: String,
    val category: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
    val isOpenNow: Boolean?, // null = horario no reportado
    val statusLabel: String,
    val statusDetail: String,
    val isRegisteredInMundiFood: Boolean,
    val phone: String? = null,
    val averagePriceCop: Long? = null,
    val establishmentId: String? = null
)

data class NearbyRadarUiState(
    val isLoading: Boolean = false,
    val items: List<NearbyPlaceRadarItem> = emptyList(),
    val openNowCount: Int = 0,
    val closedNowCount: Int = 0,
    val unknownHoursCount: Int = 0,
    val errorMessage: String? = null,
    val lastUpdatedAtMillis: Long = 0L
)

@OptIn(ExperimentalCoroutinesApi::class)
class MundiMainViewModel(
    private val repository: MundiFirestoreRepository,
    private val mundiDao: MundiDao,
    private val prefs: PreferencesDataStore,
    private val appContext: Context,
    val currentUserId: String
) : ViewModel() {

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val _locationState = MutableStateFlow(UserLocationState())
    val locationState: StateFlow<UserLocationState> = _locationState.asStateFlow()

    private val _filterState = MutableStateFlow(SearchFilterState())
    val filterState: StateFlow<SearchFilterState> = _filterState.asStateFlow()

    private val _mapBoundsFilter = MutableStateFlow<MapBoundsFilter?>(null)
    val mapBoundsFilter: StateFlow<MapBoundsFilter?> = _mapBoundsFilter.asStateFlow()

    private val _liveMapPlaces = MutableStateFlow<List<LiveMapPlace>>(emptyList())
    val liveMapPlaces: StateFlow<List<LiveMapPlace>> = _liveMapPlaces.asStateFlow()

    private val _isLoadingLivePlaces = MutableStateFlow(false)
    val isLoadingLivePlaces: StateFlow<Boolean> = _isLoadingLivePlaces.asStateFlow()

    private val _livePlacesError = MutableStateFlow<String?>(null)
    val livePlacesError: StateFlow<String?> = _livePlacesError.asStateFlow()

    private val _livePlacesUpdatedAt = MutableStateFlow(0L)

    private val _hasDismissedStartupRadar = MutableStateFlow(false)
    val hasDismissedStartupRadar: StateFlow<Boolean> = _hasDismissedStartupRadar.asStateFlow()

    private var lastLiveFetchKey: String? = null
    private var liveFetchJob: kotlinx.coroutines.Job? = null
    private var updateDownloadJob: kotlinx.coroutines.Job? = null

    val isAdmin: Boolean = repository.isCurrentUserAdmin()

    val currentVersionCode: Int = BuildConfig.VERSION_CODE
    val currentVersionName: String = BuildConfig.VERSION_NAME

    // Live release metadata stream: automatically detects newly published versions without USB
    val appRelease: StateFlow<AppReleaseInfo?> = repository.observeAppRelease(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val githubUpdateRepo: StateFlow<String> = prefs.githubUpdateRepo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PreferencesDataStore.DEFAULT_GITHUB_UPDATE_REPO)

    private val _githubLatestRelease = MutableStateFlow<AppReleaseInfo?>(null)

    private val _isFetchingGithubAdmin = MutableStateFlow(false)
    val isFetchingGithubAdmin: StateFlow<Boolean> = _isFetchingGithubAdmin.asStateFlow()

    // Combines real-time Firestore releases and GitHub Releases, selecting the highest versionCode
    val effectiveRelease: StateFlow<AppReleaseInfo?> = combine(
        appRelease,
        _githubLatestRelease
    ) { firestoreRel, githubRel ->
        selectPreferredRelease(firestoreRel, githubRel)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val isUpdateAvailable: StateFlow<Boolean> = effectiveRelease
        .map { AppUpdateManager.isUpdateAvailable(it, currentVersionCode) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateDownloadState = MutableStateFlow<AppUpdateDownloadState>(AppUpdateDownloadState.Idle)
    val updateDownloadState: StateFlow<AppUpdateDownloadState> = _updateDownloadState.asStateFlow()

    private val _dismissedUpdateVersionCode = MutableStateFlow<Long?>(null)
    val dismissedUpdateVersionCode: StateFlow<Long?> = _dismissedUpdateVersionCode.asStateFlow()

    val isOnline: StateFlow<Boolean> = observeNetworkConnectivity()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        wrapStream(repository.observeUserProfile(currentUserId), "perfil")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val isBusinessAccount: StateFlow<Boolean> = userProfileState
        .map { state -> (state as? UiState.Success)?.data?.accountType == "empresa" }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val businessSubscription: StateFlow<BusinessSubscription> =
        repository.observeBusinessSubscription(currentUserId)
            .catch { emit(BusinessSubscription(userId = currentUserId)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BusinessSubscription(userId = currentUserId))

    val activeBusinessPlan: StateFlow<BusinessPlan> = businessSubscription
        .map { it.activePlan() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BusinessPlan.GRATIS)

    val pendingBusinessSubscriptions: StateFlow<List<BusinessSubscription>> =
        repository.observePendingBusinessSubscriptions()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val favoritesState: StateFlow<UiState<List<FavoriteItem>>> =
        wrapStream(repository.observeFavorites(currentUserId), "favoritos")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val reservationsState: StateFlow<UiState<List<Reservation>>> =
        wrapStream(repository.observeReservations(currentUserId), "reservas")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<UserNotification>>> =
        wrapStream(repository.observeNotifications(currentUserId), "notificaciones")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val userReviewsState: StateFlow<UiState<List<Review>>> =
        wrapStream(repository.observeUserReviews(currentUserId), "reseñas")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val recentSearches: StateFlow<List<String>> = mundiDao.observeRecentSearches()
        .map { list -> list.map { it.queryText } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val searchRadiusKm: StateFlow<Int> = prefs.searchRadiusKm
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 15)

    private val activityStream: StateFlow<List<UserActivity>> = repository.observeActivity(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Live establishments from Firestore ONLY (no pre-registered/seeded locals)
    val allEstablishments: StateFlow<List<Establishment>> = repository.observeCloudEstablishments(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Live active promotions from Firestore ONLY
    val promotions: StateFlow<List<Promotion>> = repository.observeCloudPromotions(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Business Owner Streams (only active when user has Empresa account or Admin)
    val myBusinessEstablishmentsState: StateFlow<UiState<List<Establishment>>> =
        isBusinessAccount.flatMapLatest { isBiz ->
            if (isBiz || isAdmin) {
                wrapStream(repository.observeOwnedEstablishments(currentUserId), "mis locales")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myBusinessPromotionsState: StateFlow<UiState<List<Promotion>>> =
        isBusinessAccount.flatMapLatest { isBiz ->
            if (isBiz || isAdmin) {
                wrapStream(repository.observeOwnedPromotions(currentUserId), "mis promociones")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val businessReservationsState: StateFlow<UiState<List<Reservation>>> =
        isBusinessAccount.flatMapLatest { isBiz ->
            if (isBiz || isAdmin) {
                wrapStream(repository.observeBusinessReservations(currentUserId), "reservas recibidas")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val favoriteIds: StateFlow<Set<String>> = favoritesState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.map { it.establishmentId }.toSet()
                else -> emptySet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val unreadNotificationsCount: StateFlow<Int> = notificationsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.count { !it.readFlag }
                else -> 0
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val recommendations: StateFlow<List<RecommendedEstablishment>> = combine(
        allEstablishments,
        locationState,
        userProfileState,
        favoriteIds,
        activityStream
    ) { establishments, loc, profileState, favIds, activity ->
        val profile = (profileState as? UiState.Success)?.data
        val radius = profile?.preferredRadiusKm?.toInt() ?: searchRadiusKm.value
        RecommendationEngine.rank(
            establishments = establishments,
            location = loc,
            profile = profile,
            favoriteIds = favIds,
            recentActivity = activity,
            preferredRadiusKm = radius
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val filteredEstablishments: StateFlow<List<Establishment>> = combine(
        allEstablishments,
        filterState,
        locationState,
        recommendations,
        promotions
    ) { list, filter, loc, recs, activePromos ->
        val promoIds = activePromos.map { it.establishmentId }.toSet()
        val recIdsOrder = recs.mapIndexed { idx, item -> item.establishment.id to idx }.toMap()

        val filtered = list.filter { est ->
            val q = filter.query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                est.name.lowercase().contains(q) ||
                est.category.lowercase().contains(q) ||
                est.cuisineType.lowercase().contains(q) ||
                est.neighborhood.lowercase().contains(q) ||
                est.city.lowercase().contains(q) ||
                est.description.lowercase().contains(q) ||
                est.tags.any { it.lowercase().contains(q) } ||
                est.menuItems.any {
                    it.name.lowercase().contains(q) ||
                        it.description.lowercase().contains(q) ||
                        it.category.label.lowercase().contains(q)
                }

            val matchesCategory = filter.selectedCategory == null || est.category == filter.selectedCategory
            val distKm = Formatters.haversineMeters(loc.latitude, loc.longitude, est.latitude, est.longitude) / 1000.0
            val matchesDistance = filter.maxDistanceKm == null || distKm <= filter.maxDistanceKm
            val matchesPrice = filter.maxPriceCop == null || est.averagePriceCop <= filter.maxPriceCop
            val matchesRating = filter.minRating == null || est.rating >= filter.minRating
            val matchesOpen = !filter.openNowOnly || Formatters.computeOpenStatus(est.schedule).isOpenNow
            val matchesRes = !filter.reservationsOnly || est.supportsReservations
            val matchesWindow = Formatters.matchesTimeWindow(est.schedule, filter.preferredTimeWindow)

            val matchesFeedTab = when (filter.feedTab) {
                DiscoverFeedTab.TODOS -> true
                DiscoverFeedTab.NUEVOS -> est.newFlag
                DiscoverFeedTab.POPULARES -> est.popularFlag
                DiscoverFeedTab.RECOMENDADOS -> (recIdsOrder[est.id] ?: 99) < 6
                DiscoverFeedTab.OFERTAS -> est.id in promoIds
            }

            matchesQuery && matchesCategory && matchesDistance && matchesPrice &&
                matchesRating && matchesOpen && matchesRes && matchesWindow && matchesFeedTab
        }

        if (filter.feedTab == DiscoverFeedTab.RECOMENDADOS) {
            filtered.sortedBy { recIdsOrder[it.id] ?: 999 }
        } else {
            filtered.sortedBy {
                Formatters.haversineMeters(loc.latitude, loc.longitude, it.latitude, it.longitude)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val mapEstablishments: StateFlow<List<Establishment>> = combine(
        filteredEstablishments,
        mapBoundsFilter
    ) { list, bounds ->
        if (bounds == null) list
        else list.filter { est ->
            est.latitude in bounds.minLat..bounds.maxLat &&
                est.longitude in bounds.minLon..bounds.maxLon
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val liveStatusMetaFlow = combine(
        _isLoadingLivePlaces,
        _livePlacesError,
        _livePlacesUpdatedAt
    ) { loading, error, updatedAt -> Triple(loading, error, updatedAt) }

    val nearbyRadarState: StateFlow<NearbyRadarUiState> = combine(
        allEstablishments,
        _liveMapPlaces,
        locationState,
        liveStatusMetaFlow
    ) { registered, liveOsm, loc, meta ->
        val (loading, error, updatedAt) = meta
        val registeredItems = registered.map { est ->
            val openStatus = Formatters.computeOpenStatus(est.schedule)
            val meters = Formatters.haversineMeters(loc.latitude, loc.longitude, est.latitude, est.longitude)
            NearbyPlaceRadarItem(
                id = "mundi_${est.id}",
                name = est.name,
                category = est.category,
                subtitle = "${est.cuisineType.ifBlank { est.category }} · ${est.neighborhood.ifBlank { est.city }}",
                latitude = est.latitude,
                longitude = est.longitude,
                distanceMeters = meters,
                isOpenNow = openStatus.isOpenNow,
                statusLabel = openStatus.statusLabel,
                statusDetail = openStatus.detailLabel,
                isRegisteredInMundiFood = true,
                phone = est.phone.ifBlank { null },
                averagePriceCop = est.averagePriceCop,
                establishmentId = est.id
            )
        }

        // Deduplicate live OSM POIs that already correspond to a registered MUNDI FOOD local
        val dedupedLiveItems = liveOsm.filter { osm ->
            registered.none { est ->
                est.name.equals(osm.name, ignoreCase = true) &&
                    Formatters.haversineMeters(est.latitude, est.longitude, osm.latitude, osm.longitude) < 120.0
            }
        }.map { osm ->
            val meters = Formatters.haversineMeters(loc.latitude, loc.longitude, osm.latitude, osm.longitude)
            NearbyPlaceRadarItem(
                id = osm.id,
                name = osm.name,
                category = osm.category,
                subtitle = listOfNotNull(osm.cuisine, osm.address).joinToString(" · ")
                    .ifBlank { osm.category },
                latitude = osm.latitude,
                longitude = osm.longitude,
                distanceMeters = meters,
                isOpenNow = osm.openStatus.isOpenNow,
                statusLabel = osm.openStatus.statusLabel,
                statusDetail = osm.openStatus.detailLabel,
                isRegisteredInMundiFood = false,
                phone = osm.phone,
                averagePriceCop = null,
                establishmentId = null
            )
        }

        val combined = (registeredItems + dedupedLiveItems)
            .sortedWith(
                compareBy<NearbyPlaceRadarItem>(
                    { if (it.isRegisteredInMundiFood && it.distanceMeters <= 5000.0) 0 else 1 },
                    { if (it.isOpenNow == true) 0 else if (it.isOpenNow == false) 1 else 2 },
                    { it.distanceMeters }
                )
            )

        NearbyRadarUiState(
            isLoading = loading,
            items = combined,
            openNowCount = combined.count { it.isOpenNow == true },
            closedNowCount = combined.count { it.isOpenNow == false },
            unknownHoursCount = combined.count { it.isOpenNow == null },
            errorMessage = error,
            lastUpdatedAtMillis = updatedAt
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NearbyRadarUiState(isLoading = true))

    init {
        viewModelScope.launch {
            prefs.persistedFilters.collect { saved ->
                _filterState.value = saved.copy(query = _filterState.value.query)
            }
        }
        viewModelScope.launch {
            allEstablishments.collect { list ->
                val now = System.currentTimeMillis()
                mundiDao.replaceEstablishments(
                    list.map {
                        CachedEstablishmentEntity(
                            id = it.id,
                            name = it.name,
                            category = it.category,
                            city = it.city,
                            averagePriceCop = it.averagePriceCop,
                            rating = it.rating,
                            latitude = it.latitude,
                            longitude = it.longitude,
                            cachedAtMillis = now
                        )
                    }
                )
            }
        }
        viewModelScope.launch {
            prefs.githubUpdateRepo.distinctUntilChanged().collect { repo ->
                if (repo.isNotBlank()) {
                    checkGithubReleaseSilently(repo)
                } else {
                    _githubLatestRelease.value = null
                }
            }
        }
        refreshLocation()
    }

    fun refreshLocation() {
        viewModelScope.launch {
            val detected = LocationHelper.detectCurrentLocation(appContext)
            _locationState.value = detected
            refreshLiveNearbyPlaces(force = false)
        }
    }

    fun selectManualCity(label: String, lat: Double, lon: Double) {
        _locationState.value = _locationState.value.copy(
            latitude = lat,
            longitude = lon,
            locationLabel = label,
            isGpsActive = false
        )
        _mapBoundsFilter.value = null
        refreshLiveNearbyPlaces(force = true)
    }

    fun dismissStartupRadar() {
        _hasDismissedStartupRadar.value = true
    }

    fun refreshLiveNearbyPlaces(force: Boolean = false) {
        val loc = _locationState.value
        val radiusMeters = (searchRadiusKm.value * 1000).coerceIn(1500, 4000)
        val key = "${(loc.latitude * 100).toInt()}_${(loc.longitude * 100).toInt()}_$radiusMeters"
        if (!force && lastLiveFetchKey == key && _liveMapPlaces.value.isNotEmpty()) {
            return
        }
        lastLiveFetchKey = key
        liveFetchJob?.cancel()
        liveFetchJob = viewModelScope.launch {
            _isLoadingLivePlaces.value = true
            _livePlacesError.value = null
            val result = OverpassPlacesClient.fetchNearbyPlaces(
                lat = loc.latitude,
                lon = loc.longitude,
                radiusMeters = radiusMeters
            )
            _isLoadingLivePlaces.value = false
            result.fold(
                onSuccess = { places ->
                    _liveMapPlaces.value = places
                    _livePlacesUpdatedAt.value = System.currentTimeMillis()
                },
                onFailure = { err ->
                    _livePlacesError.value = err.localizedMessage
                        ?: "No se pudieron cargar los negocios cercanos del mapa."
                }
            )
        }
    }

    fun searchLivePlacesInBounds(bounds: MapBoundsFilter) {
        liveFetchJob?.cancel()
        liveFetchJob = viewModelScope.launch {
            _isLoadingLivePlaces.value = true
            _livePlacesError.value = null
            val result = OverpassPlacesClient.fetchPlacesInBounds(
                minLat = bounds.minLat,
                maxLat = bounds.maxLat,
                minLon = bounds.minLon,
                maxLon = bounds.maxLon
            )
            _isLoadingLivePlaces.value = false
            result.fold(
                onSuccess = { places ->
                    _liveMapPlaces.value = places
                    _livePlacesUpdatedAt.value = System.currentTimeMillis()
                },
                onFailure = { err ->
                    _livePlacesError.value = err.localizedMessage
                        ?: "No se pudieron actualizar los negocios de esta zona."
                }
            )
        }
    }

    fun updateQuery(query: String) {
        _filterState.value = _filterState.value.copy(query = query)
    }

    fun commitSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        _filterState.value = _filterState.value.copy(query = clean)
        viewModelScope.launch {
            mundiDao.insertRecentSearch(RecentSearchEntity(clean, System.currentTimeMillis()))
            repository.logActivity(kind = "SEARCH", queryText = clean)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { mundiDao.clearRecentSearches() }
    }

    fun updateFilters(transform: (SearchFilterState) -> SearchFilterState) {
        val updated = transform(_filterState.value)
        _filterState.value = updated
        viewModelScope.launch { prefs.saveFilters(updated) }
    }

    fun resetFilters() {
        val reset = SearchFilterState(query = "")
        _filterState.value = reset
        viewModelScope.launch { prefs.saveFilters(reset) }
    }

    fun updateMapBounds(bounds: MapBoundsFilter?) {
        _mapBoundsFilter.value = bounds
    }

    fun distanceLabelFor(establishment: Establishment): String {
        val loc = _locationState.value
        val meters = Formatters.haversineMeters(loc.latitude, loc.longitude, establishment.latitude, establishment.longitude)
        return Formatters.formatDistance(meters)
    }

    fun recordEstablishmentView(establishment: Establishment) {
        viewModelScope.launch {
            repository.logActivity(
                kind = "VIEW",
                establishmentId = establishment.id,
                category = establishment.category
            )
        }
    }

    fun observeReviewsFor(establishmentId: String): Flow<UiState<List<Review>>> =
        wrapStream(repository.observeReviewsForEstablishment(establishmentId), "reseñas")

    fun toggleFavorite(establishment: Establishment) {
        val isFav = establishment.id in favoriteIds.value
        viewModelScope.launch {
            repository.toggleFavorite(establishment, isFav)
                .onSuccess { added ->
                    _snackbarMessages.tryEmit(
                        if (added) "${establishment.name} guardado en favoritos"
                        else "${establishment.name} eliminado de favoritos"
                    )
                }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun submitReservation(
        establishment: Establishment,
        dateLabel: String,
        timeLabel: String,
        partySize: Int,
        notes: String?,
        onSuccess: () -> Unit
    ) {
        val notify = (userProfileState.value as? UiState.Success)?.data?.notificationsReservations ?: true
        viewModelScope.launch {
            repository.createReservation(establishment, dateLabel, timeLabel, partySize, notes, notify)
                .onSuccess {
                    _snackbarMessages.tryEmit("Solicitud enviada · Estado: Pendiente")
                    onSuccess()
                }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun cancelReservation(reservation: Reservation) {
        val notify = (userProfileState.value as? UiState.Success)?.data?.notificationsReservations ?: true
        viewModelScope.launch {
            repository.cancelReservation(reservation, notify)
                .onSuccess { _snackbarMessages.tryEmit("Reserva cancelada") }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun saveReview(
        establishment: Establishment,
        rating: Int,
        comment: String,
        photoUri: String?,
        existingReview: Review?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.upsertReview(establishment, rating, comment, photoUri, existingReview)
                .onSuccess {
                    _snackbarMessages.tryEmit(
                        if (existingReview == null) "Reseña publicada" else "Reseña actualizada"
                    )
                    onSuccess()
                }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun deleteReview(reviewId: String) {
        viewModelScope.launch {
            repository.deleteReview(reviewId)
                .onSuccess { _snackbarMessages.tryEmit("Reseña eliminada") }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun updateProfile(
        displayName: String,
        phone: String?,
        city: String?,
        bio: String?,
        preferredRadiusKm: Int,
        favoriteCategories: List<String>,
        notificationsReservations: Boolean,
        notificationsPromotions: Boolean,
        notificationsNews: Boolean
    ) {
        viewModelScope.launch {
            prefs.saveSearchRadiusKm(preferredRadiusKm)
            repository.updateUserProfile(
                displayName = displayName,
                phone = phone,
                city = city,
                bio = bio,
                preferredRadiusKm = preferredRadiusKm,
                favoriteCategories = favoriteCategories,
                notificationsReservations = notificationsReservations,
                notificationsPromotions = notificationsPromotions,
                notificationsNews = notificationsNews
            )
                .onSuccess { _snackbarMessages.tryEmit("Perfil y preferencias guardados") }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    // --- BUSINESS (EMPRESA) & ADMIN ACTIONS ---
    fun updateBusinessAccount(
        accountType: String,
        companyName: String?,
        companyNit: String?,
        companyDescription: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateBusinessAccount(accountType, companyName, companyNit, companyDescription)
                .onSuccess {
                    _snackbarMessages.tryEmit(
                        if (accountType == "empresa") "Cuenta Empresa activada correctamente"
                        else "Cambiaste a cuenta Personal"
                    )
                    onSuccess()
                }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun saveBusinessEstablishment(
        existingId: String?,
        name: String,
        description: String,
        category: String,
        cuisineType: String,
        address: String,
        neighborhood: String,
        city: String,
        latitude: Double,
        longitude: Double,
        phone: String,
        whatsapp: String?,
        averagePriceCop: Long,
        supportsReservations: Boolean,
        published: Boolean,
        coverImageUrl: String,
        schedule: List<DaySchedule> = ColombianCatalogSeed.standardWeekSchedule(),
        menuItems: List<MenuItem> = emptyList(),
        verifiedFlagForAdmin: Boolean = false,
        popularFlagForAdmin: Boolean = false,
        onSuccess: () -> Unit
    ) {
        if (existingId == null && !isAdmin) {
            val plan = activeBusinessPlan.value
            val currentCount = (myBusinessEstablishmentsState.value as? UiState.Success)?.data?.size ?: 0
            if (!BusinessPlanRules.canAddEstablishment(plan, currentCount)) {
                _snackbarMessages.tryEmit(
                    "Tu plan ${plan.label} permite ${BusinessPlanRules.limitLabel(plan.maxEstablishments)} locales. Mejora tu plan en la sección Plan."
                )
                return
            }
        }
        val companyName = (userProfileState.value as? UiState.Success)?.data?.companyName
        viewModelScope.launch {
            repository.saveBusinessEstablishment(
                existingId = existingId,
                companyName = companyName,
                name = name,
                description = description,
                category = category,
                cuisineType = cuisineType,
                address = address,
                neighborhood = neighborhood,
                city = city,
                latitude = latitude,
                longitude = longitude,
                phone = phone,
                whatsapp = whatsapp,
                averagePriceCop = averagePriceCop,
                supportsReservations = supportsReservations,
                published = published,
                coverImageUrl = coverImageUrl,
                schedule = schedule,
                menuItems = menuItems,
                verifiedFlagForAdmin = verifiedFlagForAdmin,
                popularFlagForAdmin = popularFlagForAdmin
            )
                .onSuccess {
                    _snackbarMessages.tryEmit(
                        if (existingId == null) "Establecimiento publicado" else "Cambios guardados"
                    )
                    onSuccess()
                }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun updateEstablishmentMenuAndSchedule(
        establishmentId: String,
        menuItems: List<MenuItem>,
        schedule: List<DaySchedule>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateEstablishmentMenuAndSchedule(establishmentId, menuItems, schedule)
                .onSuccess {
                    _snackbarMessages.tryEmit("Menú y horarios actualizados")
                    onSuccess()
                }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun toggleEstablishmentPublished(establishment: Establishment) {
        viewModelScope.launch {
            val next = !establishment.published
            repository.setEstablishmentPublished(establishment.id, next)
                .onSuccess {
                    _snackbarMessages.tryEmit(
                        if (next) "${establishment.name} publicado" else "${establishment.name} pausado"
                    )
                }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun deleteEstablishment(establishmentId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteEstablishment(establishmentId)
                .onSuccess {
                    _snackbarMessages.tryEmit("Establecimiento eliminado")
                    onSuccess()
                }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun createBusinessPromotion(
        establishment: Establishment,
        title: String,
        description: String,
        discountBadge: String,
        validUntilLabel: String,
        conditions: String,
        promoPriceCop: Long?,
        originalPriceCop: Long?,
        onSuccess: () -> Unit
    ) {
        if (!isAdmin) {
            val plan = activeBusinessPlan.value
            val currentCount = (myBusinessPromotionsState.value as? UiState.Success)?.data?.size ?: 0
            if (!BusinessPlanRules.canAddPromotion(plan, currentCount)) {
                _snackbarMessages.tryEmit(
                    "Tu plan ${plan.label} permite ${BusinessPlanRules.limitLabel(plan.maxPromotions)} promociones. Mejora tu plan en la sección Plan."
                )
                return
            }
        }
        viewModelScope.launch {
            repository.createBusinessPromotion(
                establishment = establishment,
                title = title,
                description = description,
                discountBadge = discountBadge,
                validUntilLabel = validUntilLabel,
                conditions = conditions,
                promoPriceCop = promoPriceCop,
                originalPriceCop = originalPriceCop
            )
                .onSuccess {
                    _snackbarMessages.tryEmit("Promoción publicada")
                    onSuccess()
                }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun deleteBusinessPromotion(promotionId: String) {
        viewModelScope.launch {
            repository.deleteBusinessPromotion(promotionId)
                .onSuccess { _snackbarMessages.tryEmit("Promoción eliminada") }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    // --- PAID BUSINESS PLANS ---
    fun requestBusinessPlan(
        plan: BusinessPlan,
        paymentReference: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.requestBusinessPlan(currentUserId, plan, paymentReference)
                .onSuccess {
                    _snackbarMessages.tryEmit(
                        if (plan == BusinessPlan.GRATIS) "Plan Gratis activado"
                        else "Solicitud de plan ${plan.label} registrada · pendiente de activación"
                    )
                    onResult(true)
                }
                .onFailure { error ->
                    _snackbarMessages.tryEmit(error.localizedMessage ?: friendlyFirestoreErrorMessage(error))
                    onResult(false)
                }
        }
    }

    fun activateBusinessPlan(
        userId: String,
        plan: BusinessPlan,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.activateBusinessPlan(userId, plan, currentUserId)
                .onSuccess {
                    _snackbarMessages.tryEmit("Plan ${plan.label} activado")
                    onResult(true)
                }
                .onFailure {
                    _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it))
                    onResult(false)
                }
        }
    }

    fun rejectBusinessPlan(userId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.rejectBusinessPlan(userId)
                .onSuccess {
                    _snackbarMessages.tryEmit("Solicitud rechazada")
                    onResult(true)
                }
                .onFailure {
                    _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it))
                    onResult(false)
                }
        }
    }

    fun manageReservationStatus(
        reservation: Reservation,
        newStatus: ReservationStatus,
        note: String?
    ) {
        viewModelScope.launch {
            repository.manageReservationStatus(reservation.userId, reservation.id, newStatus, note)
                .onSuccess { _snackbarMessages.tryEmit("Reserva marcada como ${newStatus.label}") }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    // --- IN-APP OTA UPDATE ACTIONS ---
    private fun selectPreferredRelease(
        firestoreRelease: AppReleaseInfo?,
        githubRelease: AppReleaseInfo?
    ): AppReleaseInfo? = when {
        firestoreRelease == null -> githubRelease
        githubRelease == null -> firestoreRelease
        githubRelease.latestVersionCode > firestoreRelease.latestVersionCode -> githubRelease
        else -> firestoreRelease
    }

    private suspend fun checkGithubReleaseSilently(repoSlug: String) {
        GitHubReleaseClient.fetchLatestRelease(repoSlug)
            .onSuccess { rel ->
                _githubLatestRelease.value = rel
            }
    }

    fun saveGithubUpdateRepo(
        input: String,
        onResult: (Result<String>) -> Unit = {}
    ) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            viewModelScope.launch {
                prefs.saveGithubUpdateRepo("")
                _githubLatestRelease.value = null
                _snackbarMessages.tryEmit("Repositorio de GitHub desvinculado.")
                onResult(Result.success(""))
            }
            return
        }

        val normalizedResult = GitHubReleaseClient.normalizeRepoSlug(trimmed)
        normalizedResult.fold(
            onSuccess = { slug ->
                viewModelScope.launch {
                    prefs.saveGithubUpdateRepo(slug)
                    _snackbarMessages.tryEmit("Repositorio vinculado: $slug")
                    onResult(Result.success(slug))
                    checkForAppUpdate(manual = true, repoOverride = slug)
                }
            },
            onFailure = { err ->
                onResult(Result.failure(err))
            }
        )
    }

    fun fetchGithubReleaseForAdmin(
        repoInput: String,
        onLoaded: (AppReleaseInfo) -> Unit
    ) {
        if (_isFetchingGithubAdmin.value) return
        val normalized = GitHubReleaseClient.normalizeRepoSlug(repoInput)
        val slug = normalized.getOrElse { err ->
            _snackbarMessages.tryEmit(err.localizedMessage ?: "Repositorio de GitHub inválido.")
            return
        }
        viewModelScope.launch {
            _isFetchingGithubAdmin.value = true
            val result = GitHubReleaseClient.fetchLatestRelease(slug)
            _isFetchingGithubAdmin.value = false
            result.fold(
                onSuccess = { release ->
                    _githubLatestRelease.value = release
                    if (githubUpdateRepo.value != slug) {
                        prefs.saveGithubUpdateRepo(slug)
                    }
                    _snackbarMessages.tryEmit("Release v${release.latestVersionName} cargado desde GitHub")
                    onLoaded(release)
                },
                onFailure = { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "No se pudo leer el release de GitHub.")
                }
            )
        }
    }

    fun checkForAppUpdate(manual: Boolean = true, repoOverride: String? = null) {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            val firestoreResult = repository.fetchAppReleaseOnce()
            val repoSlug = (repoOverride ?: githubUpdateRepo.value).trim()
            val githubResult = if (repoSlug.isNotEmpty()) {
                GitHubReleaseClient.fetchLatestRelease(repoSlug)
            } else {
                null
            }
            _isCheckingUpdate.value = false

            val firestoreRel = firestoreResult.getOrNull()
            val githubRel = githubResult?.getOrNull()
            if (githubResult != null && githubRel != null) {
                _githubLatestRelease.value = githubRel
            }

            val bestRelease = selectPreferredRelease(firestoreRel, githubRel)
            when {
                AppUpdateManager.isUpdateAvailable(bestRelease, currentVersionCode) && bestRelease != null -> {
                    _dismissedUpdateVersionCode.value = null
                    if (manual) {
                        val origin = if (bestRelease.id.startsWith("github_")) "GitHub" else "el servidor"
                        _snackbarMessages.tryEmit("Nueva versión desde $origin: v${bestRelease.latestVersionName}")
                    }
                }
                firestoreResult.isFailure && (githubResult == null || githubResult.isFailure) -> {
                    if (manual) {
                        val err = githubResult?.exceptionOrNull() ?: firestoreResult.exceptionOrNull()
                        val msg = if (githubResult?.isFailure == true) {
                            githubResult.exceptionOrNull()?.localizedMessage ?: "No se pudo consultar GitHub Releases."
                        } else {
                            err?.let { friendlyFirestoreErrorMessage(it) } ?: "No se pudo comprobar actualizaciones."
                        }
                        _snackbarMessages.tryEmit(msg)
                    }
                }
                manual && githubResult?.isFailure == true -> {
                    _snackbarMessages.tryEmit(
                        githubResult.exceptionOrNull()?.localizedMessage ?: "No se pudo consultar GitHub Releases."
                    )
                }
                manual -> {
                    _snackbarMessages.tryEmit("Tienes la última versión instalada (v$currentVersionName)")
                }
            }
        }
    }

    fun syncAllLiveData() {
        refreshLocation()
        refreshLiveNearbyPlaces(force = true)
        checkForAppUpdate(manual = true)
    }

    fun dismissOptionalUpdate(versionCode: Long) {
        _dismissedUpdateVersionCode.value = versionCode
    }

    fun startAppUpdateDownload(release: AppReleaseInfo) {
        if (_updateDownloadState.value is AppUpdateDownloadState.Downloading) return
        if (release.apkDownloadUrl.isBlank()) {
            _updateDownloadState.value = AppUpdateDownloadState.Error(
                "Esta versión aún no incluye un enlace directo de APK. Publica una URL HTTPS en el panel admin."
            )
            return
        }
        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _updateDownloadState.value = AppUpdateDownloadState.Downloading(
                progressFraction = null,
                downloadedMb = 0.0,
                totalMb = null
            )
            val result = AppUpdateManager.downloadApk(appContext, release) { progress ->
                _updateDownloadState.value = progress
            }
            result.fold(
                onSuccess = { apkFile ->
                    if (AppUpdateManager.canRequestPackageInstalls(appContext)) {
                        _updateDownloadState.value = AppUpdateDownloadState.ReadyToInstall(apkFile)
                        AppUpdateManager.launchApkInstaller(appContext, apkFile)
                            .onFailure { err ->
                                _updateDownloadState.value = AppUpdateDownloadState.Error(
                                    err.localizedMessage ?: "No se pudo abrir el instalador de Android."
                                )
                            }
                    } else {
                        _updateDownloadState.value = AppUpdateDownloadState.NeedsInstallPermission(apkFile)
                    }
                },
                onFailure = { err ->
                    _updateDownloadState.value = AppUpdateDownloadState.Error(
                        err.localizedMessage ?: "Error al descargar la actualización."
                    )
                }
            )
        }
    }

    fun cancelAppUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _updateDownloadState.value = AppUpdateDownloadState.Idle
    }

    fun clearUpdateDownloadState() {
        _updateDownloadState.value = AppUpdateDownloadState.Idle
    }

    fun launchPendingApkInstall() {
        val apkFile = when (val st = _updateDownloadState.value) {
            is AppUpdateDownloadState.ReadyToInstall -> st.apkFile
            is AppUpdateDownloadState.NeedsInstallPermission -> st.apkFile
            else -> return
        }
        if (!AppUpdateManager.canRequestPackageInstalls(appContext)) {
            _updateDownloadState.value = AppUpdateDownloadState.NeedsInstallPermission(apkFile)
            AppUpdateManager.openUnknownAppSourcesSettings(appContext)
                .onFailure {
                    _snackbarMessages.tryEmit("Activa 'Instalar apps desconocidas' para MUNDI FOOD en Ajustes.")
                }
            return
        }
        _updateDownloadState.value = AppUpdateDownloadState.ReadyToInstall(apkFile)
        AppUpdateManager.launchApkInstaller(appContext, apkFile)
            .onFailure { err ->
                _updateDownloadState.value = AppUpdateDownloadState.Error(
                    err.localizedMessage ?: "No se pudo abrir el instalador de Android."
                )
            }
    }

    fun retryInstallIfPermitted() {
        val st = _updateDownloadState.value
        if (st is AppUpdateDownloadState.NeedsInstallPermission &&
            AppUpdateManager.canRequestPackageInstalls(appContext)
        ) {
            _updateDownloadState.value = AppUpdateDownloadState.ReadyToInstall(st.apkFile)
            AppUpdateManager.launchApkInstaller(appContext, st.apkFile)
                .onFailure { err ->
                    _updateDownloadState.value = AppUpdateDownloadState.Error(
                        err.localizedMessage ?: "No se pudo abrir el instalador de Android."
                    )
                }
        }
    }

    fun openUpdateInBrowser(release: AppReleaseInfo) {
        val page = AppUpdateManager.OFFICIAL_SITE_URL.ifBlank { release.apkDownloadUrl }
        AppUpdateManager.openReleaseUrlInBrowser(appContext, page)
            .onFailure { err ->
                // If the download page is unreachable, fall back to the direct APK link.
                AppUpdateManager.openReleaseUrlInBrowser(appContext, release.apkDownloadUrl)
                    .onFailure {
                        _snackbarMessages.tryEmit(err.localizedMessage ?: "No se pudo abrir el enlace de descarga.")
                    }
            }
    }

    fun publishAppRelease(
        latestVersionCode: Long,
        latestVersionName: String,
        apkDownloadUrl: String,
        releaseNotes: String,
        forceUpdate: Boolean,
        sha256Checksum: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.publishAppRelease(
                latestVersionCode = latestVersionCode,
                latestVersionName = latestVersionName,
                apkDownloadUrl = apkDownloadUrl,
                releaseNotes = releaseNotes,
                forceUpdate = forceUpdate,
                sha256Checksum = sha256Checksum
            )
                .onSuccess {
                    _dismissedUpdateVersionCode.value = null
                    _snackbarMessages.tryEmit("Actualización v$latestVersionName publicada en tiempo real")
                    onSuccess()
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: friendlyFirestoreErrorMessage(err))
                }
        }
    }

    fun deleteAccountAndData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAccountAndPersonalData()
                .onSuccess {
                    prefs.clearAll()
                    mundiDao.clearRecentSearches()
                    mundiDao.clearCachedEstablishments()
                    onDone()
                }
                .onFailure { _snackbarMessages.tryEmit(friendlyFirestoreErrorMessage(it)) }
        }
    }

    private fun <T> wrapStream(flow: Flow<T>, label: String): Flow<UiState<T>> =
        flow.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error("No se pudo cargar $label: ${friendlyFirestoreErrorMessage(rootError)}"))
            }

    private fun observeNetworkConnectivity(): Flow<Boolean> = callbackFlow {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(true)
            awaitClose { }
            return@callbackFlow
        }
        val current = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ?: false
        trySend(current)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(true) }
            override fun onLost(network: Network) { trySend(false) }
        }
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(req, callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }
}
