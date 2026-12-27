package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.core.data.AuthManager
import com.example.core.model.GastronomyCategory
import com.example.core.model.UiState
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.GlassActionRow
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.GlassSegmentControl
import com.example.ui.components.ProfileUpdateCard
import com.example.ui.navigation.MundiMainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlin.math.roundToInt

private enum class ProfileSection(val label: String) {
    CUENTA("Cuenta"),
    PREFERENCIAS("Preferencias"),
    SISTEMA("Sistema")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: MundiMainViewModel,
    onOpenFavorites: () -> Unit,
    onOpenReservations: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBusiness: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenEstablishment: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val userReviewsState by viewModel.userReviewsState.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val reservationsState by viewModel.reservationsState.collectAsStateWithLifecycle()
    val locationState by viewModel.locationState.collectAsStateWithLifecycle()

    val currentAuthUser = Firebase.auth.currentUser
    val profile = (profileState as? UiState.Success)?.data

    var displayName by remember { mutableStateOf(currentAuthUser?.displayName ?: "Usuario MUNDI") }
    var phone by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Bogotá, Colombia") }
    var bio by remember { mutableStateOf("") }
    var radiusKm by remember { mutableIntStateOf(15) }
    var favCategories by remember { mutableStateOf(setOf("Restaurantes", "Cafeterías")) }
    var notifReservations by remember { mutableStateOf(true) }
    var notifPromotions by remember { mutableStateOf(true) }
    var notifNews by remember { mutableStateOf(true) }

    val isBusiness by viewModel.isBusinessAccount.collectAsStateWithLifecycle()
    val appRelease by viewModel.effectiveRelease.collectAsStateWithLifecycle()
    val githubRepo by viewModel.githubUpdateRepo.collectAsStateWithLifecycle()
    val isUpdateAvailable by viewModel.isUpdateAvailable.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val updateDownloadState by viewModel.updateDownloadState.collectAsStateWithLifecycle()

