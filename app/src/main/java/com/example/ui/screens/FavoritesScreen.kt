package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.Establishment
import com.example.core.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EstablishmentCard
import com.example.ui.navigation.MundiMainViewModel

@Composable
fun FavoritesScreen(
    viewModel: MundiMainViewModel,
    onOpenEstablishment: (String) -> Unit,
    onNavigateToDiscover: () -> Unit
) {
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val establishments by viewModel.allEstablishments.collectAsStateWithLifecycle()

    val byId = remember(establishments) { establishments.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp)
    ) {
        Text("Tus Favoritos", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Sincronizados con tu cuenta de forma privada",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        when (val state = favoritesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                EmptyStateCard(
                    icon = Icons.Filled.FavoriteBorder,
                    title = "No se pudieron cargar tus favoritos",
                    description = state.message
                )
            }

            is UiState.Success -> {
                val itemsList = state.data
                if (itemsList.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.FavoriteBorder,
                        title = "Aún no tienes favoritos",
                        description = "Guarda restaurantes, cafeterías o panaderías con el corazón para volver rápido a sus menús y horarios.",
                        actionLabel = "Explorar lugares",
                        onAction = onNavigateToDiscover
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(itemsList, key = { it.establishmentId }) { fav ->
                            val fullEst = byId[fav.establishmentId] ?: Establishment(
                                id = fav.establishmentId,
                                name = fav.establishmentName,
                                category = fav.category,
                                city = fav.city,
                                rating = fav.rating,
                                coverImageUrl = fav.coverImageUrl
                            )
                            EstablishmentCard(
                                establishment = fullEst,
                                distanceLabel = viewModel.distanceLabelFor(fullEst),
                                isFavorite = true,
                                onToggleFavorite = { viewModel.toggleFavorite(fullEst) },
                                onClick = { onOpenEstablishment(fullEst.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
