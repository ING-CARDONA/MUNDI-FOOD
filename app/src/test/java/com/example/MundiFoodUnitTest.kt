package com.example

import com.example.core.data.AppUpdateManager
import com.example.core.data.GitHubReleaseClient
import com.example.core.model.AppReleaseInfo
import com.example.core.model.DaySchedule
import com.example.core.util.Formatters
import com.example.core.util.OsmOpeningHoursParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class MundiFoodUnitTest {

    @Test
    fun formatCop_usesColombianDotSeparatorAndCopSuffix() {
        assertEquals("$25.000 COP", Formatters.formatCop(25000L))
        assertEquals("$148.000 COP", Formatters.formatCop(148000L))
    }

    @Test
    fun formatDistance_formatsMetersAndKilometers() {
        assertEquals("450 m", Formatters.formatDistance(450.0))
        val kmLabel = Formatters.formatDistance(2400.0)
        assertTrue(kmLabel.endsWith("km"))
    }

    @Test
    fun computeOpenStatus_evaluatesBogotaHoursAccurately() {
        val schedule = listOf(
            DaySchedule(1, "Lunes", 11, 30, 22, 0),
            DaySchedule(2, "Martes", 11, 30, 22, 0, closedAllDay = true)
        )
        val bogotaTz = TimeZone.getTimeZone("America/Bogota")
        val mondayLunch = Calendar.getInstance(bogotaTz).apply {
            set(2026, Calendar.DECEMBER, 14, 13, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val tuesdayLunch = Calendar.getInstance(bogotaTz).apply {
            set(2026, Calendar.DECEMBER, 15, 13, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        assertTrue(Formatters.computeOpenStatus(schedule, mondayLunch).isOpenNow)
        assertFalse(Formatters.computeOpenStatus(schedule, tuesdayLunch).isOpenNow)
    }

    @Test
    fun osmOpeningHours_evaluates24x7AndWeekdayRanges() {
        val bogotaTz = TimeZone.getTimeZone("America/Bogota")
        val mondayMorning = Calendar.getInstance(bogotaTz).apply {
            set(2026, Calendar.DECEMBER, 14, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sundayMorning = Calendar.getInstance(bogotaTz).apply {
            set(2026, Calendar.DECEMBER, 20, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val alwaysOpen = OsmOpeningHoursParser.evaluate("24/7", mondayMorning)
        assertEquals(true, alwaysOpen.isOpenNow)

        val weekdayOpen = OsmOpeningHoursParser.evaluate("Mo-Fr 08:00-18:00", mondayMorning)
        assertEquals(true, weekdayOpen.isOpenNow)

        val weekdayClosedOnSunday = OsmOpeningHoursParser.evaluate("Mo-Fr 08:00-18:00", sundayMorning)
        assertEquals(false, weekdayClosedOnSunday.isOpenNow)
    }

    @Test
    fun osmOpeningHours_evaluatesOvernightAndExplicitOffAndEmpty() {
        val bogotaTz = TimeZone.getTimeZone("America/Bogota")
        // Saturday 01:00 AM falls inside Fr-Sa 18:00-02:00 overnight rule
        val saturdayLateNight = Calendar.getInstance(bogotaTz).apply {
            set(2026, Calendar.DECEMBER, 19, 1, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val mondayAfternoon = Calendar.getInstance(bogotaTz).apply {
            set(2026, Calendar.DECEMBER, 14, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val overnightOpen = OsmOpeningHoursParser.evaluate("Fr-Sa 18:00-02:00", saturdayLateNight)
        assertEquals(true, overnightOpen.isOpenNow)

        val explicitOff = OsmOpeningHoursParser.evaluate("Mo off; Tu-Su 12:00-22:00", mondayAfternoon)
        assertEquals(false, explicitOff.isOpenNow)

        val emptyStatus = OsmOpeningHoursParser.evaluate(null, mondayAfternoon)
        assertNull(emptyStatus.isOpenNow)

        val unparseable = OsmOpeningHoursParser.evaluate("by appointment", mondayAfternoon)
        assertNull(unparseable.isOpenNow)
    }

    @Test
    fun appUpdateManager_validatesVersionUrlAndChecksum() {
        val newerRelease = AppReleaseInfo(latestVersionCode = 2L, latestVersionName = "1.1.0")
        val sameRelease = AppReleaseInfo(latestVersionCode = 1L, latestVersionName = "1.0")

        assertTrue(AppUpdateManager.isUpdateAvailable(newerRelease, currentVersionCode = 1))
        assertFalse(AppUpdateManager.isUpdateAvailable(sameRelease, currentVersionCode = 1))
        assertFalse(AppUpdateManager.isUpdateAvailable(null, currentVersionCode = 1))

        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("https://github.com/arcus/mundi/releases/download/v1.1/app.apk").isSuccess)
        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("http://example.com/app.apk").isFailure)
        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("https://localhost/app.apk").isFailure)
        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("https://192.168.1.5/app.apk").isFailure)
        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("https://127.0.0.1/app.apk").isFailure)
        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("https://user:pass@example.com/app.apk").isFailure)

        assertTrue(AppUpdateManager.isValidChecksumFormat(""))
        assertTrue(AppUpdateManager.isValidChecksumFormat("a".repeat(64)))
        assertFalse(AppUpdateManager.isValidChecksumFormat("xyz123"))
    }

    @Test
    fun gitHubReleaseClient_normalizesAndRejectsUnsafeRepoSlugs() {
        assertEquals("arcus/mundi-food", GitHubReleaseClient.normalizeRepoSlug("arcus/mundi-food").getOrNull())
        assertEquals(
            "arcus/mundi-food",
            GitHubReleaseClient.normalizeRepoSlug("https://github.com/arcus/mundi-food.git/").getOrNull()
        )
        assertTrue(GitHubReleaseClient.normalizeRepoSlug("http://github.com/arcus/mundi-food").isFailure)
        assertTrue(GitHubReleaseClient.normalizeRepoSlug("https://evil.com/arcus/mundi-food").isFailure)
        assertTrue(GitHubReleaseClient.normalizeRepoSlug("arcus/../secret").isFailure)
        assertTrue(GitHubReleaseClient.normalizeRepoSlug("https://github.com/arcus/mundi-food?foo=bar").isFailure)
        assertTrue(GitHubReleaseClient.normalizeRepoSlug("solo-repo").isFailure)
    }

    @Test
    fun gitHubReleaseClient_parsesLatestManifestAndRejectsInsecureUrls() {
        val validSha = "0123456789abcdef".repeat(4)
        val manifest = """
            {
              "versionCode": 112,
              "versionName": "1.0.12",
              "apkUrl": "https://github.com/arcus/mundi-food/releases/download/v1.0.12/mundi-food-v1.0.12.apk",
              "releaseNotes": "Mejoras de estabilidad",
              "sha256": "$validSha",
              "forceUpdate": false
            }
        """.trimIndent()

        val parsed = GitHubReleaseClient.parseLatestManifestJson(manifest, "arcus/mundi-food").getOrThrow()
        assertEquals(112L, parsed.latestVersionCode)
        assertEquals("1.0.12", parsed.latestVersionName)
        assertEquals("github_arcus/mundi-food", parsed.id)
        assertEquals(validSha, parsed.sha256Checksum)

        val insecureManifest = manifest.replace("https://", "http://")
        assertTrue(GitHubReleaseClient.parseLatestManifestJson(insecureManifest, "arcus/mundi-food").isFailure)

        val badShaManifest = manifest.replace(validSha, "not-a-sha")
        assertTrue(GitHubReleaseClient.parseLatestManifestJson(badShaManifest, "arcus/mundi-food").isFailure)
    }

    @Test
    fun gitHubReleaseClient_parsesReleaseFallbackWithApkAssetAndDigest() {
        val validSha = "abcdef0123456789".repeat(4)
        val releaseJson = """
            {
              "tag_name": "v1.0.15",
              "name": "MUNDI FOOD v1.0.15",
              "body": "versionCode: 115\nversionName: 1.0.15\n\n### Novedades\nActualización automática desde push.",
              "assets": [
                {
                  "name": "mundi-food-v1.0.15.apk",
                  "browser_download_url": "https://github.com/arcus/mundi-food/releases/download/v1.0.15/mundi-food-v1.0.15.apk",
                  "digest": "sha256:$validSha"
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubReleaseClient.parseReleaseJson(releaseJson, "arcus/mundi-food").getOrThrow()
        assertEquals(115L, parsed.latestVersionCode)
        assertEquals("1.0.15", parsed.latestVersionName)
        assertEquals(validSha, parsed.sha256Checksum)
        assertEquals("Actualización automática desde push.", parsed.releaseNotes)

        val releaseWithoutApk = """
            {
              "tag_name": "v1.0.16",
              "name": "Sin APK",
              "body": "Notas",
              "assets": []
            }
        """.trimIndent()
        assertTrue(GitHubReleaseClient.parseReleaseJson(releaseWithoutApk, "arcus/mundi-food").isFailure)
    }

    @Test
    fun otaUpdate_defaultRepoMatchesProjectAndHigherVersionTriggersManualUpdate() {
        assertEquals("ING-CARDONA/MUNDI-FOOD", com.example.core.local.PreferencesDataStore.DEFAULT_GITHUB_UPDATE_REPO)
        val newerRelease = AppReleaseInfo(
            id = "github_ING-CARDONA/MUNDI-FOOD",
            latestVersionCode = 105L,
            latestVersionName = "1.0.5",
            apkDownloadUrl = "https://github.com/ING-CARDONA/MUNDI-FOOD/releases/download/v1.0.5/mundi-food-v1.0.5.apk",
            forceUpdate = false
        )
        assertTrue(AppUpdateManager.isUpdateAvailable(newerRelease, 1))
        assertFalse(AppUpdateManager.isUpdateAvailable(newerRelease, 105))
        assertFalse(AppUpdateManager.isUpdateAvailable(newerRelease.copy(latestVersionCode = 100L), 105))
    }

    @Test
    fun otaCheck_usesReleaseCdnManifestInsteadOfRateLimitedApi() {
        val url = GitHubReleaseClient.manifestUrlFor("ING-CARDONA/MUNDI-FOOD")
        assertEquals("https://github.com/ING-CARDONA/MUNDI-FOOD/releases/latest/download/latest.json", url)
        assertFalse(url.contains("api.github.com"))

        val manifest = """
            {
              "versionCode": 106,
              "versionName": "1.0.6",
              "apkUrl": "https://github.com/ING-CARDONA/MUNDI-FOOD/releases/download/v1.0.6/mundi-food-v1.0.6.apk",
              "releaseNotes": "Actualización de prueba",
              "sha256": "4eb87985618f96715e56890bfbef7150e5f639fc11f40286166ffbca465787bc",
              "forceUpdate": false
            }
        """.trimIndent()
        val parsed = GitHubReleaseClient.parseLatestManifestJson(manifest, "ING-CARDONA/MUNDI-FOOD").getOrThrow()
        assertEquals(106L, parsed.latestVersionCode)
        assertTrue(AppUpdateManager.isUpdateAvailable(parsed, 105))
    }
}
