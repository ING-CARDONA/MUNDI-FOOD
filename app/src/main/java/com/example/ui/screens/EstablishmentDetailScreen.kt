package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.Establishment
import com.example.core.model.MenuCategory
import com.example.core.model.Review
import com.example.core.model.UiState
import com.example.core.util.Formatters
import com.example.ui.components.FoodVisualImage
import com.example.ui.components.MenuItemRow
import com.example.ui.components.NavigationTravelMode
import com.example.ui.components.OpenStatusChip
import com.example.ui.components.openExternalNavigation
import com.example.ui.components.openGoogleMapsNavigation
import com.example.ui.components.openPhoneDialer
import com.example.ui.components.openWhatsAppOrExternal
import com.example.ui.navigation.MundiMainViewModel
import com.example.ui.theme.MundiStarGold
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EstablishmentDetailScreen(
    establishmentId: String,
    viewModel: MundiMainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val establishments by viewModel.allEstablishments.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()

    val establishment = remember(establishments, establishmentId) {
        establishments.firstOrNull { it.id == establishmentId }
    }

    if (establishment == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Establecimiento") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("No se encontró el establecimiento.")
            }
        }
        return
    }

    LaunchedEffect(establishment.id) {
        viewModel.recordEstablishmentView(establishment)
    }

    val reviewsFlow = remember(establishment.id) { viewModel.observeReviewsFor(establishment.id) }
    val reviewsState by reviewsFlow.collectAsStateWithLifecycle(initialValue = UiState.Loading)

    val isFavorite = establishment.id in favoriteIds
    val openStatus = Formatters.computeOpenStatus(establishment.schedule)
    val distanceLabel = viewModel.distanceLabelFor(establishment)
    val allPromotions by viewModel.promotions.collectAsStateWithLifecycle()
    val promos = remember(establishment.id, allPromotions) {
        allPromotions.filter { it.establishmentId == establishment.id }
    }

    var selectedMenuCategory by remember { mutableStateOf<MenuCategory?>(null) }
    var showFullSchedule by remember { mutableStateOf(false) }
    var showReservationSheet by remember { mutableStateOf(false) }
    var showReviewSheet by remember { mutableStateOf(false) }
    var showNavigationSheet by remember { mutableStateOf(false) }

    val reviewsList = (reviewsState as? UiState.Success)?.data ?: emptyList()
    val myReview = remember(reviewsList, viewModel.currentUserId) {
        reviewsList.firstOrNull { it.userId == viewModel.currentUserId }
    }

    val gallery = remember(establishment) {
        (listOf(establishment.coverImageUrl) + establishment.galleryUrls).distinct().filter { it.isNotBlank() }
            .ifEmpty { listOf("") }
    }
    val pagerState = rememberPagerState(pageCount = { gallery.size })

    val groupedMenu = remember(establishment.menuItems, selectedMenuCategory) {
        val items = if (selectedMenuCategory == null) establishment.menuItems
        else establishment.menuItems.filter { it.category == selectedMenuCategory }
        items.groupBy { it.category }
    }

    if (showReservationSheet) {
        ReservationRequestSheet(
            establishment = establishment,
            onDismiss = { showReservationSheet = false },
            onSubmit = { dateLabel, timeLabel, partySize, notes ->
                viewModel.submitReservation(establishment, dateLabel, timeLabel, partySize, notes) {
                    showReservationSheet = false
                }
            }
        )
    }

    if (showReviewSheet) {
        ReviewEditorSheet(
            establishment = establishment,
            existingReview = myReview,
            onDismiss = { showReviewSheet = false },
            onSubmit = { rating, comment, photoUri ->
                viewModel.saveReview(establishment, rating, comment, photoUri, myReview) {
                    showReviewSheet = false
                }
            }
        )
    }

    if (showNavigationSheet) {
        GoogleMapsNavigationSheet(
            establishment = establishment,
            distanceLabel = distanceLabel,
            onDismiss = { showNavigationSheet = false },
            onStartNavigation = { mode ->
                showNavigationSheet = false
                openGoogleMapsNavigation(
                    context = context,
                    lat = establishment.latitude,
                    lon = establishment.longitude,
                    label = establishment.name,
                    travelMode = mode
                )
            },
            onOpenPin = {
                showNavigationSheet = false
                openExternalNavigation(
                    context = context,
                    lat = establishment.latitude,
                    lon = establishment.longitude,
                    label = establishment.name
                )
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(establishment.name, maxLines = 1) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleFavorite(establishment) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isFavorite) "Quitar de favoritos" else "Guardar en favoritos",
                            tint = if (isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Gallery Pager
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(236.dp)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        FoodVisualImage(
                            imageUrl = gallery[page],
                            category = establishment.category,
                            contentDescription = "Galería ${establishment.name} ${page + 1}",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (gallery.size > 1) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            repeat(gallery.size) { index ->
                                Surface(
                                    shape = CircleShape,
                                    color = if (pagerState.currentPage == index) Color.White else Color.White.copy(alpha = 0.45f),
                                    modifier = Modifier.size(8.dp)
                                ) {}
                            }
                        }
                    }
                }
            }

            // Core Info & Status
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = establishment.category,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        OpenStatusChip(isOpen = openStatus.isOpenNow, label = openStatus.statusLabel)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = establishment.name,
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (establishment.verifiedFlag) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verificado",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text(
                        text = "${establishment.cuisineType} · Promedio ${Formatters.formatCop(establishment.averagePriceCop)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = establishment.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Address, Coordinates, Distance & Rating card
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "${establishment.address}, ${establishment.neighborhood} (${establishment.city})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "A $distanceLabel · Coordenadas: ${"%.4f".format(establishment.latitude)}, ${"%.4f".format(establishment.longitude)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = openStatus.detailLabel,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (establishment.schedule.isNotEmpty()) {
                                    IconButton(onClick = { showFullSchedule = !showFullSchedule }) {
                                        Icon(
                                            imageVector = if (showFullSchedule) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                            contentDescription = "Ver horarios"
                                        )
                                    }
                                }
                            }

                            if (showFullSchedule) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    establishment.schedule.forEach { day ->
                                        val hrs = if (day.closedAllDay) "Cerrado" else
                                            String.format(Locale.US, "%02d:%02d - %02d:%02d", day.openHour, day.openMinute, day.closeHour, day.closeMinute)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(day.dayName, style = MaterialTheme.typography.bodySmall)
                                            Text(hrs, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = MundiStarGold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${establishment.rating} · ${establishment.reviewCount + reviewsList.size} opiniones",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                    }

                    // Action Buttons: Navigation, Call, WhatsApp, Reserve
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showNavigationSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("detail_directions_button")
                        ) {
                            Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cómo llegar")
                        }

                        OutlinedButton(
                            onClick = { openPhoneDialer(context, establishment.phone) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_call_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Llamar", modifier = Modifier.size(18.dp))
                        }

                        if (!establishment.whatsapp.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    openWhatsAppOrExternal(context, establishment.whatsapp, establishment.name)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("detail_whatsapp_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "WhatsApp", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (establishment.supportsReservations) {
                        Button(
                            onClick = { showReservationSheet = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("detail_reserve_button")
                        ) {
                            Icon(Icons.Filled.EventAvailable, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Solicitar reserva")
                        }
                    }
                }
            }

            // Promotions for this establishment
            if (promos.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Promociones vigentes", style = MaterialTheme.typography.titleLarge)
                        promos.forEach { promo ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("${promo.discountBadge} · ${promo.title}", style = MaterialTheme.typography.titleSmall)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(promo.description, style = MaterialTheme.typography.bodySmall)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${promo.validUntilLabel} · ${promo.conditions}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Categorized Menu
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Menú y precios (COP)",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    if (establishment.menuItems.isEmpty()) {
                        Text(
                            text = "Este establecimiento aún no ha publicado productos detallados en el menú.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    } else {
                        val availableCats = establishment.menuItems.map { it.category }.distinct()
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedMenuCategory == null,
                                    onClick = { selectedMenuCategory = null },
                                    label = { Text("Todo el menú") }
                                )
                            }
                            items(availableCats) { cat ->
                                FilterChip(
                                    selected = selectedMenuCategory == cat,
                                    onClick = { selectedMenuCategory = if (selectedMenuCategory == cat) null else cat },
                                    label = { Text(cat.label) }
                                )
                            }
                        }
                    }
                }
            }

            groupedMenu.forEach { (category, itemsList) ->
                item {
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                items(itemsList, key = { "menu_${it.id}" }) { menuItem ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        MenuItemRow(item = menuItem)
                    }
                }
            }

            // Reviews Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reseñas y calificaciones", style = MaterialTheme.typography.headlineSmall)
                        OutlinedButton(
                            onClick = { showReviewSheet = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("write_review_button")
                        ) {
                            Icon(
                                imageVector = if (myReview == null) Icons.Filled.Edit else Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (myReview == null) "Opinar" else "Editar mía")
                        }
                    }

                    when (val state = reviewsState) {
                        is UiState.Loading -> Text("Cargando reseñas...", style = MaterialTheme.typography.bodySmall)
                        is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                Text(
                                    text = "Sé el primero en publicar una reseña verificada para ${establishment.name}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                state.data.forEach { review ->
                                    ReviewCard(
                                        review = review,
                                        isMine = review.userId == viewModel.currentUserId,
                                        onEdit = { showReviewSheet = true },
                                        onDelete = { viewModel.deleteReview(review.id) }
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

@Composable
private fun ReviewCard(
    review: Review,
    isMine: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isMine) "${review.userName} (Tú)" else review.userName,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        repeat(5) { idx ->
                            Icon(
                                imageVector = if (idx < review.rating) Icons.Filled.Star else Icons.Filled.StarOutline,
                                contentDescription = null,
                                tint = MundiStarGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                if (isMine) {
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar reseña")
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar reseña", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            Text(review.comment, style = MaterialTheme.typography.bodyMedium)
            if (!review.photoUri.isNullOrBlank()) {
                FoodVisualImage(
                    imageUrl = review.photoUri,
                    category = "Restaurantes",
                    contentDescription = "Foto adjunta de reseña",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReservationRequestSheet(
    establishment: Establishment,
    onDismiss: () -> Unit,
    onSubmit: (dateLabel: String, timeLabel: String, partySize: Int, notes: String?) -> Unit
) {
    val context = LocalContext.current
    val dateOptions = remember {
        val esCo = Locale.forLanguageTag("es-CO")
        val bogotaTz = TimeZone.getTimeZone("America/Bogota")
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = bogotaTz }
        val shortFmt = SimpleDateFormat("dd MMM", esCo).apply { timeZone = bogotaTz }
        val dayFmt = SimpleDateFormat("EEE dd MMM", esCo).apply { timeZone = bogotaTz }
        val cal = Calendar.getInstance(bogotaTz)
        (0..4).map { offset ->
            val d = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }.time
            val label = when (offset) {
                0 -> "Hoy (${shortFmt.format(d)})"
                1 -> "Mañana (${shortFmt.format(d)})"
                else -> dayFmt.format(d)
            }
            isoFmt.format(d) to label
        }
    }
    val timeOptions = listOf("12:30", "13:30", "18:30", "19:30", "20:30", "21:30")

    var selectedDate by remember { mutableStateOf(dateOptions.first().first) }
    var selectedTime by remember { mutableStateOf(timeOptions[2]) }
    var partySize by remember { mutableIntStateOf(2) }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Solicitar reserva en ${establishment.name}", style = MaterialTheme.typography.titleLarge)

            if (!establishment.directIntegration) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        text = "Este lugar aún no cuenta con confirmación automática. Tu solicitud quedará en estado Pendiente y podrás contactar directamente por teléfono o WhatsApp.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Text("Fecha", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                dateOptions.forEach { (value, label) ->
                    FilterChip(
                        selected = selectedDate == value,
                        onClick = { selectedDate = value },
                        label = { Text(label) }
                    )
                }
            }

            Text("Hora", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                timeOptions.forEach { t ->
                    FilterChip(
                        selected = selectedTime == t,
                        onClick = { selectedTime = t },
                        label = { Text(t) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Cantidad de personas", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { if (partySize > 1) partySize-- },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) { Text("-") }
                    Text(
                        text = "$partySize",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                    OutlinedButton(
                        onClick = { if (partySize < 20) partySize++ },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) { Text("+") }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 400) notes = it },
                label = { Text("Observaciones (opcional)") },
                placeholder = { Text("Ej. mesa tranquila, alergias, celebración...") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { openPhoneDialer(context, establishment.phone) },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                ) {
                    Text("Llamar directo")
                }
                Button(
                    onClick = { onSubmit(selectedDate, selectedTime, partySize, notes) },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_reservation_request_button")
                ) {
                    Text("Enviar solicitud")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewEditorSheet(
    establishment: Establishment,
    existingReview: Review?,
    onDismiss: () -> Unit,
    onSubmit: (rating: Int, comment: String, photoUri: String?) -> Unit
) {
    var rating by remember(existingReview) { mutableIntStateOf(existingReview?.rating?.toInt() ?: 5) }
    var comment by remember(existingReview) { mutableStateOf(existingReview?.comment ?: "") }
    var photoUri by remember(existingReview) { mutableStateOf(existingReview?.photoUri) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let { photoUri = it.toString() } }
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingReview == null) "Calificar ${establishment.name}" else "Editar tu reseña",
                style = MaterialTheme.typography.titleLarge
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..5).forEach { star ->
                    IconButton(onClick = { rating = star }) {
                        Icon(
                            imageVector = if (star <= rating) Icons.Filled.Star else Icons.Filled.StarOutline,
                            contentDescription = "$star estrellas",
                            tint = MundiStarGold,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = comment,
                onValueChange = {
                    if (it.length <= 600) {
                        comment = it
                        validationError = null
                    }
                },
                label = { Text("Tu opinión (mínimo 5 caracteres)") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("review_comment_input")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (photoUri == null) "Adjuntar foto" else "Cambiar foto")
                }
                if (photoUri != null) {
                    TextButton(onClick = { photoUri = null }) {
                        Text("Quitar foto")
                    }
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    if (comment.trim().length < 5) {
                        validationError = "Escribe al menos 5 caracteres en tu opinión."
                    } else {
                        onSubmit(rating, comment, photoUri)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("submit_review_button")
            ) {
                Text(if (existingReview == null) "Publicar reseña" else "Guardar cambios")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoogleMapsNavigationSheet(
    establishment: Establishment,
    distanceLabel: String,
    onDismiss: () -> Unit,
    onStartNavigation: (NavigationTravelMode) -> Unit,
    onOpenPin: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Navegar con Google Maps",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "${establishment.name} · $distanceLabel (${establishment.address})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = { onStartNavigation(NavigationTravelMode.DRIVING) },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("detail_nav_driving_button")
            ) {
                Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Iniciar navegación en auto")
            }

            OutlinedButton(
                onClick = { onStartNavigation(NavigationTravelMode.WALKING) },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("detail_nav_walking_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Iniciar navegación a pie")
            }

            OutlinedButton(
                onClick = onOpenPin,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("detail_nav_pin_button")
            ) {
                Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ver ubicación en Google Maps")
            }
        }
    }
}
