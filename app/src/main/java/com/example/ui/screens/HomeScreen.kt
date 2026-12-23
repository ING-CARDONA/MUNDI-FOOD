package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.DiscoverFeedTab
import com.example.core.model.Establishment
import com.example.core.model.Promotion
import com.example.core.util.Formatters
import com.example.ui.components.CategoryPillRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EstablishmentCard
import com.example.ui.components.FoodVisualImage
import com.example.ui.components.MundiBrandHeader
import com.example.ui.components.NavigationTravelMode
import com.example.ui.components.NearbyRadarBannerCard
import com.example.ui.components.NearbyRadarBottomSheet
import com.example.ui.components.openGoogleMapsNavigation
import com.example.ui.navigation.MundiMainViewModel

@Composable
fun HomeScreen(
    viewModel: MundiMainViewModel,
    onOpenEstablishment: (String) -> Unit,
    onOpenNotifications: () -> Unit,
    onNavigateToDiscover: () -> Unit,
    onNavigateToMaps: () -> Unit,
    onOpenBusiness: () -> Unit
) {
    val context = LocalContext.current
    val locationState by viewModel.locationState.collectAsStateWithLifecycle()
    val establishments by viewModel.allEstablishments.collectAsStateWithLifecycle()
    val promotions by viewModel.promotions.collectAsStateWithLifecycle()
    val recommendations by viewModel.recommendations.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val searchRadiusKm by viewModel.searchRadiusKm.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val nearbyRadarState by viewModel.nearbyRadarState.collectAsStateWithLifecycle()
    val hasDismissedStartupRadar by viewModel.hasDismissedStartupRadar.collectAsStateWithLifecycle()

    var showLocationMenu by remember { mutableStateOf(false) }
    var showRadarSheet by remember { mutableStateOf(false) }

    // Automatically surface nearby open-now businesses once per session after initial scan completes
    LaunchedEffect(nearbyRadarState.isLoading, nearbyRadarState.items.size, hasDismissedStartupRadar) {
        if (!hasDismissedStartupRadar && !nearbyRadarState.isLoading && nearbyRadarState.items.isNotEmpty()) {
            showRadarSheet = true
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshLocation()
    }

    val nearbyEstablishments = remember(establishments, locationState, searchRadiusKm) {
        establishments.map { est ->
            est to Formatters.haversineMeters(
                locationState.latitude,
                locationState.longitude,
                est.latitude,
                est.longitude
            )
        }.sortedBy { it.second }
            .filter { it.second <= searchRadiusKm * 1000.0 || establishments.size <= 4 }
            .take(5)
            .map { it.first }
    }

    val popularEstablishments = remember(establishments) {
        establishments.filter { it.popularFlag }.sortedByDescending { it.rating }.take(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!isOnline) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Sin conexión · Mostrando catálogo en caché local",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Header + Location + Notifications
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MundiBrandHeader()

                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge { Text(unreadCount.coerceAtMost(99).toString()) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Notificaciones"
                            )
                        }
                    }
                }

                // Location selector bar
                Box {
                    Surface(
                        onClick = { showLocationMenu = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.testTag("home_location_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${locationState.locationLabel} · Radio $searchRadiusKm km",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showLocationMenu,
                        onDismissRequest = { showLocationMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Usar ubicación GPS actual") },
                            onClick = {
                                showLocationMenu = false
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Bogotá (Zona G)") },
                            onClick = {
                                showLocationMenu = false
                                viewModel.selectManualCity("Bogotá (Zona G)", 4.6533, -74.0586)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Medellín (El Poblado)") },
                            onClick = {
                                showLocationMenu = false
                                viewModel.selectManualCity("Medellín (El Poblado)", 6.2088, -75.5666)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Cali (Granada)") },
                            onClick = {
                                showLocationMenu = false
                                viewModel.selectManualCity("Cali (Granada)", 3.4578, -76.5356)
                            }
                        )
                    }
                }

                // Main Smart Search Bar
                OutlinedTextField(
                    value = filterState.query,
                    onValueChange = { viewModel.updateQuery(it) },
                    placeholder = { Text("Buscar platos, restaurantes, cafeterías...") },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = "Buscar")
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (filterState.query.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateQuery("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Limpiar búsqueda")
                                }
                            }
                            IconButton(
                                onClick = onNavigateToDiscover,
                                modifier = Modifier.testTag("home_open_filters_button")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = "Abrir filtros")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            viewModel.commitSearch(filterState.query)
                            onNavigateToDiscover()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )

                if (recentSearches.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recentSearches.take(5)) { term ->
                            AssistChip(
                                onClick = {
                                    viewModel.commitSearch(term)
                                    onNavigateToDiscover()
                                },
                                label = { Text(term) }
                            )
                        }
                    }
                }
            }
        }

        // Signature Live Nearby Open-Now Radar Banner
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                NearbyRadarBannerCard(
                    state = nearbyRadarState,
                    locationLabel = locationState.locationLabel,
                    radiusKm = searchRadiusKm,
                    onOpenSheet = { showRadarSheet = true },
                    onOpenMap = onNavigateToMaps,
                    onRefresh = { viewModel.refreshLiveNearbyPlaces(force = true) },
                    onOpenEstablishment = onOpenEstablishment,
                    onNavigateToPlace = { item ->
                        openGoogleMapsNavigation(
                            context = context,
                            lat = item.latitude,
                            lon = item.longitude,
                            label = item.name,
                            travelMode = NavigationTravelMode.DRIVING
                        )
                    }
                )
            }
        }

        // Categories
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeaderRow(
                    title = "Categorías gastronómicas",
                    actionLabel = "Explorar",
                    onAction = onNavigateToDiscover
                )
                CategoryPillRow(
                    selectedCategory = filterState.selectedCategory,
                    onSelectCategory = { cat ->
                        viewModel.updateFilters { it.copy(selectedCategory = cat) }
                        if (cat != null) onNavigateToDiscover()
                    }
                )
            }
        }

        if (establishments.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Filled.Storefront,
                        title = "Aún no hay locales registrados en MUNDI FOOD",
                        description = "Arriba ves negocios reales cerca de ti en vivo. Si tienes un restaurante o café, publícalo aquí con tu menú y reservas.",
                        actionLabel = "Registrar mi empresa / local",
                        onAction = onOpenBusiness,
                        modifier = Modifier.testTag("home_empty_catalog_card")
                    )
                }
            }
        }

        // Personalized Recommendations
        if (recommendations.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeaderRow(
                        title = "Recomendados para ti",
                        actionLabel = "Ver todos",
                        onAction = {
                            viewModel.updateFilters { it.copy(feedTab = DiscoverFeedTab.RECOMENDADOS) }
                            onNavigateToDiscover()
                        }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(recommendations.take(5), key = { it.establishment.id }) { rec ->
                            Box(modifier = Modifier.width(296.dp)) {
                                EstablishmentCard(
                                    establishment = rec.establishment,
                                    distanceLabel = viewModel.distanceLabelFor(rec.establishment),
                                    isFavorite = rec.establishment.id in favoriteIds,
                                    reasonBadge = rec.reason,
                                    onToggleFavorite = { viewModel.toggleFavorite(rec.establishment) },
                                    onClick = { onOpenEstablishment(rec.establishment.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active Promotions & Offers
        if (promotions.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeaderRow(
                        title = "Promociones y ofertas",
                        actionLabel = "Ofertas",
                        onAction = {
                            viewModel.updateFilters { it.copy(feedTab = DiscoverFeedTab.OFERTAS) }
                            onNavigateToDiscover()
                        }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(promotions, key = { it.id }) { promo ->
                            PromotionHighlightCard(
                                promotion = promo,
                                onClick = { onOpenEstablishment(promo.establishmentId) }
                            )
                        }
                    }
                }
            }
        }

        // Nearby Establishments
        if (nearbyEstablishments.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "Establecimientos cercanos",
                    actionLabel = "Ver mapa",
                    onAction = onNavigateToMaps
                )
            }

            items(nearbyEstablishments, key = { "nearby_${it.id}" }) { est ->
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    EstablishmentCard(
                        establishment = est,
                        distanceLabel = viewModel.distanceLabelFor(est),
                        isFavorite = est.id in favoriteIds,
                        onToggleFavorite = { viewModel.toggleFavorite(est) },
                        onClick = { onOpenEstablishment(est.id) }
                    )
                }
            }
        }

        // Popular Places
        if (popularEstablishments.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeaderRow(
                        title = "Lugares populares",
                        actionLabel = "Ver más",
                        onAction = {
                            viewModel.updateFilters { it.copy(feedTab = DiscoverFeedTab.POPULARES) }
                            onNavigateToDiscover()
                        }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(popularEstablishments, key = { "pop_${it.id}" }) { est ->
                            Box(modifier = Modifier.width(284.dp)) {
                                EstablishmentCard(
                                    establishment = est,
                                    distanceLabel = viewModel.distanceLabelFor(est),
                                    isFavorite = est.id in favoriteIds,
                                    onToggleFavorite = { viewModel.toggleFavorite(est) },
                                    onClick = { onOpenEstablishment(est.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRadarSheet) {
        NearbyRadarBottomSheet(
            state = nearbyRadarState,
            locationLabel = locationState.locationLabel,
            onDismiss = {
                showRadarSheet = false
                viewModel.dismissStartupRadar()
            },
            onOpenMap = {
                showRadarSheet = false
                viewModel.dismissStartupRadar()
                onNavigateToMaps()
            },
            onRefresh = { viewModel.refreshLiveNearbyPlaces(force = true) },
            onOpenEstablishment = { id ->
                showRadarSheet = false
                viewModel.dismissStartupRadar()
                onOpenEstablishment(id)
            }
        )
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall
        )
        TextButton(
            onClick = onAction,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Text(actionLabel)
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun PromotionHighlightCard(
    promotion: Promotion,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(280.dp)
            .clickable(onClick = onClick)
            .testTag("promo_card_${promotion.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
            ) {
                FoodVisualImage(
                    imageUrl = promotion.imageUrl,
                    category = "Promociones",
                    contentDescription = promotion.title,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = MaterialTheme.colorScheme.tertiary,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalOffer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = promotion.discountBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = promotion.establishmentName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = promotion.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = promotion.validUntilLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (promotion.promoPriceCop != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = Formatters.formatCop(promotion.promoPriceCop),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                        if (promotion.originalPriceCop != null) {
                            Text(
                                text = Formatters.formatCop(promotion.originalPriceCop),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = TextDecoration.LineThrough
                            )
                        }
                    }
                }
            }
        }
    }
}