    var section by remember { mutableStateOf(ProfileSection.CUENTA) }
    var showMyReviewsDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBusinessSetupSheet by remember { mutableStateOf(false) }
    var showManualUpdateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(profile) {
        profile?.let {
            displayName = it.displayName
            phone = it.phone.orEmpty()
            city = it.city ?: "Bogotá, Colombia"
            bio = it.bio.orEmpty()
            radiusKm = it.preferredRadiusKm.toInt().coerceIn(1, 50)
            favCategories = it.favoriteCategories.toSet()
            notifReservations = it.notificationsReservations
            notifPromotions = it.notificationsPromotions
            notifNews = it.notificationsNews
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshLocation()
    }

    val favCount = (favoritesState as? UiState.Success)?.data?.size ?: 0
    val resCount = (reservationsState as? UiState.Success)?.data?.size ?: 0
    val myReviews = (userReviewsState as? UiState.Success)?.data ?: emptyList()

    if (showMyReviewsDialog) {
        AlertDialog(
            onDismissRequest = { showMyReviewsDialog = false },
            title = { Text("Mis reseñas (${myReviews.size})") },
            text = {
                if (myReviews.isEmpty()) {
                    Text("Todavía no has publicado reseñas.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        myReviews.take(8).forEach { rev ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showMyReviewsDialog = false
                                        onOpenEstablishment(rev.establishmentId)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rev.establishmentName, style = MaterialTheme.typography.titleSmall)
                                        Text("★ ${rev.rating} · ${rev.comment}", style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                    }
                                    IconButton(onClick = { viewModel.deleteReview(rev.id) }) {
                                        Icon(Icons.Filled.DeleteForever, contentDescription = "Eliminar reseña", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMyReviewsDialog = false }) { Text("Cerrar") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar cuenta y datos personales") },
            text = {
                Text("Esta acción eliminará permanentemente tu perfil, favoritos, historial de reservas, notificaciones, actividad y reseñas en MUNDI FOOD. ¿Deseas continuar?")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAccountAndData {
                            AuthManager.signOut(credentialManager, scope)
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Eliminar todo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            }
        )
    }

    if (showBusinessSetupSheet) {
        BusinessAccountSetupSheet(
            initialCompanyName = profile?.companyName.orEmpty(),
            initialNit = profile?.companyNit.orEmpty(),
            initialDescription = profile?.companyDescription.orEmpty(),
            isAlreadyBusiness = isBusiness,
            onDismiss = { showBusinessSetupSheet = false },
            onSave = { companyName, nit, desc ->
                viewModel.updateBusinessAccount("empresa", companyName, nit, desc) {
                    showBusinessSetupSheet = false
                    onOpenBusiness()
                }
            }
        )
    }

    if (showManualUpdateDialog && appRelease != null) {
        val rel = appRelease!!
        AppUpdateDialog(
            release = rel,
            currentVersionName = viewModel.currentVersionName,
            currentVersionCode = viewModel.currentVersionCode,
            downloadState = updateDownloadState,
            onStartDownload = { viewModel.startAppUpdateDownload(rel) },
            onCancelDownload = { viewModel.cancelAppUpdateDownload() },
            onInstallClick = { viewModel.launchPendingApkInstall() },
            onOpenInBrowser = { viewModel.openUpdateInBrowser(rel) },
            onDismiss = { showManualUpdateDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ProfileIdentityCard(
                displayName = profile?.displayName ?: currentAuthUser?.displayName ?: "Usuario MUNDI",
                email = profile?.email ?: currentAuthUser?.email.orEmpty(),
                photoUrl = profile?.photoUrl ?: currentAuthUser?.photoUrl?.toString(),
                badge = when {
                    viewModel.isAdmin -> "Admin · ARCUS"
                    isBusiness -> "Empresa · ${profile?.companyName ?: "Activa"}"
                    else -> "Cuenta personal"
                },
                favorites = favCount,
                reservations = resCount,
                reviews = myReviews.size
            )
        }

        item {
            GlassSegmentControl(
                options = ProfileSection.entries.map { it.label },
                selectedIndex = section.ordinal,
                onSelect = { section = ProfileSection.entries[it] }
            )
        }

        item {
            when (section) {
                ProfileSection.CUENTA -> GlassCard {
                    Column {
                        GlassActionRow(
                            icon = Icons.Filled.Favorite,
                            title = "Favoritos",
                            subtitle = "Tus lugares guardados",
                            trailing = "$favCount",
                            onClick = onOpenFavorites
                        )
                        ProfileDivider()
                        GlassActionRow(
                            icon = Icons.AutoMirrored.Filled.EventNote,
                            title = "Reservas",
                            subtitle = "Solicitudes y confirmaciones",
                            trailing = "$resCount",
                            onClick = onOpenReservations
                        )
                        ProfileDivider()
                        GlassActionRow(
                            icon = Icons.Filled.RateReview,
                            title = "Mis reseñas",
                            subtitle = "Opiniones publicadas",
                            trailing = "${myReviews.size}",
                            onClick = { showMyReviewsDialog = true }
                        )
                        ProfileDivider()
                        GlassActionRow(
                            icon = Icons.Filled.Notifications,
                            title = "Notificaciones",
                            subtitle = "Avisos y alertas",
                            onClick = onOpenNotifications
                        )
                        ProfileDivider()
                        GlassActionRow(
                            icon = Icons.Filled.Storefront,
                            title = if (isBusiness) "Portal de mi empresa" else "¿Tienes un negocio?",
                            subtitle = if (isBusiness) {
                                profile?.companyName ?: "Gestiona locales, menú y reservas"
                            } else {
                                "Publica tu local y gestiona tu plan"
                            },
                            onClick = {
                                if (isBusiness || viewModel.isAdmin) onOpenBusiness()
                                else showBusinessSetupSheet = true
                            }
                        )
                        if (isBusiness) {
                            ProfileDivider()
                            GlassActionRow(
                                icon = Icons.Filled.Storefront,
                                title = "Datos de empresa",
                                subtitle = profile?.companyNit?.takeIf { it.isNotBlank() }?.let { "NIT: $it" }
                                    ?: "Razón social y descripción",
                                onClick = { showBusinessSetupSheet = true }
                            )
                        }
                        if (viewModel.isAdmin) {
                            ProfileDivider()
                            GlassActionRow(
                                icon = Icons.Filled.AdminPanelSettings,
                                title = "Panel administrativo",
                                subtitle = "Gestión de locales, reservas y versión",
                                onClick = onOpenAdmin
                            )
                        }
                    }
                }

                ProfileSection.PREFERENCIAS -> GlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { if (it.length <= 80) displayName = it },
                            label = { Text("Nombre completo") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { if (it.length <= 30) phone = it },
                            label = { Text("Teléfono (opcional)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = city,
                            onValueChange = { if (it.length <= 80) city = it },
                            label = { Text("Ciudad principal") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bio,
                            onValueChange = { if (it.length <= 300) bio = it },
                            label = { Text("Preferencias gastronómicas") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Radio de búsqueda: $radiusKm km", style = MaterialTheme.typography.titleSmall)
                        Slider(
                            value = radiusKm.toFloat(),
                            onValueChange = { radiusKm = it.roundToInt().coerceIn(1, 50) },
                            valueRange = 1f..50f
                        )

                        Text("Categorías favoritas", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GastronomyCategory.entries.forEach { cat ->
                                val selected = cat.label in favCategories
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        favCategories = if (selected) favCategories - cat.label else favCategories + cat.label
                                    },
                                    label = { Text(cat.label) }
                                )
                            }
                        }

                        Text("Notificaciones", style = MaterialTheme.typography.titleSmall)
                        SwitchRow("Cambios de reservas", notifReservations) { notifReservations = it }
                        SwitchRow("Promociones y ofertas", notifPromotions) { notifPromotions = it }
                        SwitchRow("Novedades y nuevos lugares", notifNews) { notifNews = it }

                        Button(
                            onClick = {
                                viewModel.updateProfile(
                                    displayName = displayName,
                                    phone = phone,
                                    city = city,
                                    bio = bio,
                                    preferredRadiusKm = radiusKm,
                                    favoriteCategories = favCategories.toList(),
                                    notificationsReservations = notifReservations,
                                    notificationsPromotions = notifPromotions,
                                    notificationsNews = notifNews
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("save_profile_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Guardar cambios")
                        }
                    }
                }

                ProfileSection.SISTEMA -> GlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Ubicación", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        if (locationState.permissionGranted) "Activa · ${locationState.locationLabel}"
                                        else "No concedida",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        )
                                    )
                                }
                            ) {
                                Text(if (locationState.permissionGranted) "Actualizar" else "Activar")
                            }
                        }

                        ProfileDivider()
                        Text("Actualización manual de la app", style = MaterialTheme.typography.titleSmall)
                        ProfileUpdateCard(
                            currentVersionName = viewModel.currentVersionName,
                            currentVersionCode = viewModel.currentVersionCode,
                            latestRelease = appRelease,
                            isUpdateAvailable = isUpdateAvailable,
                            isChecking = isCheckingUpdate,
                            githubRepo = githubRepo,
                            onSaveGithubRepo = { repoInput, onResult ->
                                viewModel.saveGithubUpdateRepo(repoInput, onResult)
                            },
                            onCheckUpdates = { viewModel.checkForAppUpdate(manual = true) },
                            onSyncAllLiveData = { viewModel.syncAllLiveData() },
                            onOpenUpdateDialog = { showManualUpdateDialog = true }
                        )

                        ProfileDivider()
                        OutlinedButton(
                            onClick = { AuthManager.signOut(credentialManager, scope) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cerrar sesión")
                        }
                        TextButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("delete_account_button")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Eliminar cuenta y datos", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileDivider() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
        shape = CircleShape
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp))
    }
}

@Composable
private fun ProfileIdentityCard(
    displayName: String,
    email: String,
    photoUrl: String?,
    badge: String,
    favorites: Int,
    reservations: Int,
    reviews: Int
) {
    GlassCard {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!photoUrl.isNullOrBlank()) {
                    SubcomposeAsyncImage(
                        model = photoUrl,
                        contentDescription = "Foto de perfil",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape),
                        error = {
                            Image(
                                painter = painterResource(id = R.drawable.mundi_food_logo),
                                contentDescription = "Avatar MUNDI FOOD",
                                modifier = Modifier.size(64.dp).clip(CircleShape)
                            )
                        }
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.mundi_food_logo),
                        contentDescription = "Avatar MUNDI FOOD",
                        modifier = Modifier.size(64.dp).clip(CircleShape)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1
                    )
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    GlassPill(text = badge, highlighted = true)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ProfileStat("Favoritos", favorites)
                ProfileStat("Reservas", reservations)
                ProfileStat("Reseñas", reviews)
            }
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
