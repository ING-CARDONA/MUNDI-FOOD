package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.glassBorder
import com.example.ui.components.glassTint

@Composable
fun AccountTypeSelectorRow(
    selectedAccountType: String,
    onSelectAccountType: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AccountTypeOptionCard(
            icon = Icons.Filled.Person,
            title = "Usuario",
            subtitle = "Explorar locales y guardar favoritos",
            selected = selectedAccountType == "personal",
            onClick = { onSelectAccountType("personal") },
            modifier = Modifier
                .weight(1f)
                .testTag("auth_type_personal_card")
        )
        AccountTypeOptionCard(
            icon = Icons.Filled.Storefront,
            title = "Empresa o local",
            subtitle = "Publicar y gestionar tu negocio",
            selected = selectedAccountType == "empresa",
            onClick = { onSelectAccountType("empresa") },
            modifier = Modifier
                .weight(1f)
                .testTag("auth_type_business_card")
        )
    }
}

@Composable
private fun AccountTypeOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }
    val iconBg = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val iconTint = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 3.dp else 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = iconBg,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Seleccionado",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AccountSetupScreen(
    googleEmail: String,
    initialDisplayName: String,
    initialAccountType: String,
    initialCompanyName: String,
    initialCompanyNit: String,
    initialCompanyDescription: String,
    isUpgradingExistingUser: Boolean,
    isSaving: Boolean,
    externalError: String?,
    onSave: (
        accountType: String,
        displayName: String,
        companyName: String?,
        companyNit: String?,
        companyDescription: String?
    ) -> Unit,
    onSignOut: () -> Unit
) {
    var selectedType by rememberSaveable(initialAccountType) {
        mutableStateOf(if (initialAccountType == "empresa") "empresa" else "personal")
    }
    var displayName by rememberSaveable(initialDisplayName) {
        mutableStateOf(initialDisplayName)
    }
    var companyName by rememberSaveable(initialCompanyName) {
        mutableStateOf(initialCompanyName)
    }
    var companyNit by rememberSaveable(initialCompanyNit) {
        mutableStateOf(initialCompanyNit)
    }
    var companyDesc by rememberSaveable(initialCompanyDescription) {
        mutableStateOf(initialCompanyDescription)
    }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayedError = localError ?: externalError
    val isBusiness = selectedType == "empresa"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Image(
                    painter = painterResource(id = R.drawable.mundi_food_logo),
                    contentDescription = "Logotipo MUNDI FOOD",
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isUpgradingExistingUser && isBusiness) {
                        "Configura tu empresa o local"
                    } else {
                        "Elige tu perfil"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = googleEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }

            AccountTypeSelectorRow(
                selectedAccountType = selectedType,
                onSelectAccountType = {
                    selectedType = it
                    localError = null
                }
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = glassTint()),
                border = glassBorder()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isBusiness) {
                        Text(
                            text = "Cuenta de Usuario",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Solo necesitamos tu nombre para empezar a descubrir locales en MUNDI FOOD.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = {
                                if (it.length <= 80) {
                                    displayName = it
                                    localError = null
                                }
                            },
                            label = { Text("Tu nombre *") },
                            placeholder = { Text("Ej. Sofía Gómez") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_user_name_input")
                        )
                    } else {
                        Text(
                            text = "Información de tu empresa o local",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Configura los datos principales de tu negocio. Luego entrarás al Portal de Mi Empresa para registrar tus locales, menú en COP, horarios, promociones y reservas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = companyName,
                            onValueChange = {
                                if (it.length <= 120) {
                                    companyName = it
                                    localError = null
                                }
                            },
                            label = { Text("Nombre de la empresa o local *") },
                            placeholder = { Text("Ej. Café Cordillera SAS") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_company_name_input")
                        )
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = {
                                if (it.length <= 80) {
                                    displayName = it
                                    localError = null
                                }
                            },
                            label = { Text("Nombre del encargado *") },
                            placeholder = { Text("Ej. Juan Pérez") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_owner_name_input")
                        )
                        OutlinedTextField(
                            value = companyNit,
                            onValueChange = { if (it.length <= 40) companyNit = it },
                            label = { Text("NIT o identificación (opcional)") },
                            placeholder = { Text("Ej. 900123456-7") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_company_nit_input")
                        )
                        OutlinedTextField(
                            value = companyDesc,
                            onValueChange = { if (it.length <= 400) companyDesc = it },
                            label = { Text("Descripción del negocio (opcional)") },
                            placeholder = { Text("Ej. Cafetería de especialidad y panadería artesanal") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_company_desc_input")
                        )
                    }
                }
            }

            if (displayedError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = displayedError,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    localError = null
                    val cleanName = displayName.trim()
                    if (cleanName.isEmpty()) {
                        localError = "Ingresa tu nombre para continuar."
                        return@Button
                    }
                    if (isBusiness) {
                        val cleanCompany = companyName.trim()
                        if (cleanCompany.length < 2) {
                            localError = "Ingresa el nombre de tu empresa o local."
                            return@Button
                        }
                        onSave("empresa", cleanName, cleanCompany, companyNit.trim().ifBlank { null }, companyDesc.trim().ifBlank { null })
                    } else {
                        onSave("personal", cleanName, null, null, null)
                    }
                },
                enabled = !isSaving,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("setup_continue_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Guardando...")
                } else {
                    Text(
                        text = if (isBusiness) "Guardar y gestionar mi local" else "Entrar a MUNDI FOOD",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            TextButton(
                onClick = onSignOut,
                enabled = !isSaving,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("setup_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Usar otra cuenta de Google")
            }
        }
    }
}
