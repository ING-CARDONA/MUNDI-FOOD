package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.Establishment
import com.example.core.model.Promotion
import com.example.core.model.Reservation
import com.example.core.model.ReservationStatus
import com.example.core.model.UiState
import com.example.core.util.Formatters
import com.example.ui.components.EmptyStateCard
import com.example.ui.navigation.MundiMainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessScreen(
    viewModel: MundiMainViewModel,
    onBack: () -> Unit,
    onOpenEstablishment: (String) -> Unit
) {
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val isBusiness by viewModel.isBusinessAccount.collectAsStateWithLifecycle()
    val establishmentsState by viewModel.myBusinessEstablishmentsState.collectAsStateWithLifecycle()
    val promotionsState by viewModel.myBusinessPromotionsState.collectAsStateWithLifecycle()
    val reservationsState by viewModel.businessReservationsState.collectAsStateWithLifecycle()
    val locationState by viewModel.locationState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val myEstablishments = (establishmentsState as? UiState.Success)?.data ?: emptyList()
    val myPromotions = (promotionsState as? UiState.Success)?.data ?: emptyList()
    val myReservations = (reservationsState as? UiState.Success)?.data ?: emptyList()

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingEstablishment by remember { mutableStateOf<Establishment?>(null) }
    var showCreateEstablishment by remember { mutableStateOf(false) }
    var menuScheduleTarget by remember { mutableStateOf<Establishment?>(null) }
    var promoTargetEstablishment by remember { mutableStateOf<Establishment?>(null) }
    var deleteTargetEstablishment by remember { mutableStateOf<Establishment?>(null) }
    var showActivateEmpresaSheet by remember { mutableStateOf(false) }

    if (showActivateEmpresaSheet) {
        BusinessAccountSetupSheet(
            initialCompanyName = profile?.companyName.orEmpty(),
            initialNit = profile?.companyNit.orEmpty(),
            initialDescription = profile?.companyDescription.orEmpty(),
            isAlreadyBusiness = isBusiness,
            onDismiss = { showActivateEmpresaSheet = false },
            onSave = { name, nit, desc ->
                viewModel.updateBusinessAccount("empresa", name, nit, desc) {
                    showActivateEmpresaSheet = false
                }
            }
        )
    }

    if (showCreateEstablishment || editingEstablishment != null) {
        BusinessEstablishmentEditorSheet(
            existing = editingEstablishment,
            currentLat = locationState.latitude,
            currentLon = locationState.longitude,
            currentLocationLabel = locationState.locationLabel,
            onDismiss = {
                showCreateEstablishment = false
                editingEstablishment = null
            },
            onSave = { form ->
                viewModel.saveBusinessEstablishment(
                    existingId = editingEstablishment?.id,
                    name = form.name,
                    description = form.description,
                    category = form.category,
                    cuisineType = form.cuisineType,
                    address = form.address,
                    neighborhood = form.neighborhood,
                    city = form.city,
                    latitude = form.latitude,
                    longitude = form.longitude,
                    phone = form.phone,
                    whatsapp = form.whatsapp,
                    averagePriceCop = form.averagePriceCop,
                    supportsReservations = form.supportsReservations,
                    published = form.published,
                    coverImageUrl = form.coverImageUrl,
                    schedule = editingEstablishment?.schedule ?: form.defaultSchedule,
                    menuItems = editingEstablishment?.menuItems ?: emptyList(),
                    verifiedFlagForAdmin = editingEstablishment?.verifiedFlag ?: false,
                    popularFlagForAdmin = editingEstablishment?.popularFlag ?: false
                ) {
                    showCreateEstablishment = false
                    editingEstablishment = null
                }
            }
        )
    }

    menuScheduleTarget?.let { target ->
        MenuAndScheduleEditorSheet(
            establishment = target,
            onDismiss = { menuScheduleTarget = null },
            onSave = { updatedMenu, updatedSchedule ->
                viewModel.updateEstablishmentMenuAndSchedule(
                    establishmentId = target.id,
                    menuItems = updatedMenu,
                    schedule = updatedSchedule
                ) {
                    menuScheduleTarget = null
                }
            }
        )
    }

    promoTargetEstablishment?.let { target ->
        BusinessPromotionEditorSheet(
            establishment = target,
            onDismiss = { promoTargetEstablishment = null },
            onSave = { title, desc, badge, validUntil, conditions, promoPrice, origPrice ->
                viewModel.createBusinessPromotion(
                    establishment = target,
                    title = title,
                    description = desc,
                    discountBadge = badge,
                    validUntilLabel = validUntil,
                    conditions = conditions,
                    promoPriceCop = promoPrice,
                    originalPriceCop = origPrice
                ) {
                    promoTargetEstablishment = null
                }
            }
        )
    }

    deleteTargetEstablishment?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTargetEstablishment = null },
            title = { Text("Eliminar ${target.name}") },
            text = { Text("Se eliminará el establecimiento junto con sus promociones activas. Esta acción no se puede deshacer.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        viewModel.deleteEstablishment(target.id) {
                            deleteTargetEstablishment = null
                        }
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetEstablishment = null }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(profile?.companyName?.takeIf { it.isNotBlank() } ?: "Portal Empresarial")
                        Text(
                            text = if (isBusiness) "Cuenta Empresa activa" else "Configura tu cuenta Empresa",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    TextButton(onClick = { showActivateEmpresaSheet = true }) {
                        Text(if (isBusiness) "Datos empresa" else "Activar")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!isBusiness && !viewModel.isAdmin) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.Storefront,
                    title = "Activa tu Cuenta Empresa",
                    description = "Registra tu marca o razón social para publicar tus locales gastronómicos, gestionar menús en COP, lanzar promociones y atender reservas.",
                    actionLabel = "Activar cuenta Empresa",
                    onAction = { showActivateEmpresaSheet = true }
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Locales (${myEstablishments.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Ofertas (${myPromotions.size})") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Reservas (${myReservations.size})") }
                )
            }

            when (selectedTab) {
                0 -> BusinessEstablishmentsTab(
                    establishments = myEstablishments,
                    onAddNew = { showCreateEstablishment = true },
                    onOpenDetail = onOpenEstablishment,
                    onEdit = { editingEstablishment = it },
                    onEditMenu = { menuScheduleTarget = it },
                    onCreatePromo = { promoTargetEstablishment = it },
                    onTogglePublished = { viewModel.toggleEstablishmentPublished(it) },
                    onDelete = { deleteTargetEstablishment = it }
                )

                1 -> BusinessPromotionsTab(
                    establishments = myEstablishments,
                    promotions = myPromotions,
                    onAddPromo = { est -> promoTargetEstablishment = est },
                    onDeletePromo = { viewModel.deleteBusinessPromotion(it.id) },
                    onGoToLocals = { selectedTab = 0 }
                )

                2 -> BusinessReservationsTab(
                    reservations = myReservations,
                    onUpdateStatus = { res, status, note ->
                        viewModel.manageReservationStatus(res, status, note)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusinessEstablishmentsTab(
    establishments: List<Establishment>,
    onAddNew: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onEdit: (Establishment) -> Unit,
    onEditMenu: (Establishment) -> Unit,
    onCreatePromo: (Establishment) -> Unit,
    onTogglePublished: (Establishment) -> Unit,
    onDelete: (Establishment) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Button(
                onClick = onAddNew,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("business_new_establishment_button")
            ) {
                Icon(Icons.Filled.AddBusiness, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Registrar nuevo local")
            }
        }

        if (establishments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Storefront,
                    title = "Aún no tienes locales registrados",
                    description = "Publica tu primer restaurante, cafetería, panadería o negocio gastronómico para que aparezca en Inicio, Descubre y Google Maps."
                )
            }
        } else {
            items(establishments, key = { "biz_est_${it.id}" }) { est ->
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(est.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${est.category} · ${est.neighborhood}, ${est.city}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = if (est.published) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (est.published) "Publicado" else "Pausado",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (est.published) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "${est.menuItems.size} platos en menú · Promedio ${Formatters.formatCop(est.averagePriceCop)} · ${if (est.supportsReservations) "Con reservas" else "Sin reservas"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(onClick = { onOpenDetail(est.id) }) {
                                Text("Ver ficha")
                            }
                            OutlinedButton(onClick = { onEdit(est) }) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Editar")
                            }
                            OutlinedButton(onClick = { onEditMenu(est) }) {
                                Icon(Icons.Filled.RestaurantMenu, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Menú y horarios")
                            }
                            OutlinedButton(onClick = { onCreatePromo(est) }) {
                                Icon(Icons.Filled.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Nueva oferta")
                            }
                            OutlinedButton(onClick = { onTogglePublished(est) }) {
                                Icon(
                                    imageVector = if (est.published) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (est.published) "Pausar" else "Publicar")
                            }
                            TextButton(onClick = { onDelete(est) }) {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Eliminar", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BusinessPromotionsTab(
    establishments: List<Establishment>,
    promotions: List<Promotion>,
    onAddPromo: (Establishment) -> Unit,
    onDeletePromo: (Promotion) -> Unit,
    onGoToLocals: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (establishments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.LocalOffer,
                    title = "Registra un local primero",
                    description = "Necesitas tener al menos un establecimiento registrado para publicar promociones y ofertas.",
                    actionLabel = "Ir a Mis Locales",
                    onAction = onGoToLocals
                )
            }
        } else {
            item {
                Button(
                    onClick = { onAddPromo(establishments.first()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("business_new_promo_button")
                ) {
                    Icon(Icons.Filled.LocalOffer, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Crear promoción para ${establishments.first().name}")
                }
            }

            if (promotions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.LocalOffer,
                        title = "Sin promociones activas",
                        description = "Crea descuentos o combos especiales en COP para atraer más clientes a tus locales."
                    )
                }
            } else {
                items(promotions, key = { "biz_promo_${it.id}" }) { promo ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${promo.discountBadge} · ${promo.establishmentName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(promo.title, style = MaterialTheme.typography.titleMedium)
                                Text(promo.description, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = promo.validUntilLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeletePromo(promo) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Eliminar promoción", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusinessReservationsTab(
    reservations: List<Reservation>,
    onUpdateStatus: (Reservation, ReservationStatus, String?) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (reservations.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.EventNote,
                    title = "Sin reservas recibidas",
                    description = "Cuando un usuario solicite una reserva en uno de tus locales, aparecerá aquí para que puedas confirmarla o rechazarla."
                )
            }
        } else {
            items(reservations, key = { "biz_res_${it.id}" }) { res ->
                val status = ReservationStatus.fromRaw(res.status)
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(res.establishmentName, style = MaterialTheme.typography.titleMedium)
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "${res.dateLabel} · ${res.timeLabel} · ${res.partySize} personas",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (!res.notes.isNullOrBlank()) {
                            Text(
                                text = "Nota del cliente: ${res.notes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (status == ReservationStatus.PENDIENTE || status == ReservationStatus.CONFIRMADA) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (status == ReservationStatus.PENDIENTE) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            onUpdateStatus(
                                                res,
                                                ReservationStatus.CONFIRMADA,
                                                "Reserva confirmada directamente por el establecimiento."
                                            )
                                        },
                                        label = { Text("Confirmar") }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            onUpdateStatus(
                                                res,
                                                ReservationStatus.RECHAZADA,
                                                "Sin disponibilidad en el horario solicitado."
                                            )
                                        },
                                        label = { Text("Rechazar") }
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onUpdateStatus(
                                            res,
                                            ReservationStatus.COMPLETADA,
                                            "Visita completada."
                                        )
                                    },
                                    label = { Text("Completada") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
