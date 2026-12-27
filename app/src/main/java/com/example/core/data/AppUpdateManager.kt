package com.example.core.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.core.model.AppReleaseInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

sealed interface AppUpdateDownloadState {
    data object Idle : AppUpdateDownloadState
    data class Downloading(
        val progressFraction: Float?,
        val downloadedMb: Double,
        val totalMb: Double?
    ) : AppUpdateDownloadState
    data class ReadyToInstall(val apkFile: File) : AppUpdateDownloadState
    data class NeedsInstallPermission(val apkFile: File) : AppUpdateDownloadState
    data class Error(val message: String) : AppUpdateDownloadState
}

/**
 * Handles real in-app APK OTA updates over HTTPS with URL safety validation,
 * canonical cache confinement, optional SHA-256 verification, and FileProvider installation.
 */
object AppUpdateManager {

    const val OFFICIAL_SITE_URL = "https://ing-cardona.github.io/MUNDI-FOOD/"

    private const val UPDATES_DIR = "updates"
    private const val APK_FILENAME = "mundi_food_update.apk"
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L
    private const val MAX_REDIRECTS = 5
    private const val USER_AGENT = "MundiFoodUpdater/1.0 (Android)"
    private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")

    fun isUpdateAvailable(release: AppReleaseInfo?, currentVersionCode: Int): Boolean {
        return release != null && release.latestVersionCode > currentVersionCode.toLong()
    }

    fun isValidChecksumFormat(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        return clean.isEmpty() || SHA256_REGEX.matches(clean)
    }

    fun validateHttpsDownloadUrl(rawUrl: String): Result<URL> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Esta versión aún no tiene enlace de descarga APK."))
        }
        val parsed = try {
            URL(trimmed)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("El enlace de descarga no tiene un formato válido."))
        }

        if (!parsed.protocol.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Por seguridad, el enlace de actualización debe usar HTTPS."))
        }
        if (parsed.userInfo != null) {
            return Result.failure(IllegalArgumentException("El enlace no debe incluir credenciales incrustadas."))
        }

        val host = parsed.host?.lowercase()?.trim().orEmpty()
        if (host.isEmpty() || isBlockedHostLiteral(host)) {
            return Result.failure(IllegalArgumentException("El servidor de actualización no está permitido."))
        }

        return Result.success(parsed)
    }

    private fun isBlockedHostLiteral(host: String): Boolean {
        if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "0.0.0.0" || host.endsWith(".local")) {
            return true
        }
        // Check literal IPv4 private/link-local/loopback ranges without doing DNS on main thread
        val ipv4Match = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matchEntire(host)
        if (ipv4Match != null) {
            val a = ipv4Match.groupValues[1].toIntOrNull() ?: return true
            val b = ipv4Match.groupValues[2].toIntOrNull() ?: return true
            if (a == 0 || a == 10 || a == 127) return true
            if (a == 169 && b == 254) return true
            if (a == 172 && b in 16..31) return true
            if (a == 192 && b == 168) return true
        }
        return false
    }

    private fun isResolvedHostSafe(host: String): Boolean {
        return try {
            val addresses = InetAddress.getAllByName(host)
            addresses.isNotEmpty() && addresses.none { addr ->
                addr.isLoopbackAddress ||
                    addr.isAnyLocalAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (AppUpdateDownloadState.Downloading) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val initialUrl = validateHttpsDownloadUrl(release.apkDownloadUrl)
            .getOrElse { return@withContext Result.failure(it) }

        val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        val targetFile = File(updatesDir, APK_FILENAME)
        val canonicalBase = updatesDir.canonicalPath + File.separator
        if (!targetFile.canonicalPath.startsWith(canonicalBase)) {
            return@withContext Result.failure(SecurityException("Ruta temporal de actualización inválida."))
        }

        if (targetFile.exists()) {
            targetFile.delete()
        }

        var conn: HttpURLConnection? = null
        try {
            var currentUrl = initialUrl
            var redirectCount = 0

            while (true) {
                coroutineContext.ensureActive()
                if (!isResolvedHostSafe(currentUrl.host)) {
                    return@withContext Result.failure(IllegalArgumentException("No se pudo validar el servidor HTTPS de descarga."))
                }

                conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", USER_AGENT)
                }

                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    if (redirectCount >= MAX_REDIRECTS) {
                        return@withContext Result.failure(IllegalStateException("Demasiadas redirecciones al descargar la actualización."))
                    }
                    val location = conn.getHeaderField("Location").orEmpty()
                    val nextUrl = URL(currentUrl, location)
                    validateHttpsDownloadUrl(nextUrl.toString())
                        .getOrElse { return@withContext Result.failure(it) }
                    conn.disconnect()
                    conn = null
                    currentUrl = nextUrl
                    redirectCount++
                    continue
                }

                if (code !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("No se pudo descargar el APK (HTTP $code)."))
                }
                break
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L }
            if (totalBytes != null && totalBytes > MAX_APK_BYTES) {
                return@withContext Result.failure(IllegalStateException("El archivo de actualización excede el tamaño máximo permitido."))
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloadedBytes = 0L
            var lastReportMillis = 0L

            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        downloadedBytes += read
                        if (downloadedBytes > MAX_APK_BYTES) {
                            throw IllegalStateException("El archivo descargado excede el tamaño máximo permitido.")
                        }
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)

                        val now = System.currentTimeMillis()
                        if (now - lastReportMillis >= 150L || (totalBytes != null && downloadedBytes >= totalBytes)) {
                            lastReportMillis = now
                            val fraction = totalBytes?.let { (downloadedBytes.toFloat() / it.toFloat()).coerceIn(0f, 1f) }
                            onProgress(
                                AppUpdateDownloadState.Downloading(
                                    progressFraction = fraction,
                                    downloadedMb = downloadedBytes / (1024.0 * 1024.0),
                                    totalMb = totalBytes?.let { it / (1024.0 * 1024.0) }
                                )
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (downloadedBytes < 1024L) {
                targetFile.delete()
                return@withContext Result.failure(IllegalStateException("El archivo descargado está vacío o incompleto."))
            }

            val expectedSha = release.sha256Checksum?.trim().orEmpty()
            if (expectedSha.isNotEmpty()) {
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    targetFile.delete()
                    return@withContext Result.failure(
                        SecurityException("La verificación de integridad (SHA-256) no coincide. Descarga cancelada.")
                    )
                }
            }

            Result.success(targetFile)
        } catch (e: CancellationException) {
            targetFile.delete()
            throw e
        } catch (e: Exception) {
            targetFile.delete()
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownAppSourcesSettings(context: Context): Result<Unit> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> {
        return try {
            val updatesDir = File(context.cacheDir, UPDATES_DIR).canonicalPath + File.separator
            if (!apkFile.exists() || !apkFile.canonicalPath.startsWith(updatesDir)) {
                return Result.failure(IllegalStateException("El archivo APK ya no está disponible. Descárgalo de nuevo."))
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: ActivityNotFoundException) {
            Result.failure(IllegalStateException("No se encontró el instalador del sistema en este dispositivo."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openReleaseUrlInBrowser(context: Context, rawUrl: String): Result<Unit> {
        val validated = validateHttpsDownloadUrl(rawUrl)
            .getOrElse { return Result.failure(it) }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(validated.toString())).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("No se pudo abrir el enlace de descarga en el navegador."))
        }
    }
}
