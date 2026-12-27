package com.example.ui.screens

import android.Manifest
import android.graphics.DashPathEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.data.LiveMapPlace
import com.example.core.model.Establishment
import com.example.core.util.Formatters
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EstablishmentCard
import com.example.ui.components.MapMarkers
import com.example.ui.components.NavigationTravelMode
import com.example.ui.components.OpenStatusChip
import com.example.ui.components.RadarOpenStatusPill
import com.example.ui.components.openGoogleMapsNavigation
import com.example.ui.components.openPhoneDialer
import com.example.ui.navigation.MapBoundsFilter
import com.example.ui.navigation.MundiMainViewModel
import com.example.ui.theme.MundiEmeraldDeep
import com.example.ui.theme.MundiEmeraldPrimary
import com.example.ui.theme.MundiStarGold
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

private val OsmStandard2026TileSource = object : OnlineTileSourceBase(
    "OSMStandard2026",
    0,
    20,
    256,
    ".png",
    arrayOf("https://tile.openstreetmap.org/")
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "${baseUrl}${z}/${x}/${y}.png"
    }
}

private val EsriSatelliteTileSource = object : OnlineTileSourceBase(
    "EsriWorldImagery",
    0,
    20,
    256,
    ".jpg",
    arrayOf("https://services.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        return "${baseUrl}${z}/${y}/${x}"
    }
}

private val OpenTopo2026TileSource = object : OnlineTileSourceBase(
    "OpenTopo2026",
    0,
    17,
    256,
    ".png",
    arrayOf("https://tile.opentopomap.org/")
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "${baseUrl}${z}/${x}/${y}.png"
    }
}

private enum class MapLayerOption(val label: String) {
    STANDARD("Actualizado 2026"),
    SATELLITE("Sat?lite"),
    TOPO("Relieve");

    fun toTileSource(): ITileSource = when (this) {
        STANDARD -> OsmStandard2026TileSource
        SATELLITE -> EsriSatelliteTileSource
        TOPO -> OpenTopo2026TileSource
    }
}

private enum class MapSourceFilter(val label: String) {
    ALL("Todos"),
    OPEN_NOW("Abiertos ahora"),
    MUNDI("MUNDI FOOD"),
    LIVE("Mapa en vivo")
}

