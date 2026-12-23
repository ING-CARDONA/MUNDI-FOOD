package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.DiscoverFeedTab
import com.example.core.util.Formatters
import com.example.ui.components.CategoryPillRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EstablishmentCard
import com.example.ui.components.FilterBottomSheet
import com.example.ui.navigation.MundiMainViewModel

@Composable
fun DiscoverScreen(
    viewModel: MundiMainViewModel,
    onOpenEstablishment: (String) -> Unit,
    onOpenBusiness: () -> Unit
) {
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val allEstablishments by viewModel.allEstablishments.collectAsStateWithLifecycle()
    val filteredList by viewModel.filteredEstablishments.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    var showFiltersSheet by remember { mutableStateOf(false) }

    val activeFiltersCount = remember(filterState) {
        var count = 0
        if (filterState.selectedCategory != null) count++
        if (filterState.maxDistanceKm != null) count++
        if (filterState.maxPriceCop != null) count++
        if (filterState.minRating != null) count++
        if (filterState.openNowOnly) count++
        if (filterState.reservationsOnly) count++
        if (filterState.preferredTimeWindow != null) count++
        count
    }

    if (showFiltersSheet) {
        FilterBottomSheet(
            current = filterState,
            onDismiss = { showFiltersSheet = false },
            onApply = { updated -> viewModel.updateFilters { updated } },
            onReset = { viewModel.resetFilters() }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Descubre Colombia", style = MaterialTheme.typography.headlineMedium)
                IconButton(
                    onClick = { showFiltersSheet = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("discover_filters_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (activeFiltersCount > 0) {
                                Badge { Text(activeFiltersCount.toString()) }
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = "Filtros combinables")
                    }
                }
            }

            OutlinedTextField(
                value = filterState.query,
                onValueChange = { viewModel.updateQuery(it) },
                placeholder = { Text("Nombre, plato, categoría, barrio o palabra clave...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Buscar") },
                trailingIcon = {
                    if (filterState.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Borrar texto")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { viewModel.commitSearch(filterState.query) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_search_input")
            )

            if (recentSearches.isNotEmpty() && filterState.query.isBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(recentSearches.take(6)) { term ->
                            AssistChip(
                                onClick = { viewModel.commitSearch(term) },
                                label = { Text(term) }
                            )
                        }
                    }
                    TextButton(onClick = { viewModel.clearRecentSearches() }) {
                        Text("Borrar")
                    }
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = filterState.feedTab.ordinal,
            edgePadding = 16.dp
        ) {
            DiscoverFeedTab.entries.forEach { tab ->
                Tab(
                    selected = filterState.feedTab == tab,
                    onClick = { viewModel.updateFilters { it.copy(feedTab = tab) } },
                    text = { Text(tab.label) },
                    modifier = Modifier.testTag("discover_tab_${tab.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        CategoryPillRow(
            selectedCategory = filterState.selectedCategory,
            onSelectCategory = { cat -> viewModel.updateFilters { it.copy(selectedCategory = cat) } }
        )

        if (activeFiltersCount > 0) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filterState.maxDistanceKm?.let { km ->
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.updateFilters { it.copy(maxDistanceKm = null) } },
                            label = { Text("≤ $km km ×") }
                        )
                    }
                }
                filterState.maxPriceCop?.let { price ->
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.updateFilters { it.copy(maxPriceCop = null) } },
                            label = { Text("≤ ${Formatters.formatCop(price)} ×") }
                        )
                    }
                }
                filterState.minRating?.let { r ->
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.updateFilters { it.copy(minRating = null) } },
                            label = { Text("★ $r+ ×") }
                        )
                    }
                }
                if (filterState.openNowOnly) {
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.updateFilters { it.copy(openNowOnly = false) } },
                            label = { Text("Abierto ahora ×") }
                        )
                    }
                }
                if (filterState.reservationsOnly) {
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.updateFilters { it.copy(reservationsOnly = false) } },
                            label = { Text("Con reservas ×") }
                        )
                    }
                }
            }
        }

        Text(
            text = "${filteredList.size} ${if (filteredList.size == 1) "resultado" else "resultados"}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        if (allEstablishments.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Filled.Storefront,
                    title = "Aún no hay locales registrados",
                    description = "Cuando una empresa publique su primer restaurante, cafetería o negocio gastronómico, aparecerá aquí para explorar.",
                    actionLabel = "Registrar mi negocio",
                    onAction = onOpenBusiness,
                    modifier = Modifier.testTag("discover_empty_catalog_card")
                )
            }
        } else if (filteredList.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Filled.SearchOff,
                    title = "Sin coincidencias",
                    description = "Prueba ampliando la distancia, el presupuesto en COP o limpiando los filtros.",
                    actionLabel = "Restablecer filtros",
                    onAction = { viewModel.resetFilters() }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(filteredList, key = { it.id }) { est ->
                    EstablishmentCard(
                        establishment = est,
                        distanceLabel = viewModel.distanceLabelFor(est),
                        isFavorite = est.id in favoriteIds,
                        onToggleFavorite = { viewModel.toggleFavorite(est) },
                        onClick = { onOpenEstablishment(est.id) }
                    )
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
