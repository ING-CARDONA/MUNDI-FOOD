package com.example.core.util

import com.example.core.model.DaySchedule
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object Formatters {
    private val colombiaLocale: Locale = Locale.forLanguageTag("es-CO")
    private val bogotaTimeZone: TimeZone = TimeZone.getTimeZone("America/Bogota")

    fun formatCop(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(colombiaLocale).apply {
            maximumFractionDigits = 0
            isGroupingUsed = true
        }
        return "$${formatter.format(amount)} COP"
    }

    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val earthRadiusMeters = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusMeters * c
    }

    fun formatDistance(meters: Double): String {
        return if (meters < 1000.0) {
            "${meters.roundToInt()} m"
        } else {
            val km = meters / 1000.0
            String.format(colombiaLocale, "%.1f km", km)
        }
    }

    data class OpenStatus(
        val isOpenNow: Boolean,
        val statusLabel: String,
        val detailLabel: String
    )

    fun computeOpenStatus(
        schedule: List<DaySchedule>,
        now: Calendar = Calendar.getInstance(bogotaTimeZone)
    ): OpenStatus {
        if (schedule.isEmpty()) {
            return OpenStatus(true, "Horario estándar", "Lun-Dom 08:00 - 22:00")
        }
        val calDay = now.get(Calendar.DAY_OF_WEEK)
        val dayIso = if (calDay == Calendar.SUNDAY) 7 else calDay - 1
        val today = schedule.firstOrNull { it.dayOfWeekIso == dayIso }
            ?: return OpenStatus(false, "Cerrado", "Sin horario para hoy")

        if (today.closedAllDay) {
            val nextOpen = findNextOpenDay(schedule, dayIso)
            return OpenStatus(
                isOpenNow = false,
                statusLabel = "Cerrado hoy",
                detailLabel = nextOpen ?: "Cerrado todo el día"
            )
        }

        val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val openMinutes = today.openHour * 60 + today.openMinute
        var closeMinutes = today.closeHour * 60 + today.closeMinute
        // Handle late-night closing past midnight (e.g. 02:00)
        val crossesMidnight = closeMinutes <= openMinutes
        if (crossesMidnight) {
            closeMinutes += 24 * 60
        }
        val effectiveCurrent = if (crossesMidnight && currentMinutes < openMinutes && currentMinutes < (today.closeHour * 60 + today.closeMinute)) {
            currentMinutes + 24 * 60
        } else {
            currentMinutes
        }

        val openFormatted = String.format(Locale.US, "%02d:%02d", today.openHour, today.openMinute)
        val closeFormatted = String.format(Locale.US, "%02d:%02d", today.closeHour, today.closeMinute)

        return if (effectiveCurrent in openMinutes until closeMinutes) {
            OpenStatus(
                isOpenNow = true,
                statusLabel = "Abierto ahora",
                detailLabel = "Cierra a las $closeFormatted (COT)"
            )
        } else if (currentMinutes < openMinutes) {
            OpenStatus(
                isOpenNow = false,
                statusLabel = "Cerrado",
                detailLabel = "Abre hoy a las $openFormatted"
            )
        } else {
            val nextOpen = findNextOpenDay(schedule, dayIso)
            OpenStatus(
                isOpenNow = false,
                statusLabel = "Cerrado",
                detailLabel = nextOpen ?: "Abre mañana"
            )
        }
    }

    private fun findNextOpenDay(schedule: List<DaySchedule>, currentDayIso: Int): String? {
        for (offset in 1..7) {
            val targetIso = ((currentDayIso - 1 + offset) % 7) + 1
            val day = schedule.firstOrNull { it.dayOfWeekIso == targetIso && !it.closedAllDay }
            if (day != null) {
                val time = String.format(Locale.US, "%02d:%02d", day.openHour, day.openMinute)
                return if (offset == 1) "Abre mañana $time" else "Abre ${day.dayName} $time"
            }
        }
        return null
    }

    fun matchesTimeWindow(schedule: List<DaySchedule>, window: String?): Boolean {
        if (window.isNullOrBlank()) return true
        val sampleHour = when (window) {
            "Mañana" -> 9
            "Tarde" -> 15
            "Noche" -> 20
            else -> return true
        }
        val bogotaNow = Calendar.getInstance(bogotaTimeZone).apply {
            set(Calendar.HOUR_OF_DAY, sampleHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return computeOpenStatus(schedule, bogotaNow).isOpenNow
    }
}