@Composable
fun MapsScreen(
    viewModel: MundiMainViewModel,
    onOpenEstablishment: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val locationState by viewModel.locationState.collectAsStateWithLifecycle()
    val establishments by viewModel.mapEstablishments.collectAsStateWithLifecycle()
    val liveMapPlaces by viewModel.liveMapPlaces.collectAsStateWithLifecycle()
    val isLoadingLivePlaces by viewModel.isLoadingLivePlaces.collectAsStateWithLifecycle()
    val livePlacesError by viewModel.livePlacesError.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val mapBounds by viewModel.mapBoundsFilter.collectAsStateWithLifecycle()

    var isMapMode by remember { mutableStateOf(true) }
    var selectedEstablishment by remember { mutableStateOf<Establishment?>(null) }
    var selectedLivePlace by remember { mutableStateOf<LiveMapPlace?>(null) }
    var selectedLayer by remember { mutableStateOf(MapLayerOption.STANDARD) }
    var selectedSourceFilter by remember { mutableStateOf(MapSourceFilter.ALL) }
    var showRoutePreview by remember { mutableStateOf(false) }

    val visibleEstablishments = remember(establishments, selectedSourceFilter) {
        when (selectedSourceFilter) {
            MapSourceFilter.ALL, MapSourceFilter.MUNDI -> establishments
            MapSourceFilter.OPEN_NOW -> establishments.filter { Formatters.computeOpenStatus(it.schedule).isOpenNow }
            MapSourceFilter.LIVE -> emptyList()
        }
    }

    val visibleLivePlaces = remember(liveMapPlaces, establishments, selectedSourceFilter) {
        val deduped = liveMapPlaces.filter { osm ->
            establishments.none { est ->
                est.name.equals(osm.name, ignoreCase = true) &&
                    Formatters.haversineMeters(est.latitude, est.longitude, osm.latitude, osm.longitude) < 120.0
            }
        }
        when (selectedSourceFilter) {
            MapSourceFilter.ALL, MapSourceFilter.LIVE -> deduped
            MapSourceFilter.OPEN_NOW -> deduped.filter { it.openStatus.isOpenNow == true }
            MapSourceFilter.MUNDI -> emptyList()
        }
    }

    val totalVisibleCount = visibleEstablishments.size + visibleLivePlaces.size
    val hasActiveSelection = selectedEstablishment != null || selectedLivePlace != null

    // Configure osmdroid cache & user agent once (required before MapView creation so tiles load)
    remember(context) {
        val osmConfig = Configuration.getInstance()
        osmConfig.userAgentValue = "${context.packageName}/MundiFood"
        val baseDir = File(context.cacheDir, "osmdroid").apply { mkdirs() }
        val tileDir = File(baseDir, "tiles").apply { mkdirs() }
        osmConfig.osmdroidBasePath = baseDir
        osmConfig.osmdroidTileCache = tileDir
        osmConfig.load(context, context.getSharedPreferences("osmdroid_prefs", android.content.Context.MODE_PRIVATE))
        true
    }

    val userLogoDrawable = remember(context) {
        MapMarkers.createUserLogoMarker(context)
    }
    val greenPinDrawable = remember(context) {
        MapMarkers.createGreenEstablishmentPin(context, isSelected = false)
    }
    val greenSelectedPinDrawable = remember(context) {
        MapMarkers.createGreenEstablishmentPin(context, isSelected = true)
    }

    val userGeoPoint = remember(locationState.latitude, locationState.longitude) {
        GeoPoint(locationState.latitude, locationState.longitude)
    }

    val mapView = remember(context) {
        MapView(context).apply {
            setTileSource(MapLayerOption.STANDARD.toTileSource())
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            setTilesScaledToDpi(true)
            isHorizontalMapRepetitionEnabled = true
            isVerticalMapRepetitionEnabled = false
            setBuiltInZoomControls(false)
            minZoomLevel = 3.5
            maxZoomLevel = 20.0
            controller.setZoom(14.5)
            controller.setCenter(userGeoPoint)
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    mapView.onResume()
                    mapView.invalidate()
                }
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshLocation()
    }

    LaunchedEffect(mapBounds) {
        if (mapBounds == null) {
            viewModel.refreshLiveNearbyPlaces(force = false)
        }
    }

    // Center camera gently when user location changes (e.g., after GPS fix)
    LaunchedEffect(userGeoPoint) {
        if (!showRoutePreview && !hasActiveSelection) {
            mapView.controller.animateTo(userGeoPoint)
        }
    }

    // Frame route preview when toggled
    LaunchedEffect(selectedEstablishment?.id, selectedLivePlace?.id, showRoutePreview, userGeoPoint) {
        val destPoint = when {
            selectedEstablishment != null -> selectedEstablishment?.let { GeoPoint(it.latitude, it.longitude) }
            selectedLivePlace != null -> selectedLivePlace?.let { GeoPoint(it.latitude, it.longitude) }
            else -> null
        } ?: return@LaunchedEffect
        if (showRoutePreview) {
            val bounds = BoundingBox.fromGeoPointsSafe(listOf(userGeoPoint, destPoint))
            runCatching {
                mapView.zoomToBoundingBox(bounds.increaseByScale(1.35f), true, 140)
            }
        }
    }

    val routeColorArgb = MundiEmeraldPrimary.toArgb()

    // Rebuild map overlays cleanly whenever data, selection, or route preview changes
    LaunchedEffect(
        mapView,
        visibleEstablishments,
        visibleLivePlaces,
        userGeoPoint,
        locationState.permissionGranted,
        locationState.locationLabel,
        selectedEstablishment?.id,
        selectedLivePlace?.id,
        showRoutePreview,
        selectedLayer
    ) {
        val targetSource = selectedLayer.toTileSource()
        if (mapView.tileProvider.tileSource.name() != targetSource.name()) {
            mapView.setTileSource(targetSource)
        }

        mapView.overlays.clear()

        // Tap empty map to close the selected establishment sheet
        mapView.overlays.add(
            MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                    selectedEstablishment = null
                    selectedLivePlace = null
                    showRoutePreview = false
                    return false
                }

                override fun longPressHelper(p: GeoPoint?): Boolean = false
            })
        )

        // Optional route preview line from user's logo badge to selected green establishment pin
        val activeDestPoint = when {
            selectedEstablishment != null -> selectedEstablishment?.let { GeoPoint(it.latitude, it.longitude) }
            selectedLivePlace != null -> selectedLivePlace?.let { GeoPoint(it.latitude, it.longitude) }
            else -> null
        }
        if (activeDestPoint != null && showRoutePreview) {
            val routeLine = Polyline(mapView).apply {
                setPoints(listOf(userGeoPoint, activeDestPoint))
                outlinePaint.color = routeColorArgb
                outlinePaint.strokeWidth = 9f
                outlinePaint.pathEffect = DashPathEffect(floatArrayOf(24f, 14f), 0f)
                outlinePaint.isAntiAlias = true
            }
            mapView.overlays.add(routeLine)
        }

        // Solid green markers for live OpenStreetMap businesses
        visibleLivePlaces.forEach { place ->
            val isSelected = selectedLivePlace?.id == place.id
            val meters = Formatters.haversineMeters(
                locationState.latitude,
                locationState.longitude,
                place.latitude,
                place.longitude
            )
            val marker = Marker(mapView).apply {
                id = place.id
                position = GeoPoint(place.latitude, place.longitude)
                title = place.name
                snippet = "${place.category} Â· ${place.openStatus.statusLabel} Â· ${Formatters.formatDistance(meters)}"
                icon = if (isSelected) greenSelectedPinDrawable else greenPinDrawable
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                setOnMarkerClickListener { _, _ ->
                    selectedEstablishment = null
                    selectedLivePlace = place
                    mapView.controller.animateTo(
                        GeoPoint(place.latitude, place.longitude),
                        max(mapView.zoomLevelDouble, 15.5),
                        450L
                    )
                    true
                }
            }
            mapView.overlays.add(marker)
        }

        // Solid green establishment markers for MUNDI FOOD registered locals (on top of live POIs)
        visibleEstablishments.forEach { est ->
            val isSelected = selectedEstablishment?.id == est.id
            val marker = Marker(mapView).apply {
                id = est.id
                position = GeoPoint(est.latitude, est.longitude)
                title = est.name
                snippet = "${est.category} Â· ${viewModel.distanceLabelFor(est)}"
                icon = if (isSelected) greenSelectedPinDrawable else greenPinDrawable
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                setOnMarkerClickListener { _, _ ->
                    selectedLivePlace = null
                    selectedEstablishment = est
                    mapView.controller.animateTo(
                        GeoPoint(est.latitude, est.longitude),
                        max(mapView.zoomLevelDouble, 15.5),
                        450L
                    )
                    true
                }
            }
            mapView.overlays.add(marker)
        }

        // User position marker with the MUNDI FOOD app logo (always rendered on top)
        val userMarker = Marker(mapView).apply {
            id = "mundi_user_position"
            position = userGeoPoint
            title = if (locationState.permissionGranted) {
                "Tu ubicaciÃ³n actual"
            } else {
                "Referencia (${locationState.locationLabel})"
            }
            snippet = if (locationState.permissionGranted) {
                locationState.locationLabel
            } else {
                "Activa GPS para tu posiciÃ³n en tiempo real"
            }
            icon = userLogoDrawable
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            setOnMarkerClickListener { m, _ ->
                m.showInfoWindow()
                mapView.controller.animateTo(userGeoPoint, max(mapView.zoomLevelDouble, 15.5), 400L)
                true
            }
        }
        mapView.overlays.add(userMarker)
        mapView.invalidate()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Map Header + Mode Toggle (compact; map gets priority space)
        Surface(
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mapa interactivo", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "$totalVisibleCount ${if (totalVisibleCount == 1) "local" else "locales"} ? ${locationState.locationLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = isMapMode,
                            onClick = { isMapMode = true },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            icon = {},
                            modifier = Modifier.testTag("maps_toggle_map")
                        ) {
                            Icon(Icons.Filled.Map, contentDescription = "Vista mapa", modifier = Modifier.size(16.dp))
                        }
                        SegmentedButton(
                            selected = !isMapMode,
                            onClick = { isMapMode = false },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            icon = {},
                            modifier = Modifier.testTag("maps_toggle_list")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "Vista listado", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (!locationState.permissionGranted) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Activa ubicaciÃ³n para distancias y navegaciÃ³n exacta",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("maps_request_location_button")
                            ) {
                                Text("Permitir")
                            }
                        }
                    }
                }

                // Source & Open-Now Filter Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(MapSourceFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedSourceFilter == filter,
                            onClick = {
                                selectedSourceFilter = filter
                                selectedEstablishment = null
                                selectedLivePlace = null
                                showRoutePreview = false
                            },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("maps_source_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (isMapMode) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AndroidView(
                    factory = { mapView },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("osm_map_canvas")
                )

                // Top Overlay Controls: Search Area + Map Layer Switcher
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = {
                                val bounds = mapView.boundingBox
                                if (bounds != null) {
                                    val filter = MapBoundsFilter(
                                        minLat = bounds.latSouth,
                                        maxLat = bounds.latNorth,
                                        minLon = bounds.lonWest,
                                        maxLon = bounds.lonEast
                                    )
                                    viewModel.updateMapBounds(filter)
                                    viewModel.searchLivePlacesInBounds(filter)
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 4.dp,
                            modifier = Modifier.testTag("maps_search_area_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buscar en esta Ã¡rea", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        if (mapBounds != null) {
                            Surface(
                                onClick = {
                                    viewModel.updateMapBounds(null)
                                    viewModel.refreshLiveNearbyPlaces(force = true)
                                },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shadowElevation = 4.dp
                            ) {
                                Text(
                                    text = "Ver todo Ã—",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(MapLayerOption.entries) { option ->
                            FilterChip(
                                selected = selectedLayer == option,
                                onClick = { selectedLayer = option },
                                label = { Text(option.label) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Layers,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("maps_layer_${option.name.lowercase()}")
                            )
                        }
                    }

                    if (isLoadingLivePlaces) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                            shadowElevation = 3.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "Buscando locales cercanos...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    } else if (totalVisibleCount == 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            shadowElevation = 3.dp
                        ) {
                            Text(
                                text = livePlacesError ?: "No hay locales en esta vista o filtro",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Compact marker legend so user immediately recognizes app-logo vs green pins
                if (!hasActiveSelection) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 14.dp, bottom = 18.dp)
                            .testTag("maps_marker_legend")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.mundi_food_logo),
                                    contentDescription = "Tu posiciÃ³n",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, MundiEmeraldPrimary, CircleShape)
                                )
                                Text(
                                    text = "TÃº",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                GreenPinMiniIcon(modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Locales",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // My Location FAB
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = if (hasActiveSelection) 256.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            mapView.controller.animateTo(userGeoPoint, 15.5, 550L)
                            if (!locationState.permissionGranted) {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            } else {
                                viewModel.refreshLocation()
                            }
                        },
                        modifier = Modifier.testTag("maps_my_location_fab")
                    ) {
                        Icon(Icons.Filled.MyLocation, contentDescription = "Centrar en mi ubicaciÃ³n")
                    }
                }

                // Selected Establishment Sheet with external Google Maps Navigation Actions
                androidx.compose.animation.AnimatedVisibility(
                    visible = selectedEstablishment != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(14.dp)
                ) {
                    selectedEstablishment?.let { est ->
                        val openStatus = Formatters.computeOpenStatus(est.schedule)
                        val meters = Formatters.haversineMeters(
                            locationState.latitude,
                            locationState.longitude,
                            est.latitude,
                            est.longitude
                        )
                        val estDriveMin = max(1, (meters / 416.0).roundToInt())
                        val estWalkMin = max(1, (meters / 80.0).roundToInt())

                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                            modifier = Modifier.fillMaxWidth()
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(est.name, style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            "${est.category} Â· ${Formatters.formatDistance(meters)} Â· ${est.neighborhood}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = {
                                        selectedEstablishment = null
                                        showRoutePreview = false
                                    }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Cerrar ficha")
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OpenStatusChip(isOpen = openStatus.isOpenNow, label = openStatus.statusLabel)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = MundiStarGold, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("${est.rating}", style = MaterialTheme.typography.labelLarge)
                                    }
                                    Text(
                                        Formatters.formatCop(est.averagePriceCop),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Text(
                                    text = "Tiempo estimado: ~$estDriveMin min en auto Â· ~$estWalkMin min a pie",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            openGoogleMapsNavigation(
                                                context = context,
                                                lat = est.latitude,
                                                lon = est.longitude,
                                                label = est.name,
                                                travelMode = NavigationTravelMode.DRIVING
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("maps_navigate_driving_button")
                                    ) {
                                        Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Auto")
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            openGoogleMapsNavigation(
                                                context = context,
                                                lat = est.latitude,
                                                lon = est.longitude,
                                                label = est.name,
                                                travelMode = NavigationTravelMode.WALKING
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("maps_navigate_walking_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("A pie")
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showRoutePreview = !showRoutePreview },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("maps_route_preview_button")
                                    ) {
                                        Icon(Icons.Filled.Route, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(if (showRoutePreview) "Ocultar ruta" else "Trazar ruta")
                                    }

                                    Button(
                                        onClick = { onOpenEstablishment(est.id) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("maps_open_detail_button")
                                    ) {
                                        Text("Ver ficha")
                                    }
                                }
                            }
                        }
                    }
                }
                // Selected Live OpenStreetMap Business Sheet
                androidx.compose.animation.AnimatedVisibility(
                    visible = selectedLivePlace != null && selectedEstablishment == null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(14.dp)
                ) {
                    selectedLivePlace?.let { place ->
                        val meters = Formatters.haversineMeters(
                            locationState.latitude,
                            locationState.longitude,
                            place.latitude,
                            place.longitude
                        )
                        val estDriveMin = max(1, (meters / 416.0).roundToInt())
                        val estWalkMin = max(1, (meters / 80.0).roundToInt())

                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("maps_live_place_sheet")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = "Mapa en vivo Â· OpenStreetMap",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(1.dp))
                                        Text(
                                            text = place.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                place.category,
                                                place.cuisine,
                                                Formatters.formatDistance(meters)
                                            ).joinToString(" Â· "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!place.address.isNullOrBlank()) {
                                            Text(
                                                text = place.address,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            selectedLivePlace = null
                                            showRoutePreview = false
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Cerrar ficha")
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadarOpenStatusPill(
                                        isOpenNow = place.openStatus.isOpenNow,
                                        label = place.openStatus.statusLabel
                                    )
                                    Text(
                                        text = place.openStatus.detailLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Text(
                                    text = "Tiempo estimado: ~$estDriveMin min en auto Â· ~$estWalkMin min a pie",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            openGoogleMapsNavigation(
                                                context = context,
                                                lat = place.latitude,
                                                lon = place.longitude,
                                                label = place.name,
                                                travelMode = NavigationTravelMode.DRIVING
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("maps_live_navigate_driving")
                                    ) {
                                        Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Auto")
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            openGoogleMapsNavigation(
                                                context = context,
                                                lat = place.latitude,
                                                lon = place.longitude,
                                                label = place.name,
                                                travelMode = NavigationTravelMode.WALKING
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("maps_live_navigate_walking")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("A pie")
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showRoutePreview = !showRoutePreview },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("maps_live_route_preview")
                                    ) {
                                        Icon(Icons.Filled.Route, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(if (showRoutePreview) "Ocultar ruta" else "Trazar ruta")
                                    }

                                    if (!place.phone.isNullOrBlank()) {
                                        Button(
                                            onClick = { openPhoneDialer(context, place.phone) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("maps_live_call_button")
                                        ) {
                                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Llamar")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (totalVisibleCount == 0) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.Storefront,
                    title = if (isLoadingLivePlaces) "Buscando locales cercanos..." else "Sin locales en este filtro",
                    description = if (isLoadingLivePlaces) {
                        "Consultando negocios gastronÃ³micos reales alrededor de ${locationState.locationLabel}."
                    } else {
                        "Prueba seleccionando \"Todos\" o presiona actualizar en el mapa para cargar negocios cercanos."
                    },
                    actionLabel = if (!isLoadingLivePlaces) "Buscar locales cercanos" else null,
                    onAction = if (!isLoadingLivePlaces) {
                        { viewModel.refreshLiveNearbyPlaces(force = true) }
                    } else null
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (visibleEstablishments.isNotEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Registrados en MUNDI FOOD (${visibleEstablishments.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                items(visibleEstablishments, key = { "maplist_${it.id}" }) { est ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EstablishmentCard(
                            establishment = est,
                            distanceLabel = viewModel.distanceLabelFor(est),
                            isFavorite = est.id in favoriteIds,
                            onToggleFavorite = { viewModel.toggleFavorite(est) },
                            onClick = { onOpenEstablishment(est.id) }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    openGoogleMapsNavigation(
                                        context,
                                        est.latitude,
                                        est.longitude,
                                        est.name,
                                        NavigationTravelMode.DRIVING
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Ir en auto")
                            }
                            OutlinedButton(
                                onClick = {
                                    openGoogleMapsNavigation(
                                        context,
                                        est.latitude,
                                        est.longitude,
                                        est.name,
                                        NavigationTravelMode.WALKING
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Ir a pie")
                            }
                        }
                    }
                }

                if (visibleLivePlaces.isNotEmpty()) {
                    item {
                        Text(
                            text = "Negocios cercanos en el mapa (${visibleLivePlaces.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = if (visibleEstablishments.isNotEmpty()) 6.dp else 0.dp)
                        )
                    }
                }

                items(visibleLivePlaces, key = { "live_${it.id}" }) { place ->
                    val meters = Formatters.haversineMeters(
                        locationState.latitude,
                        locationState.longitude,
                        place.latitude,
                        place.longitude
                    )
                    LiveMapPlaceListCard(
                        place = place,
                        distanceLabel = Formatters.formatDistance(meters),
                        onNavigateDriving = {
                            openGoogleMapsNavigation(
                                context,
                                place.latitude,
                                place.longitude,
                                place.name,
                                NavigationTravelMode.DRIVING
                            )
                        },
                        onNavigateWalking = {
                            openGoogleMapsNavigation(
                                context,
                                place.latitude,
                                place.longitude,
                                place.name,
                                NavigationTravelMode.WALKING
                            )
                        },
                        onCall = place.phone?.let { phone -> { openPhoneDialer(context, phone) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveMapPlaceListCard(
    place: LiveMapPlace,
    distanceLabel: String,
    onNavigateDriving: () -> Unit,
    onNavigateWalking: () -> Unit,
    onCall: (() -> Unit)?
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(place.category, place.cuisine, distanceLabel).joinToString(" Â· "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!place.address.isNullOrBlank()) {
                        Text(
                            text = place.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                RadarOpenStatusPill(
                    isOpenNow = place.openStatus.isOpenNow,
                    label = place.openStatus.statusLabel
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = place.openStatus.detailLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onNavigateDriving,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Auto")
                }
                OutlinedButton(
                    onClick = onNavigateWalking,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("A pie")
                }
                if (onCall != null) {
                    IconButton(
                        onClick = onCall,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Llamar a ${place.name}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GreenPinMiniIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val r = w * 0.36f
        val cy = h * 0.38f
        val path = Path().apply {
            moveTo(cx, h * 0.94f)
            cubicTo(cx - r * 0.25f, h * 0.7f, cx - r * 1.05f, cy + r * 0.45f, cx - r, cy)
            cubicTo(cx - r, cy - r * 1.15f, cx + r, cy - r * 1.15f, cx + r, cy)
            cubicTo(cx + r * 1.05f, cy + r * 0.45f, cx + r * 0.25f, h * 0.7f, cx, h * 0.94f)
            close()
        }
        drawPath(path = path, color = MundiEmeraldPrimary)
        drawPath(path = path, color = MundiEmeraldDeep, style = Stroke(width = 1.4f))
        drawCircle(
            color = MundiEmeraldDeep,
            radius = r * 0.35f,
            center = androidx.compose.ui.geometry.Offset(cx, cy)
        )
    }
}

