package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.BusinessPlan
import com.example.core.model.GastronomyCategory
import com.example.core.model.ReservationStatus
import com.example.core.model.UiState
import com.example.ui.navigation.MundiMainViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminScreen(
    viewModel: MundiMainViewModel,
    onBack: () -> Unit
) {
    val reservationsState by viewModel.reservationsState.collectAsStateWithLifecycle()
    val currentRelease by viewModel.appRelease.collectAsStateWithLifecycle()
    val savedGithubRepo by viewModel.githubUpdateRepo.collectAsStateWithLifecycle()
    val isFetchingGithub by viewModel.isFetchingGithubAdmin.collectAsStateWithLifecycle()
    val pendingSubscriptions by viewModel.pendingBusinessSubscriptions.collectAsStateWithLifecycle()

    var githubRepoInput by remember { mutableStateOf("") }
    var releaseCodeText by remember { mutableStateOf((viewModel.currentVersionCode + 1).toString()) }
    var releaseVersionName by remember { mutableStateOf("") }
    var releaseApkUrl by remember { mutableStateOf("") }
    var releaseNotes by remember { mutableStateOf("") }
    var releaseSha256 by remember { mutableStateOf("") }
    var releaseForceUpdate by remember { mutableStateOf(false) }
    var releaseFormError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(savedGithubRepo) {
        if (githubRepoInput.isBlank() && savedGithubRepo.isNotBlank()) {
            githubRepoInput = savedGithubRepo
        }
    }

    LaunchedEffect(currentRelease) {
        currentRelease?.let { rel ->
            if (releaseVersionName.isBlank()) releaseVersionName = rel.latestVersionName
            if (releaseApkUrl.isBlank()) releaseApkUrl = rel.apkDownloadUrl
            if (releaseNotes.isBlank()) releaseNotes = rel.releaseNotes
            if (releaseSha256.isBlank()) releaseSha256 = rel.sha256Checksum.orEmpty()
            releaseCodeText = rel.latestVersionCode.toString()
            releaseForceUpdate = rel.forceUpdate
        }
    }

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(GastronomyCategory.RESTAURANTES.label) }
    var cuisineType by remember { mutableStateOf("Cocina colombiana") }
    var address by remember { mutableStateOf("") }
    var neighborhood by remember { mutableStateOf("Chapinero") }
    var city by remember { mutableStateOf("Bogotá") }
    var latitudeText by remember { mutableStateOf("4.6533") }
    var longitudeText by remember { mutableStateOf("-74.0586") }
    var phone by remember { mutableStateOf("+57 601 ") }
    var priceText by remember { mutableStateOf("45000") }
    var supportsRes by remember { mutableStateOf(true) }
    var verified by remember { mutableStateOf(true) }
    var formError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Administración ARCUS") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!viewModel.isAdmin) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Acceso restringido a administradores autorizados.",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(shape = MaterialTheme.shapes.large) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Publicar actualización de la app (OTA)", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Versión actual instalada: v${viewModel.currentVersionName} (${viewModel.currentVersionCode}). Puedes cargar el último APK desde GitHub Releases o publicar manualmente para todos los dispositivos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = githubRepoInput,
                            onValueChange = { if (it.length <= 160) githubRepoInput = it },
                            label = { Text("Repositorio GitHub (usuario/repo)") },
                            placeholder = { Text("miusuario/mundi-food") },
                            leadingIcon = { Icon(Icons.Filled.Code, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_github_repo_input")
                        )
                        OutlinedButton(
                            onClick = {
                                releaseFormError = null
                                viewModel.fetchGithubReleaseForAdmin(githubRepoInput) { rel ->
                                    releaseCodeText = rel.latestVersionCode.toString()
                                    releaseVersionName = rel.latestVersionName
                                    releaseApkUrl = rel.apkDownloadUrl
                                    releaseNotes = rel.releaseNotes
                                    releaseSha256 = rel.sha256Checksum.orEmpty()
                                    releaseForceUpdate = rel.forceUpdate
                                }
                            },
                            enabled = !isFetchingGithub && githubRepoInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("admin_load_github_release_button")
                        ) {
                            if (isFetchingGithub) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cargar última versión desde GitHub")
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = releaseCodeText,
                                onValueChange = { releaseCodeText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Código") },
                                placeholder = { Text("2") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = releaseVersionName,
                                onValueChange = { if (it.length <= 40) releaseVersionName = it },
                                label = { Text("Versión") },
                                placeholder = { Text("1.1.0") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = releaseApkUrl,
                            onValueChange = { if (it.length <= 500) releaseApkUrl = it },
                            label = { Text("URL HTTPS directa del APK") },
                            placeholder = { Text("https://.../mundi-food.apk") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = releaseNotes,
                            onValueChange = { if (it.length <= 1000) releaseNotes = it },
                            label = { Text("Novedades / cambios") },
                            placeholder = { Text("Mejoras en el mapa, correcciones y nuevas funciones...") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = releaseSha256,
                            onValueChange = { if (it.length <= 64) releaseSha256 = it.trim() },
                            label = { Text("SHA-256 opcional (64 hex)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Actualización obligatoria")
                            Switch(checked = releaseForceUpdate, onCheckedChange = { releaseForceUpdate = it })
                        }

                        if (releaseFormError != null) {
                            Text(
                                text = releaseFormError ?: "",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Button(
                            onClick = {
                                val code = releaseCodeText.toLongOrNull()
                                val urlClean = releaseApkUrl.trim()
                                val shaClean = releaseSha256.trim()
                                when {
                                    code == null || code !in 1L..1_000_000L ->
                                        releaseFormError = "Ingresa un código entero válido (>= 1)."
                                    releaseVersionName.trim().isEmpty() ->
                                        releaseFormError = "Ingresa el nombre de la versión (ej. 1.1.0)."
                                    urlClean.isNotEmpty() && !urlClean.startsWith("https://", ignoreCase = true) ->
                                        releaseFormError = "La URL del APK debe comenzar con https://"
                                    releaseNotes.trim().isEmpty() ->
                                        releaseFormError = "Escribe las novedades de la actualización."
                                    shaClean.isNotEmpty() && !Regex("^[a-fA-F0-9]{64}$").matches(shaClean) ->
                                        releaseFormError = "El hash SHA-256 debe tener exactamente 64 caracteres hexadecimales."
                                    else -> {
                                        releaseFormError = null
                                        viewModel.publishAppRelease(
                                            latestVersionCode = code,
                                            latestVersionName = releaseVersionName,
                                            apkDownloadUrl = urlClean,
                                            releaseNotes = releaseNotes,
                                            forceUpdate = releaseForceUpdate,
                                            sha256Checksum = shaClean.ifBlank { null }
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("admin_publish_release_button")
                        ) {
                            Icon(Icons.Filled.SystemUpdate, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Publicar actualización OTA")
                        }
                    }
                }
            }

            item {
                Card(shape = MaterialTheme.shapes.large) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Registrar establecimiento en Firestore", style = MaterialTheme.typography.titleLarge)

                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Descripción") }, modifier = Modifier.fillMaxWidth())

                        Text("Categoría", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GastronomyCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = category == cat.label,
                                    onClick = { category = cat.label },
                                    label = { Text(cat.label) }
                                )
                            }
                        }

                        OutlinedTextField(value = cuisineType, onValueChange = { cuisineType = it }, label = { Text("Tipo de cocina") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Dirección") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = neighborhood, onValueChange = { neighborhood = it }, label = { Text("Barrio") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Ciudad") }, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = latitudeText, onValueChange = { latitudeText = it }, label = { Text("Latitud") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = longitudeText, onValueChange = { longitudeText = it }, label = { Text("Longitud") }, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Teléfono") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Precio prom. COP") }, modifier = Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Acepta reservas")
                            Switch(checked = supportsRes, onCheckedChange = { supportsRes = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Verificado MUNDI")
                            Switch(checked = verified, onCheckedChange = { verified = it })
                        }

                        if (formError != null) {
                            Text(formError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            onClick = {
                                val lat = latitudeText.toDoubleOrNull()
                                val lon = longitudeText.toDoubleOrNull()
                                val price = priceText.toLongOrNull()
                                if (name.trim().length < 2 || description.trim().length < 5 || address.trim().length < 3 || lat == null || lon == null || price == null) {
                                    formError = "Completa todos los campos con coordenadas y precio COP válidos."
                                } else {
                                    formError = null
                                    val generatedId = "est_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}"
                                    viewModel.saveBusinessEstablishment(
                                        existingId = null,
                                        name = name,
                                        description = description,
                                        category = category,
                                        cuisineType = cuisineType,
                                        address = address,
                                        neighborhood = neighborhood,
                                        city = city,
                                        latitude = lat,
                                        longitude = lon,
                                        phone = phone,
                                        whatsapp = null,
                                        averagePriceCop = price,
                                        supportsReservations = supportsRes,
                                        published = true,
                                        coverImageUrl = "",
                                        verifiedFlagForAdmin = verified,
                                        popularFlagForAdmin = false
                                    ) {
                                        name = ""
                                        description = ""
                                        address = ""
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("admin_save_establishment_button")
                        ) {
                            Icon(Icons.Filled.AddBusiness, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Publicar establecimiento")
                        }
                    }
                }
            }

            item {
                Card(shape = MaterialTheme.shapes.large) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Solicitudes de planes de pago", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Confirma la referencia de pago y activa el plan del negocio. Las solicitudes pendientes también aparecen aquí en tiempo real.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (pendingSubscriptions.isEmpty()) {
                            Text(
                                text = "No hay solicitudes pendientes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            pendingSubscriptions.forEach { sub ->
                                val requested = BusinessPlan.fromRaw(sub.plan)
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Text(
                                        text = "Negocio: ${sub.userId.take(12)}…  ·  Plan ${requested.label}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Referencia de pago: ${sub.paymentReference.orEmpty()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { viewModel.activateBusinessPlan(sub.userId, requested) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Activar ${requested.label}")
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.rejectBusinessPlan(sub.userId) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Rechazar")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("Gestión de estados de reserva", style = MaterialTheme.typography.titleLarge)
            }

            val reservations = (reservationsState as? UiState.Success)?.data ?: emptyList()
            items(reservations, key = { "adm_${it.id}" }) { res ->
                val st = ReservationStatus.fromRaw(res.status)
                Card(shape = MaterialTheme.shapes.medium) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${res.establishmentName} · ${st.label}", style = MaterialTheme.typography.titleSmall)
                        Text("${res.dateLabel} ${res.timeLabel} · ${res.partySize} personas", style = MaterialTheme.typography.bodySmall)
                        if (st == ReservationStatus.PENDIENTE || st == ReservationStatus.CONFIRMADA) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (st == ReservationStatus.PENDIENTE) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            viewModel.manageReservationStatus(res, ReservationStatus.CONFIRMADA, "Confirmada desde administración MUNDI FOOD.")
                                        },
                                        label = { Text("Confirmar") }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            viewModel.manageReservationStatus(res, ReservationStatus.RECHAZADA, "Sin disponibilidad en ese horario.")
                                        },
                                        label = { Text("Rechazar") }
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        viewModel.manageReservationStatus(res, ReservationStatus.COMPLETADA, "Visita completada.")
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
