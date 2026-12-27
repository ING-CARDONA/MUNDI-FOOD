package com.example.ui.screens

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.BusinessPlanRules
import com.example.core.model.isPending
import com.example.core.model.Establishment
import com.example.core.model.Promotion
import com.example.core.model.Reservation
import com.example.core.model.ReservationStatus
import com.example.core.model.UiState
import com.example.core.util.Formatters
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.GlassSegmentControl
import com.example.ui.components.glassBorder
import com.example.ui.navigation.MundiMainViewModel

private enum class BusinessSection(val label: String) {
    LOCALES("Locales"),
    OFERTAS("Ofertas"),
    RESERVAS("Reservas"),
    PLAN("Plan")
}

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
    val activePlan by viewModel.activeBusinessPlan.collectAsStateWithLifecycle()
    val subscription by viewModel.businessSubscription.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val myEstablishments = (establishmentsState as? UiState.Success)?.data ?: emptyList()
    val myPromotions = (promotionsState as? UiState.Success)?.data ?: emptyList()
    val myReservations = (reservationsState as? UiState.Success)?.data ?: emptyList()

    var section by remember { mutableStateOf(BusinessSection.LOCALES) }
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
                    Text(
                        text = profile?.companyName?.takeIf { it.isNotBlank() } ?: "Portal Empresarial",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    TextButton(onClick = { showActivateEmpresaSheet = true }) {
                        Text(if (isBusiness) "Datos" else "Activar")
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
                    description = "Registra tu marca o razón social para publicar tus locales, gestionar menús en COP, lanzar promociones y atender reservas.",
                    actionLabel = "Activar cuenta Empresa",
                    onAction = { showActivateEmpresaSheet = true }
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.companyName ?: "Mi Negocio",
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isBusiness) "Cuenta Empresa activa" else "Vista administrador",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        GlassPill(
                            text = if (subscription.isPending()) "Plan en revisión"
                            else "Plan ${activePlan.label}",
                            highlighted = true
                        )
                    }
                }
            }

            item {
                GlassSegmentControl(
                    options = BusinessSection.entries.map { section ->
                        if (section == BusinessSection.PLAN) section.label
                        else "${section.label} (${sectionCount(section, myEstablishments.size, myPromotions.size, myReservations.size)})"
                    },
                    selectedIndex = section.ordinal,
                    onSelect = { section = BusinessSection.entries[it] }
                )
            }

            when (section) {
                BusinessSection.LOCALES -> {
                    item {
                        Button(
                            onClick = {
                                if (BusinessPlanRules.canAddEstablishment(
                                        activePlan,
                                        myEstablishments.size,
                                        viewModel.isAdmin
                                    )
                                ) {
                                    showCreateEstablishment = true
                                } else {
                                    section = BusinessSection.PLAN
                                }
                            },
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
                    if (myEstablishments.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Storefront,
                                title = "Aún no tienes locales",
                                description = "Publica tu primer restaurante, cafetería o negocio gastronómico para que aparezca en Inicio, Descubre y el Mapa."
                            )
                        }
                    } else {
                        items(myEstablishments, key = { "biz_est_${it.id}" }) { est ->
                            BusinessEstablishmentCard(
                                establishment = est,
                                onOpenDetail = { onOpenEstablishment(est.id) },
                                onEdit = { editingEstablishment = est },
                                onEditMenu = { menuScheduleTarget = est },
                                onCreatePromo = { promoTargetEstablishment = est },
                                onTogglePublished = { viewModel.toggleEstablishmentPublished(est) },
                                onDelete = { deleteTargetEstablishment = est }
                            )
                        }
                    }
                }

                BusinessSection.OFERTAS -> {
                    if (myEstablishments.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.LocalOffer,
                                title = "Registra un local primero",
                                description = "Necesitas al menos un establecimiento para publicar promociones y ofertas.",
                                actionLabel = "Ir a Locales",
                                onAction = { section = BusinessSection.LOCALES }
                            )
                        }
                    } else {
                        item {
                            Button(
                                onClick = {
                                    if (BusinessPlanRules.canAddPromotion(
                                            activePlan,
                                            myPromotions.size,
                                            viewModel.isAdmin
                                        )
                                    ) {
                                        promoTargetEstablishment = myEstablishments.first()
                                    } else {
                                        section = BusinessSection.PLAN
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("business_new_promo_button")
                            ) {
                                Icon(Icons.Filled.LocalOffer, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Crear promoción")
                            }
                        }
                        if (myPromotions.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.LocalOffer,
                                    title = "Sin promociones activas",
                                    description = "Crea descuentos o combos especiales en COP para atraer más clientes."
                                )
                            }
                        } else {
                            items(myPromotions, key = { "biz_promo_${it.id}" }) { promo ->
                                BusinessPromotionCard(
                                    promotion = promo,
                                    onDelete = { viewModel.deleteBusinessPromotion(promo.id) }
                                )
                            }
                        }
                    }
                }

                BusinessSection.RESERVAS -> {
                    if (myReservations.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Filled.EventNote,
                                title = "Sin reservas recibidas",
                                description = "Cuando un usuario solicite una reserva en uno de tus locales, aparecerá aquí para confirmarla o rechazarla."
                            )
                        }
                    } else {
                        items(myReservations, key = { "biz_res_${it.id}" }) { res ->
                            BusinessReservationCard(
                                reservation = res,
                                onUpdateStatus = { status, note ->
                                    viewModel.manageReservationStatus(res, status, note)
                                }
                            )
                        }
                    }
                }

                BusinessSection.PLAN -> {
                    item {
                        BusinessPlansContent(
                            viewModel = viewModel,
                            establishmentCount = myEstablishments.size,
                            promotionCount = myPromotions.size
                        )
                    }
                }
            }
        }
    }
}

