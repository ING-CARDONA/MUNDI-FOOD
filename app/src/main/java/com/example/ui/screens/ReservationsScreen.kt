package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.ReservationStatus
import com.example.core.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.openPhoneDialer
import com.example.ui.components.openWhatsAppOrExternal
import com.example.ui.navigation.MundiMainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReservationsScreen(
    viewModel: MundiMainViewModel,
    onBack: () -> Unit,
    onOpenEstablishment: (String) -> Unit
) {
    val context = LocalContext.current
    val reservationsState by viewModel.reservationsState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Historial de reservas") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            when (val state = reservationsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    EmptyStateCard(
                        icon = Icons.Filled.EventBusy,
                        title = "Error al cargar reservas",
                        description = state.message
                    )
                }

                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.EventBusy,
                            title = "Sin solicitudes de reserva",
                            description = "Cuando envíes una solicitud desde la ficha de un restaurante, su estado real aparecerá aquí."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.data, key = { it.id }) { res ->
                                val status = ReservationStatus.fromRaw(res.status)
                                val statusColor = when (status) {
                                    ReservationStatus.PENDIENTE -> MaterialTheme.colorScheme.secondary
                                    ReservationStatus.CONFIRMADA -> MaterialTheme.colorScheme.primary
                                    ReservationStatus.RECHAZADA, ReservationStatus.CANCELADA -> MaterialTheme.colorScheme.error
                                    ReservationStatus.COMPLETADA -> MaterialTheme.colorScheme.tertiary
                                }
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("reservation_card_${res.id}"),
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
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
                                            TextButton(onClick = { onOpenEstablishment(res.establishmentId) }) {
                                                Text(res.establishmentName, style = MaterialTheme.typography.titleMedium)
                                            }
                                            Surface(
                                                color = statusColor.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = status.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = statusColor,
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
                                                text = "Observaciones: ${res.notes}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!res.confirmationNote.isNullOrBlank()) {
                                            Text(
                                                text = res.confirmationNote,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { openPhoneDialer(context, res.establishmentPhone) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Llamar")
                                            }
                                            if (!res.establishmentWhatsapp.isNullOrBlank()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        openWhatsAppOrExternal(context, res.establishmentWhatsapp, res.establishmentName)
                                                    },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("WhatsApp")
                                                }
                                            }
                                            if (status == ReservationStatus.PENDIENTE || status == ReservationStatus.CONFIRMADA) {
                                                Spacer(modifier = Modifier.weight(1f))
                                                TextButton(
                                                    onClick = { viewModel.cancelReservation(res) },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("cancel_reservation_${res.id}")
                                                ) {
                                                    Text("Cancelar", color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
