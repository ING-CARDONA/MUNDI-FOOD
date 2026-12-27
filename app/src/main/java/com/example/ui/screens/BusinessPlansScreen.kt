package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.BusinessPlan
import com.example.core.model.BusinessPlanRules
import com.example.core.model.isPending
import com.example.core.util.Formatters
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.navigation.MundiMainViewModel

@Composable
fun BusinessPlansContent(
    viewModel: MundiMainViewModel,
    establishmentCount: Int,
    promotionCount: Int
) {
    val subscription by viewModel.businessSubscription.collectAsStateWithLifecycle()
    val activePlan by viewModel.activeBusinessPlan.collectAsStateWithLifecycle()
    val pending = subscription.isPending()
    val requestedPlan = BusinessPlan.fromRaw(subscription.plan)

    var checkoutPlan by remember { mutableStateOf<BusinessPlan?>(null) }
    var paymentReference by remember { mutableStateOf("") }
    var referenceError by remember { mutableStateOf<String?>(null) }

    if (checkoutPlan != null) {
        val plan = checkoutPlan!!
        AlertDialog(
            onDismissRequest = {
                checkoutPlan = null
                paymentReference = ""
                referenceError = null
            },
            icon = { Icon(Icons.Filled.WorkspacePremium, contentDescription = null) },
            title = { Text("Activar plan ${plan.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Precio mensual: ${Formatters.formatCop(plan.monthlyPriceCop)}. El cobro se coordina con ARCUS; registra la referencia de tu pago o transferencia para que el equipo confirme la activación.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = paymentReference,
                        onValueChange = {
                            paymentReference = it.take(80)
                            referenceError = null
                        },
                        label = { Text("Referencia de pago o comprobante") },
                        placeholder = { Text("Ej. TRF-482910 o últimos 4 dígitos") },
                        singleLine = true,
                        isError = referenceError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (referenceError != null) {
                        Text(
                            text = referenceError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (paymentReference.trim().length < 4) {
                            referenceError = "Ingresa una referencia de al menos 4 caracteres."
                            return@Button
                        }
                        viewModel.requestBusinessPlan(plan, paymentReference) { ok ->
                            if (ok) {
                                checkoutPlan = null
                                paymentReference = ""
                                referenceError = null
                            }
                        }
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Enviar solicitud")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    checkoutPlan = null
                    paymentReference = ""
                    referenceError = null
                }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassCard {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tu plan actual", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = activePlan.label,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    GlassPill(
                        text = if (pending) "Solicitud pendiente" else "Activo",
                        highlighted = !pending
                    )
                }

                if (pending) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Plan ${requestedPlan.label} en revisión · Ref: ${subscription.paymentReference.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.requestBusinessPlan(BusinessPlan.GRATIS, "") {}
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Cancelar solicitud y seguir en Gratis")
                    }
                }

                PlanUsageRow(
                    label = "Locales publicados",
                    used = establishmentCount,
                    limit = activePlan.maxEstablishments
                )
                PlanUsageRow(
                    label = "Promociones activas",
                    used = promotionCount,
                    limit = activePlan.maxPromotions
                )
            }
        }

        BusinessPlan.entries.forEach { plan ->
            val isCurrentActive = !pending && activePlan == plan
            GlassCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plan.label,
                                style = MaterialTheme.typography.titleLarge,
                                color = if (plan.highlighted) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = plan.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (plan.highlighted) {
                            GlassPill(text = "Recomendado", highlighted = true)
                        }
                    }

                    Text(
                        text = if (plan.monthlyPriceCop == 0L) "Gratis"
                        else "${Formatters.formatCop(plan.monthlyPriceCop)} / mes",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )

                    plan.features.forEach { feature ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = feature,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    if (isCurrentActive) {
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Text("Plan actual")
                        }
                    } else {
                        Button(
                            onClick = {
                                if (plan == BusinessPlan.GRATIS) {
                                    viewModel.requestBusinessPlan(BusinessPlan.GRATIS, "") {}
                                } else {
                                    checkoutPlan = plan
                                }
                            },
                            colors = if (plan.highlighted) ButtonDefaults.buttonColors()
                            else ButtonDefaults.outlinedButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Text(
                                if (plan == BusinessPlan.GRATIS) "Volver al plan Gratis"
                                else "Solicitar plan ${plan.label}"
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "Los planes de pago se activan tras confirmar el pago con ARCUS. No se realizan cobros automáticos desde la app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PlanUsageRow(label: String, used: Int, limit: Int) {
    val unlimited = limit < 0
    val progress = if (unlimited) 0.08f else (used.toFloat() / limit.coerceAtLeast(1)).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "$used / ${BusinessPlanRules.limitLabel(limit)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(50)),
            color = if (!unlimited && used >= limit) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        )
    }
}
