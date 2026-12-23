package com.example

import com.example.core.data.AppUpdateManager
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

        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("https://github.com/kraken/mundi/releases/download/v1.1/app.apk").isSuccess)
        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("http://example.com/app.apk").isFailure)
        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("https://localhost/app.apk").isFailure)
        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("https://192.168.1.5/app.apk").isFailure)
        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("https://127.0.0.1/app.apk").isFailure)
        assertTrue(AppUpdateManager.validateHttpsDownloadUrl("https://user:pass@example.com/app.apk").isFailure)

        assertTrue(AppUpdateManager.isValidChecksumFormat(""))
        assertTrue(AppUpdateManager.isValidChecksumFormat("a".repeat(64)))
        assertFalse(AppUpdateManager.isValidChecksumFormat("xyz123"))
    }
}
