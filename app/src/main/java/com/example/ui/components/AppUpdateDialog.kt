package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.AppUpdateDownloadState
import com.example.core.model.AppReleaseInfo
import com.example.ui.theme.MundiOpenGreen
import java.util.Locale

@Composable
fun AppUpdateDialog(
    release: AppReleaseInfo,
    currentVersionName: String,
    currentVersionCode: Int,
    downloadState: AppUpdateDownloadState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallClick: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val canDismiss = !release.forceUpdate && downloadState !is AppUpdateDownloadState.Downloading

    AlertDialog(
        onDismissRequest = {
            if (canDismiss) onDismiss()
        },
        modifier = Modifier.testTag("app_update_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Nueva versión disponible",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                val originSuffix = if (release.id.startsWith("github_")) " · GitHub" else ""
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (release.forceUpdate) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Text(
                        text = if (release.forceUpdate) {
                            "Actualización obligatoria · v${release.latestVersionName}$originSuffix"
                        } else {
                            "v$currentVersionName ($currentVersionCode) → v${release.latestVersionName} (${release.latestVersionCode})$originSuffix"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (release.forceUpdate) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Novedades:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = release.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (downloadState) {
                    is AppUpdateDownloadState.Downloading -> {
                        val mbDownloaded = String.format(Locale.US, "%.1f", downloadState.downloadedMb)
                        val progressLabel = if (downloadState.totalMb != null) {
                            val mbTotal = String.format(Locale.US, "%.1f", downloadState.totalMb)
                            "Descargando actualización: $mbDownloaded / $mbTotal MB"
                        } else {
                            "Descargando actualización: $mbDownloaded MB"
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = progressLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (downloadState.progressFraction != null) {
                                LinearProgressIndicator(
                                    progress = { downloadState.progressFraction },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    is AppUpdateDownloadState.NeedsInstallPermission -> {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Autoriza a MUNDI FOOD para instalar actualizaciones desde esta app.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    is AppUpdateDownloadState.ReadyToInstall -> {
                        Surface(
                            color = MundiOpenGreen.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MundiOpenGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Descarga lista. Toca Instalar para actualizar sin USB.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    is AppUpdateDownloadState.Error -> {
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    is AppUpdateDownloadState.Idle -> {
                        if (release.apkDownloadUrl.isBlank()) {
                            Text(
                                text = "Esta versión aún no tiene enlace APK directo publicado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (release.apkDownloadUrl.isNotBlank() && downloadState !is AppUpdateDownloadState.Downloading) {
                    TextButton(
                        onClick = onOpenInBrowser,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abrir enlace en el navegador")
                    }
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                is AppUpdateDownloadState.Downloading -> {
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("update_cancel_button")
                    ) {
                        Text("Cancelar descarga")
                    }
                }
                is AppUpdateDownloadState.NeedsInstallPermission -> {
                    Button(
                        onClick = onInstallClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("update_permission_button")
                    ) {
                        Text("Permitir e instalar")
                    }
                }
                is AppUpdateDownloadState.ReadyToInstall -> {
                    Button(
                        onClick = onInstallClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("update_install_button")
                    ) {
                        Text("Instalar ahora")
                    }
                }
                else -> {
                    Button(
                        onClick = onStartDownload,
                        enabled = release.apkDownloadUrl.isNotBlank(),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("update_download_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (downloadState is AppUpdateDownloadState.Error) "Reintentar" else "Actualizar")
                    }
                }
            }
        },
        dismissButton = {
            if (canDismiss) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("update_later_button")
                ) {
                    Text("Más tarde")
                }
            }
        }
    )
}

@Composable
fun ProfileUpdateCard(
    currentVersionName: String,
    currentVersionCode: Int,
    latestRelease: AppReleaseInfo?,
    isUpdateAvailable: Boolean,
    isChecking: Boolean,
    githubRepo: String,
    onSaveGithubRepo: (String, (Result<String>) -> Unit) -> Unit,
    onCheckUpdates: () -> Unit,
    onSyncAllLiveData: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showRepoDialog by remember { mutableStateOf(false) }
    var repoDraft by remember(githubRepo) { mutableStateOf(githubRepo) }
    var repoError by remember { mutableStateOf<String?>(null) }

    if (showRepoDialog) {
        AlertDialog(
            onDismissRequest = {
                showRepoDialog = false
                repoError = null
            },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Repositorio GitHub (OTA)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Vincula tu repositorio público de GitHub. Cada push a main/master genera un APK y un release automático mediante GitHub Actions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = repoDraft,
                        onValueChange = {
                            if (it.length <= 160) {
                                repoDraft = it
                                repoError = null
                            }
                        },
                        label = { Text("usuario/repositorio o URL HTTPS") },
                        placeholder = { Text("miusuario/mundi-food") },
                        singleLine = true,
                        isError = repoError != null,
                        supportingText = repoError?.let { msg -> { Text(msg) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_github_repo_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveGithubRepo(repoDraft) { result ->
                            result.fold(
                                onSuccess = {
                                    repoError = null
                                    showRepoDialog = false
                                },
                                onFailure = { err ->
                                    repoError = err.localizedMessage ?: "Repositorio inválido."
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("profile_save_github_repo_button")
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (githubRepo.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onSaveGithubRepo("") {
                                    repoDraft = ""
                                    repoError = null
                                    showRepoDialog = false
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Desvincular", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(
                        onClick = {
                            showRepoDialog = false
                            repoError = null
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Cancelar")
                    }
                }
            }
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_update_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (isUpdateAvailable) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Actualizaciones de la app",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Versión instalada: v$currentVersionName (código $currentVersionCode)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isUpdateAvailable) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MundiOpenGreen.copy(alpha = 0.14f)
                    }
                ) {
                    Text(
                        text = if (isUpdateAvailable) {
                            "v${latestRelease?.latestVersionName} lista"
                        } else {
                            "Al día"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUpdateAvailable) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MundiOpenGreen
                        },
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (isUpdateAvailable && latestRelease != null) {
                val originLabel = if (latestRelease.id.startsWith("github_")) "Origen: GitHub Releases" else "Origen: Servidor KRAKEN"
                Text(
                    text = "$originLabel · ${latestRelease.releaseNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onOpenUpdateDialog,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("profile_install_update_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Descargar e instalar v${latestRelease.latestVersionName}")
                }
            } else {
                Text(
                    text = "Las nuevas versiones publicadas en GitHub o en el servidor se detectan automáticamente sin conectar USB.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Code,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Repositorio GitHub",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = githubRepo.ifBlank { "Sin configurar" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = {
                        repoDraft = githubRepo
                        repoError = null
                        showRepoDialog = true
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("profile_edit_github_repo_button")
                ) {
                    Text(if (githubRepo.isBlank()) "Vincular" else "Cambiar")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCheckUpdates,
                    enabled = !isChecking,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("profile_check_update_button")
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buscar", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onSyncAllLiveData,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("profile_sync_data_button")
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sincronizar", maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(0.dp))
        }
    }
}