private fun sectionCount(section: BusinessSection, est: Int, promos: Int, res: Int): Int =
    when (section) {
        BusinessSection.LOCALES -> est
        BusinessSection.OFERTAS -> promos
        BusinessSection.RESERVAS -> res
        BusinessSection.PLAN -> 0
    }

@Composable
private fun BusinessEstablishmentCard(
    establishment: Establishment,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onEditMenu: () -> Unit,
    onCreatePromo: () -> Unit,
    onTogglePublished: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = establishment.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${establishment.category} · ${establishment.neighborhood.ifBlank { establishment.city }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                GlassPill(
                    text = if (establishment.published) "Publicado" else "Pausado",
                    highlighted = establishment.published
                )
            }

            Text(
                text = "${establishment.menuItems.size} platos · Promedio ${Formatters.formatCop(establishment.averagePriceCop)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactAction(Modifier.weight(1f), Icons.Filled.Visibility, "Ver ficha", onOpenDetail)
                CompactAction(Modifier.weight(1f), Icons.Filled.Edit, "Editar local", onEdit)
                CompactAction(Modifier.weight(1f), Icons.Filled.RestaurantMenu, "Menú y horarios", onEditMenu)
                CompactAction(Modifier.weight(1f), Icons.Filled.LocalOffer, "Nueva oferta", onCreatePromo)
                CompactAction(
                    modifier = Modifier.weight(1f),
                    icon = if (establishment.published) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    label = if (establishment.published) "Pausar local" else "Publicar local",
                    onClick = onTogglePublished
                )
                CompactAction(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.Delete,
                    label = "Eliminar local",
                    onClick = onDelete,
                    error = true
                )
            }
        }
    }
}

@Composable
private fun CompactAction(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    error: Boolean = false
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = glassBorder()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BusinessPromotionCard(
    promotion: Promotion,
    onDelete: () -> Unit
) {
    GlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GlassPill(text = "${promotion.discountBadge} · ${promotion.establishmentName}", highlighted = true)
                Text(promotion.title, style = MaterialTheme.typography.titleMedium)
                Text(promotion.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = promotion.validUntilLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Filled.Delete, contentDescription = "Eliminar promoción", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusinessReservationCard(
    reservation: Reservation,
    onUpdateStatus: (ReservationStatus, String?) -> Unit
) {
    val status = ReservationStatus.fromRaw(reservation.status)
    GlassCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(reservation.establishmentName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                GlassPill(text = status.label, highlighted = status == ReservationStatus.CONFIRMADA)
            }
            Text(
                text = "${reservation.dateLabel} · ${reservation.timeLabel} · ${reservation.partySize} personas",
                style = MaterialTheme.typography.bodyMedium
            )
            if (!reservation.notes.isNullOrBlank()) {
                Text(
                    text = "Nota: ${reservation.notes}",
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
                                    ReservationStatus.RECHAZADA,
                                    "Sin disponibilidad en el horario solicitado."
                                )
                            },
                            label = { Text("Rechazar") }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { onUpdateStatus(ReservationStatus.COMPLETADA, "Visita completada.") },
                        label = { Text("Completada") }
                    )
                }
            }
        }
    }
}
