package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MyLocation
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.ColombianCatalogSeed
import com.example.core.model.DaySchedule
import com.example.core.model.Establishment
import com.example.core.model.GastronomyCategory
import com.example.core.model.MenuCategory
import com.example.core.model.MenuItem
import com.example.core.util.Formatters

data class EstablishmentFormResult(
    val name: String,
    val description: String,
    val category: String,
    val cuisineType: String,
    val address: String,
    val neighborhood: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val phone: String,
    val whatsapp: String?,
    val averagePriceCop: Long,
    val supportsReservations: Boolean,
    val published: Boolean,
    val coverImageUrl: String,
    val defaultSchedule: List<DaySchedule>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessAccountSetupSheet(
    initialCompanyName: String,
    initialNit: String,
    initialDescription: String,
    isAlreadyBusiness: Boolean,
    onDismiss: () -> Unit,
    onSave: (companyName: String, companyNit: String?, companyDescription: String?) -> Unit
) {
    var companyName by remember(initialCompanyName) { mutableStateOf(initialCompanyName) }
    var companyNit by remember(initialNit) { mutableStateOf(initialNit) }
    var companyDesc by remember(initialDescription) { mutableStateOf(initialDescription) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isAlreadyBusiness) "Datos de tu Empresa" else "Activar cuenta Empresa",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Con una cuenta Empresa puedes registrar tus restaurantes o locales, publicar menús en COP, crear promociones y confirmar reservas.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = companyName,
                onValueChange = { if (it.length <= 120) { companyName = it; errorMsg = null } },
                label = { Text("Nombre de la empresa o marca *") },
                placeholder = { Text("Ej. Café Cordillera SAS") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("business_company_name_input")
            )

            OutlinedTextField(
                value = companyNit,
                onValueChange = { if (it.length <= 40) companyNit = it },
                label = { Text("NIT o identificación (opcional)") },
                placeholder = { Text("Ej. 900123456-7") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = companyDesc,
                onValueChange = { if (it.length <= 400) companyDesc = it },
                label = { Text("Descripción del negocio (opcional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg != null) {
                Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        if (companyName.trim().length < 2) {
                            errorMsg = "Ingresa al menos 2 caracteres para el nombre de tu empresa."
                        } else {
                            onSave(companyName, companyNit, companyDesc)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("business_activate_confirm_button")
                ) {
                    Text(if (isAlreadyBusiness) "Guardar" else "Activar Empresa")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BusinessEstablishmentEditorSheet(
    existing: Establishment?,
    currentLat: Double,
    currentLon: Double,
    currentLocationLabel: String,
    onDismiss: () -> Unit,
    onSave: (EstablishmentFormResult) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: GastronomyCategory.RESTAURANTES.label) }
    var cuisineType by remember(existing) { mutableStateOf(existing?.cuisineType ?: "Cocina colombiana") }
    var address by remember(existing) { mutableStateOf(existing?.address.orEmpty()) }
    var neighborhood by remember(existing) { mutableStateOf(existing?.neighborhood.orEmpty()) }
    var city by remember(existing) { mutableStateOf(existing?.city ?: "Bogotá") }
    var latitudeText by remember(existing) { mutableStateOf((existing?.latitude ?: currentLat).toString()) }
    var longitudeText by remember(existing) { mutableStateOf((existing?.longitude ?: currentLon).toString()) }
    var phone by remember(existing) { mutableStateOf(existing?.phone ?: "+57 ") }
    var whatsapp by remember(existing) { mutableStateOf(existing?.whatsapp.orEmpty()) }
    var priceText by remember(existing) { mutableStateOf((existing?.averagePriceCop ?: 35000L).toString()) }
    var coverImageUrl by remember(existing) { mutableStateOf(existing?.coverImageUrl.orEmpty()) }
    var supportsReservations by remember(existing) { mutableStateOf(existing?.supportsReservations ?: true) }
    var published by remember(existing) { mutableStateOf(existing?.published ?: true) }
    var formError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (existing == null) "Registrar establecimiento" else "Editar ${existing.name}",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 120) name = it },
                label = { Text("Nombre del local *") },
                modifier = Modifier.fillMaxWidth().testTag("biz_est_name_input")
            )
            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 800) description = it },
                label = { Text("Descripción *") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Categoría gastronómica", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GastronomyCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat.label,
                        onClick = { category = cat.label },
                        label = { Text(cat.label) }
                    )
                }
            }

            OutlinedTextField(
                value = cuisineType,
                onValueChange = { if (it.length <= 60) cuisineType = it },
                label = { Text("Especialidad / tipo de cocina *") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = address,
                onValueChange = { if (it.length <= 160) address = it },
                label = { Text("Dirección *") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = neighborhood,
                    onValueChange = { if (it.length <= 80) neighborhood = it },
                    label = { Text("Barrio *") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { if (it.length <= 80) city = it },
                    label = { Text("Ciudad *") },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedButton(
                onClick = {
                    latitudeText = currentLat.toString()
                    longitudeText = currentLon.toString()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Usar ubicación actual ($currentLocationLabel)")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = latitudeText,
                    onValueChange = { latitudeText = it },
                    label = { Text("Latitud *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = longitudeText,
                    onValueChange = { longitudeText = it },
                    label = { Text("Longitud *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { if (it.length <= 40) phone = it },
                    label = { Text("Teléfono *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { if (it.length <= 40) whatsapp = it },
                    label = { Text("WhatsApp (opc.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it.filter { c -> c.isDigit() } },
                label = { Text("Precio promedio en COP *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = coverImageUrl,
                onValueChange = { if (it.length <= 500) coverImageUrl = it },
                label = { Text("URL de foto portada (opcional)") },
                placeholder = { Text("https://...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Aceptar solicitudes de reservas")
                Switch(checked = supportsReservations, onCheckedChange = { supportsReservations = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Visible en el catálogo público")
                Switch(checked = published, onCheckedChange = { published = it })
            }

            if (formError != null) {
                Text(formError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    val lat = latitudeText.trim().toDoubleOrNull()
                    val lon = longitudeText.trim().toDoubleOrNull()
                    val price = priceText.trim().toLongOrNull()
                    when {
                        name.trim().length < 2 -> formError = "El nombre debe tener al menos 2 caracteres."
                        description.trim().length < 5 -> formError = "La descripción debe tener al menos 5 caracteres."
                        cuisineType.trim().length < 2 -> formError = "Indica el tipo de cocina."
                        address.trim().length < 3 -> formError = "Ingresa una dirección válida."
                        neighborhood.trim().length < 2 -> formError = "Ingresa el barrio."
                        city.trim().length < 2 -> formError = "Ingresa la ciudad."
                        phone.trim().length < 3 -> formError = "Ingresa un teléfono válido."
                        lat == null || lat !in -90.0..90.0 -> formError = "Latitud inválida."
                        lon == null || lon !in -180.0..180.0 -> formError = "Longitud inválida."
                        price == null || price < 1000L -> formError = "Ingresa un precio promedio válido desde $1.000 COP."
                        else -> {
                            formError = null
                            onSave(
                                EstablishmentFormResult(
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
                                    whatsapp = whatsapp.ifBlank { null },
                                    averagePriceCop = price,
                                    supportsReservations = supportsReservations,
                                    published = published,
                                    coverImageUrl = coverImageUrl,
                                    defaultSchedule = ColombianCatalogSeed.standardWeekSchedule()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("biz_est_save_button")
            ) {
                Text(if (existing == null) "Publicar establecimiento" else "Guardar cambios")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MenuAndScheduleEditorSheet(
    establishment: Establishment,
    onDismiss: () -> Unit,
    onSave: (List<MenuItem>, List<DaySchedule>) -> Unit
) {
    var menuList by remember(establishment) { mutableStateOf(establishment.menuItems) }
    var scheduleList by remember(establishment) {
        mutableStateOf(
            establishment.schedule.ifEmpty { ColombianCatalogSeed.standardWeekSchedule() }
        )
    }

    var dishName by remember { mutableStateOf("") }
    var dishDesc by remember { mutableStateOf("") }
    var dishPrice by remember { mutableStateOf("25000") }
    var dishCategory by remember { mutableStateOf(MenuCategory.PLATOS_PRINCIPALES) }
    var dishError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Menú y horarios · ${establishment.name}", style = MaterialTheme.typography.titleLarge)

            Text("Agregar plato o producto al menú", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = dishName,
                onValueChange = { if (it.length <= 120) dishName = it },
                label = { Text("Nombre del plato o bebida") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = dishDesc,
                onValueChange = { if (it.length <= 300) dishDesc = it },
                label = { Text("Descripción breve") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = dishPrice,
                onValueChange = { dishPrice = it.filter { c -> c.isDigit() } },
                label = { Text("Precio en COP") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MenuCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = dishCategory == cat,
                        onClick = { dishCategory = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            if (dishError != null) {
                Text(dishError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            OutlinedButton(
                onClick = {
                    val price = dishPrice.toLongOrNull()
                    if (dishName.trim().length < 2 || price == null || price < 500L) {
                        dishError = "Ingresa nombre y precio válido desde $500 COP."
                    } else {
                        dishError = null
                        val newItem = MenuItem(
                            id = "dish_${System.currentTimeMillis()}",
                            name = dishName.trim(),
                            description = dishDesc.trim().ifBlank { dishCategory.label },
                            priceCop = price,
                            category = dishCategory,
                            imageUrl = establishment.coverImageUrl,
                            available = true
                        )
                        menuList = menuList + newItem
                        dishName = ""
                        dishDesc = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Agregar al menú")
            }

            if (menuList.isNotEmpty()) {
                Text("Productos actuales (${menuList.size})", style = MaterialTheme.typography.titleSmall)
                menuList.forEach { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.name} · ${Formatters.formatCop(item.priceCop)}", style = MaterialTheme.typography.titleSmall)
                                Text(item.category.label, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = {
                                menuList = menuList.map {
                                    if (it.id == item.id) it.copy(available = !it.available) else it
                                }
                            }) {
                                Text(if (item.available) "Disponible" else "Agotado")
                            }
                            IconButton(onClick = { menuList = menuList.filterNot { it.id == item.id } }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Quitar plato", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            Text("Horarios de atención por día", style = MaterialTheme.typography.titleSmall)
            scheduleList.forEach { day ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (day.closedAllDay) "${day.dayName}: Cerrado"
                        else "${day.dayName}: %02d:%02d - %02d:%02d".format(day.openHour, day.openMinute, day.closeHour, day.closeMinute),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = !day.closedAllDay,
                        onCheckedChange = { isOpen ->
                            scheduleList = scheduleList.map {
                                if (it.dayOfWeekIso == day.dayOfWeekIso) it.copy(closedAllDay = !isOpen) else it
                            }
                        }
                    )
                }
            }

            Button(
                onClick = { onSave(menuList, scheduleList) },
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
            ) {
                Text("Guardar menú y horarios")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessPromotionEditorSheet(
    establishment: Establishment,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        discountBadge: String,
        validUntilLabel: String,
        conditions: String,
        promoPriceCop: Long?,
        originalPriceCop: Long?
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var badge by remember { mutableStateOf("20% DCTO") }
    var validUntil by remember { mutableStateOf("Válido todo este mes") }
    var conditions by remember { mutableStateOf("Aplica en punto de venta mostrando MUNDI FOOD.") }
    var promoPrice by remember { mutableStateOf("") }
    var originalPrice by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Nueva promoción · ${establishment.name}", style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(value = title, onValueChange = { if (it.length <= 120) title = it }, label = { Text("Título de la oferta *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = badge, onValueChange = { if (it.length <= 40) badge = it }, label = { Text("Etiqueta (ej. 2x1, 20% DCTO) *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = description, onValueChange = { if (it.length <= 500) description = it }, label = { Text("Descripción *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = validUntil, onValueChange = { if (it.length <= 60) validUntil = it }, label = { Text("Vigencia *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = conditions, onValueChange = { if (it.length <= 300) conditions = it }, label = { Text("Condiciones *") }, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = promoPrice,
                    onValueChange = { promoPrice = it.filter { c -> c.isDigit() } },
                    label = { Text("Precio oferta COP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = originalPrice,
                    onValueChange = { originalPrice = it.filter { c -> c.isDigit() } },
                    label = { Text("Precio normal COP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            if (errorMsg != null) {
                Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    if (title.trim().length < 2 || description.trim().length < 5 || badge.trim().length < 2) {
                        errorMsg = "Completa título, etiqueta y descripción."
                    } else {
                        errorMsg = null
                        onSave(
                            title,
                            description,
                            badge,
                            validUntil,
                            conditions,
                            promoPrice.toLongOrNull(),
                            originalPrice.toLongOrNull()
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
            ) {
                Text("Publicar promoción")
            }
        }
    }
}
