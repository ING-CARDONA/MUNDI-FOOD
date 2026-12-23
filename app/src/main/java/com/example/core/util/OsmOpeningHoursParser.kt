package com.example.core.util

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Lightweight, API 24-compatible parser for OpenStreetMap `opening_hours` tags,
 * evaluated against Colombia official time (`America/Bogota`).
 */
object OsmOpeningHoursParser {

    private val bogotaTimeZone: TimeZone = TimeZone.getTimeZone("America/Bogota")

    private val dayTokenToIso = mapOf(
        "mo" to 1,
        "tu" to 2,
        "we" to 3,
        "th" to 4,
        "fr" to 5,
        "sa" to 6,
        "su" to 7
    )

    private val timeRangeRegex = Regex("""(\d{1,2}):(\d{2})\s*-\s*(\d{1,2}):(\d{2})""")
    private val dayRangeRegex = Regex("""\b(mo|tu|we|th|fr|sa|su)\s*-\s*(mo|tu|we|th|fr|sa|su)\b""")
    private val singleDayRegex = Regex("""\b(mo|tu|we|th|fr|sa|su)\b""")

    data class HoursStatus(
        val isOpenNow: Boolean?,
        val statusLabel: String,
        val detailLabel: String
    )

    fun evaluate(
        rawHours: String?,
        now: Calendar = Calendar.getInstance(bogotaTimeZone)
    ): HoursStatus {
        val cleaned = rawHours?.trim().orEmpty()
        if (cleaned.isEmpty()) {
            return HoursStatus(
                isOpenNow = null,
                statusLabel = "Sin horario",
                detailLabel = "Horario no reportado en el mapa"
            )
        }

        val lower = cleaned.lowercase(Locale.US)
        if (lower == "24/7") {
            return HoursStatus(
                isOpenNow = true,
                statusLabel = "Abierto ahora",
                detailLabel = "Abierto 24 horas"
            )
        }

        val calDay = now.get(Calendar.DAY_OF_WEEK)
        val todayIso = if (calDay == Calendar.SUNDAY) 7 else calDay - 1
        val yesterdayIso = if (todayIso == 1) 7 else todayIso - 1
        val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)

        val rules = cleaned.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        var matchedAnyRecognizableRule = false
        var matchedTodayRule = false
        var todayClosedExplicitly = false
        var openMatchDetail: String? = null
        var nextOpenTodayDetail: String? = null

        for (rule in rules) {
            val ruleLower = rule.lowercase(Locale.US)
            if (ruleLower.startsWith("ph ") || ruleLower == "ph off") continue

            val days = parseRuleDays(ruleLower)
            val isExplicitlyOff = ruleLower.contains(" off") || ruleLower.endsWith("off") ||
                ruleLower.contains("closed")

            if (isExplicitlyOff) {
                if (days != null) {
                    matchedAnyRecognizableRule = true
                    if (todayIso in days) {
                        matchedTodayRule = true
                        todayClosedExplicitly = true
                    }
                }
                continue
            }

            val ranges = timeRangeRegex.findAll(ruleLower).mapNotNull { m ->
                val oh = m.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                val om = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                val ch = m.groupValues[3].toIntOrNull() ?: return@mapNotNull null
                val cm = m.groupValues[4].toIntOrNull() ?: return@mapNotNull null
                if (oh !in 0..23 || om !in 0..59 || ch !in 0..24 || cm !in 0..59) return@mapNotNull null
                TimeRange(oh * 60 + om, ch * 60 + cm, oh, om, ch, cm)
            }.toList()

            if (ranges.isEmpty()) continue
            matchedAnyRecognizableRule = true

            val appliesToday = days == null || todayIso in days
            val appliesYesterday = days == null || yesterdayIso in days

            if (appliesToday) {
                matchedTodayRule = true
                todayClosedExplicitly = false
                for (r in ranges) {
                    val crossesMidnight = r.closeMinutes <= r.openMinutes
                    val effectiveClose = if (crossesMidnight) r.closeMinutes + 1440 else r.closeMinutes
                    if (currentMinutes in r.openMinutes until effectiveClose) {
                        openMatchDetail = "Cierra a las ${formatTime(r.closeHour, r.closeMinute)}"
                    } else if (currentMinutes < r.openMinutes) {
                        val candidate = "Abre hoy a las ${formatTime(r.openHour, r.openMinute)}"
                        if (nextOpenTodayDetail == null) nextOpenTodayDetail = candidate
                    }
                }
            }

            // Check if a rule from yesterday stayed open past midnight into right now
            if (appliesYesterday && openMatchDetail == null) {
                for (r in ranges) {
                    if (r.closeMinutes <= r.openMinutes && currentMinutes < r.closeMinutes) {
                        openMatchDetail = "Cierra a las ${formatTime(r.closeHour, r.closeMinute)}"
                    }
                }
            }
        }

        if (!matchedAnyRecognizableRule) {
            return HoursStatus(
                isOpenNow = null,
                statusLabel = "Ver horario",
                detailLabel = cleaned.take(60)
            )
        }

        if (openMatchDetail != null) {
            return HoursStatus(
                isOpenNow = true,
                statusLabel = "Abierto ahora",
                detailLabel = openMatchDetail
            )
        }

        if (todayClosedExplicitly || !matchedTodayRule) {
            return HoursStatus(
                isOpenNow = false,
                statusLabel = "Cerrado hoy",
                detailLabel = cleaned.take(60)
            )
        }

        return HoursStatus(
            isOpenNow = false,
            statusLabel = "Cerrado",
            detailLabel = nextOpenTodayDetail ?: cleaned.take(60)
        )
    }

    private fun parseRuleDays(ruleLower: String): Set<Int>? {
        val beforeDigit = ruleLower.substringBeforeFirstDigit().trim()
        if (beforeDigit.isEmpty() || beforeDigit == "daily" || beforeDigit == "24/7") {
            return null
        }

        val result = mutableSetOf<Int>()
        for (match in dayRangeRegex.findAll(beforeDigit)) {
            val start = dayTokenToIso[match.groupValues[1]] ?: continue
            val end = dayTokenToIso[match.groupValues[2]] ?: continue
            if (start <= end) {
                for (d in start..end) result.add(d)
            } else {
                for (d in start..7) result.add(d)
                for (d in 1..end) result.add(d)
            }
        }

        for (match in singleDayRegex.findAll(beforeDigit)) {
            dayTokenToIso[match.groupValues[1]]?.let { result.add(it) }
        }

        return result.ifEmpty { null }
    }

    private fun String.substringBeforeFirstDigit(): String {
        val idx = indexOfFirst { it.isDigit() }
        return if (idx == -1) this else substring(0, idx)
    }

    private fun formatTime(hour: Int, minute: Int): String {
        val safeHour = if (hour == 24) 0 else hour
        return String.format(Locale.US, "%02d:%02d", safeHour, minute)
    }

    private data class TimeRange(
        val openMinutes: Int,
        val closeMinutes: Int,
        val openHour: Int,
        val openMinute: Int,
        val closeHour: Int,
        val closeMinute: Int
    )
}
