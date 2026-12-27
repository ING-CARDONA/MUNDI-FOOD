package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Paid tiers for registered businesses in MUNDI FOOD (ARCUS).
 * Prices are in Colombian pesos (COP) per month.
 */
enum class BusinessPlan(
    val raw: String,
    val label: String,
    val monthlyPriceCop: Long,
    val maxEstablishments: Int, // -1 = unlimited
    val maxPromotions: Int,     // -1 = unlimited
    val tagline: String,
    val features: List<String>,
    val highlighted: Boolean = false
) {
    GRATIS(
        raw = "gratis",
        label = "Gratis",
        monthlyPriceCop = 0L,
        maxEstablishments = 1,
        maxPromotions = 2,
        tagline = "Para dar tu primer paso",
        features = listOf(
            "1 local publicado",
            "Hasta 2 promociones activas",
            "Menú y horarios en COP",
            "Gestión de reservas"
        )
    ),
    PRO(
        raw = "pro",
        label = "Pro",
        monthlyPriceCop = 39000L,
        maxEstablishments = 5,
        maxPromotions = 20,
        tagline = "Para negocios en crecimiento",
        features = listOf(
            "Hasta 5 locales publicados",
            "Hasta 20 promociones activas",
            "Insignia de local verificado",
            "Prioridad en recomendaciones",
            "Soporte prioritario ARCUS"
        ),
        highlighted = true
    ),
    PREMIUM(
        raw = "premium",
        label = "Premium",
        monthlyPriceCop = 79000L,
        maxEstablishments = -1,
        maxPromotions = -1,
        tagline = "Para marcas con varias sedes",
        features = listOf(
            "Locales ilimitados",
            "Promociones ilimitadas",
            "Destacado en Inicio y Descubre",
            "Máxima prioridad en búsquedas",
            "Acompañamiento dedicado ARCUS"
        )
    );

    companion object {
        fun fromRaw(raw: String?): BusinessPlan =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: GRATIS
    }
}

object BusinessPlanRules {
    fun canAddEstablishment(plan: BusinessPlan, currentCount: Int, isAdmin: Boolean = false): Boolean =
        isAdmin || plan.maxEstablishments < 0 || currentCount < plan.maxEstablishments

    fun canAddPromotion(plan: BusinessPlan, currentCount: Int, isAdmin: Boolean = false): Boolean =
        isAdmin || plan.maxPromotions < 0 || currentCount < plan.maxPromotions

    fun limitLabel(limit: Int): String = if (limit < 0) "Ilimitado" else limit.toString()
}

@Keep
@IgnoreExtraProperties
data class BusinessSubscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val plan: String = BusinessPlan.GRATIS.raw,
    val status: String = "activo", // "activo", "pendiente", "rechazado", "inactivo"
    val paymentReference: String? = null,
    val requestedAt: Timestamp? = null,
    val activatedAt: Timestamp? = null,
    val activatedBy: String? = null,
    val updatedAt: Timestamp? = null
)

fun BusinessSubscription.activePlan(): BusinessPlan =
    if (status == "activo") BusinessPlan.fromRaw(plan) else BusinessPlan.GRATIS

fun BusinessSubscription.isPending(): Boolean = status == "pendiente"
