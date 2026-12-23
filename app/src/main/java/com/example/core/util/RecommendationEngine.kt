package com.example.core.util

import com.example.core.model.Establishment
import com.example.core.model.UserActivity
import com.example.core.model.UserLocationState
import com.example.core.model.UserProfile

data class RecommendedEstablishment(
    val establishment: Establishment,
    val score: Double,
    val reason: String
)

/**
 * Expandable rule-based personalization engine for MUNDI FOOD.
 * Combines: proximity (location), user favorite categories, saved favorites,
 * exploration/search history, ratings, and open-now status.
 */
object RecommendationEngine {

    fun rank(
        establishments: List<Establishment>,
        location: UserLocationState,
        profile: UserProfile?,
        favoriteIds: Set<String>,
        recentActivity: List<UserActivity>,
        preferredRadiusKm: Int
    ): List<RecommendedEstablishment> {
        val preferredCategories = profile?.favoriteCategories?.toSet() ?: emptySet()
        val viewedCategories = recentActivity.mapNotNull { it.category }.groupingBy { it }.eachCount()
        val recentQueries = recentActivity.mapNotNull { it.queryText?.lowercase() }

        return establishments.map { est ->
            var score = 0.0
            val reasons = mutableListOf<String>()

            val distanceKm = Formatters.haversineMeters(
                location.latitude,
                location.longitude,
                est.latitude,
                est.longitude
            ) / 1000.0

            // 1. Proximity weight
            if (distanceKm <= preferredRadiusKm) {
                val proximityBoost = (1.0 - (distanceKm / (preferredRadiusKm.coerceAtLeast(1) + 1.0))) * 35.0
                score += proximityBoost
                if (distanceKm <= 3.0) reasons.add("Muy cerca de ti")
            }

            // 2. User favorite categories from Profile
            if (est.category in preferredCategories) {
                score += 28.0
                reasons.add("Tu categoría favorita")
            }

            // 3. Saved favorites affinity
            if (est.id in favoriteIds) {
                score += 18.0
                reasons.add("En tus favoritos")
            }

            // 4. Exploration & search history signals
            val categoryViews = viewedCategories[est.category] ?: 0
            if (categoryViews > 0) {
                score += (categoryViews.coerceAtMost(4) * 6.0)
                if (reasons.isEmpty()) reasons.add("Según tus búsquedas")
            }
            if (recentQueries.any { q ->
                    q.length >= 3 && (est.name.lowercase().contains(q) ||
                        est.cuisineType.lowercase().contains(q) ||
                        est.menuItems.any { it.name.lowercase().contains(q) })
                }
            ) {
                score += 20.0
                reasons.add("Coincide con tu historial")
            }

            // 5. Rating & open now boost
            score += est.rating * 7.0
            if (Formatters.computeOpenStatus(est.schedule).isOpenNow) {
                score += 12.0
            }
            if (est.popularFlag) score += 6.0

            val reason = reasons.firstOrNull() ?: if (est.rating >= 4.7) "Alta calificación" else "Destacado en ${est.city}"
            RecommendedEstablishment(est, score, reason)
        }.sortedByDescending { it.score }
    }
}
