package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GastronomyCategory(val label: String) {
    RESTAURANTES("Restaurantes"),
    CAFETERIAS("Cafeterías"),
    PANADERIAS("Panaderías"),
    COMIDA_RAPIDA("Comida rápida"),
    COMIDA_TRADICIONAL("Comida tradicional"),
    HAMBURGUESERIAS("Hamburgueserías"),
    PIZZERIAS("Pizzerías"),
    POSTRES("Postres"),
    BEBIDAS("Bebidas")
}

enum class MenuCategory(val label: String) {
    ENTRADAS("Entradas"),
    PLATOS_PRINCIPALES("Platos principales"),
    HAMBURGUESAS("Hamburguesas"),
    PIZZAS("Pizzas"),
    BEBIDAS("Bebidas"),
    POSTRES("Postres"),
    COMBOS("Combos"),
    OTRAS("Otras categorías");

    companion object {
        fun fromRaw(raw: String?): MenuCategory =
            entries.firstOrNull { it.name == raw || it.label.equals(raw, ignoreCase = true) } ?: OTRAS
    }
}

enum class ReservationStatus(val label: String) {
    PENDIENTE("Pendiente"),
    CONFIRMADA("Confirmada"),
    RECHAZADA("Rechazada"),
    CANCELADA("Cancelada"),
    COMPLETADA("Completada");

    companion object {
        fun fromRaw(raw: String?): ReservationStatus =
            entries.firstOrNull { it.name == raw } ?: PENDIENTE
    }
}

enum class NotificationType(val label: String) {
    RESERVA("Reservas"),
    RECORDATORIO("Recordatorios"),
    PROMOCION("Promociones"),
    NOVEDAD("Novedades"),
    ACTUALIZACION("Actualizaciones");

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: ACTUALIZACION
    }
}

enum class DiscoverFeedTab(val label: String) {
    TODOS("Todos"),
    NUEVOS("Nuevos"),
    POPULARES("Populares"),
    RECOMENDADOS("Recomendados"),
    OFERTAS("Ofertas")
}

@Keep
@IgnoreExtraProperties
data class DaySchedule(
    val dayOfWeekIso: Int = 1, // 1 = Monday .. 7 = Sunday
    val dayName: String = "Lunes",
    val openHour: Int = 8,
    val openMinute: Int = 0,
    val closeHour: Int = 22,
    val closeMinute: Int = 0,
    val closedAllDay: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class MenuItem(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val priceCop: Long = 0L,
    val category: MenuCategory = MenuCategory.OTRAS,
    val imageUrl: String = "",
    val available: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class Promotion(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val establishmentId: String = "",
    val establishmentName: String = "",
    val title: String = "",
    val description: String = "",
    val discountBadge: String = "",
    val validUntilLabel: String = "",
    val conditions: String = "",
    val promoPriceCop: Long? = null,
    val originalPriceCop: Long? = null,
    val imageUrl: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class Establishment(
    val id: String = "",
    val ownerId: String = "",
    val companyName: String? = null,
    val name: String = "",
    val description: String = "",
    val category: String = GastronomyCategory.RESTAURANTES.label,
    val cuisineType: String = "",
    val address: String = "",
    val neighborhood: String = "",
    val city: String = "Bogotá",
    val latitude: Double = 4.6533,
    val longitude: Double = -74.0586,
    val phone: String = "",
    val whatsapp: String? = null,
    val averagePriceCop: Long = 35000L,
    val rating: Double = 0.0,
    val reviewCount: Int = 0,
    val supportsReservations: Boolean = true,
    val directIntegration: Boolean = true,
    val verifiedFlag: Boolean = false,
    val published: Boolean = true,
    val popularFlag: Boolean = false,
    val newFlag: Boolean = true,
    val coverImageUrl: String = "",
    val galleryUrls: List<String> = emptyList(),
    val schedule: List<DaySchedule> = emptyList(),
    val menuItems: List<MenuItem> = emptyList(),
    val tags: List<String> = emptyList(),
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreEstablishmentDto(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val companyName: String? = null,
    val name: String = "",
    val description: String = "",
    val category: String = GastronomyCategory.RESTAURANTES.label,
    val cuisineType: String = "",
    val address: String = "",
    val neighborhood: String = "",
    val city: String = "Bogotá",
    val latitude: Double = 4.6533,
    val longitude: Double = -74.0586,
    val phone: String = "",
    val whatsapp: String? = null,
    val averagePriceCop: Long = 35000L,
    val rating: Double = 0.0,
    val reviewCount: Long = 0L,
    val supportsReservations: Boolean = true,
    val directIntegration: Boolean = true,
    val verifiedFlag: Boolean = false,
    val published: Boolean = true,
    val popularFlag: Boolean = false,
    val newFlag: Boolean = true,
    val coverImageUrl: String = "",
    val schedule: List<Map<String, Any?>> = emptyList(),
    val menuItems: List<Map<String, Any?>> = emptyList(),
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEstablishment(): Establishment {
        val parsedSchedule = schedule.mapNotNull { m ->
            val dayIso = (m["dayOfWeekIso"] as? Number)?.toInt() ?: return@mapNotNull null
            DaySchedule(
                dayOfWeekIso = dayIso.coerceIn(1, 7),
                dayName = (m["dayName"] as? String).orEmpty().ifBlank { "Día $dayIso" },
                openHour = ((m["openHour"] as? Number)?.toInt() ?: 8).coerceIn(0, 23),
                openMinute = ((m["openMinute"] as? Number)?.toInt() ?: 0).coerceIn(0, 59),
                closeHour = ((m["closeHour"] as? Number)?.toInt() ?: 22).coerceIn(0, 23),
                closeMinute = ((m["closeMinute"] as? Number)?.toInt() ?: 0).coerceIn(0, 59),
                closedAllDay = (m["closedAllDay"] as? Boolean) ?: false
            )
        }
        val parsedMenu = menuItems.mapIndexed { idx, m ->
            MenuItem(
                id = (m["id"] as? String).orEmpty().ifBlank { "dish_$idx" },
                name = (m["name"] as? String).orEmpty(),
                description = (m["description"] as? String).orEmpty(),
                priceCop = (m["priceCop"] as? Number)?.toLong() ?: 0L,
                category = MenuCategory.fromRaw(m["category"] as? String),
                imageUrl = (m["imageUrl"] as? String).orEmpty(),
                available = (m["available"] as? Boolean) ?: true
            )
        }.filter { it.name.isNotBlank() }

        return Establishment(
            id = id,
            ownerId = ownerId,
            companyName = companyName,
            name = name,
            description = description,
            category = category,
            cuisineType = cuisineType,
            address = address,
            neighborhood = neighborhood,
            city = city,
            latitude = latitude,
            longitude = longitude,
            phone = phone,
            whatsapp = whatsapp,
            averagePriceCop = averagePriceCop,
            rating = rating,
            reviewCount = reviewCount.toInt(),
            supportsReservations = supportsReservations,
            directIntegration = directIntegration,
            verifiedFlag = verifiedFlag,
            published = published,
            popularFlag = popularFlag,
            newFlag = newFlag,
            coverImageUrl = coverImageUrl,
            galleryUrls = listOfNotNull(coverImageUrl.ifBlank { null }),
            schedule = parsedSchedule,
            menuItems = parsedMenu,
            tags = tags,
            createdAt = createdAt
        )
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val phone: String? = null,
    val city: String? = "Bogotá, Colombia",
    val bio: String? = null,
    val preferredRadiusKm: Long = 15L,
    val favoriteCategories: List<String> = emptyList(),
    val notificationsReservations: Boolean = true,
    val notificationsPromotions: Boolean = true,
    val notificationsNews: Boolean = true,
    val role: String = "user",
    val accountType: String = "personal", // "personal" or "empresa"
    val companyName: String? = null,
    val companyNit: String? = null,
    val companyDescription: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val establishmentId: String = "",
    val establishmentName: String = "",
    val category: String = "",
    val city: String = "",
    val rating: Double = 0.0,
    val coverImageUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Reservation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val establishmentId: String = "",
    val establishmentOwnerId: String? = null,
    val establishmentName: String = "",
    val establishmentPhone: String = "",
    val establishmentWhatsapp: String? = null,
    val dateLabel: String = "",
    val timeLabel: String = "",
    val partySize: Long = 2L,
    val notes: String? = null,
    val status: String = ReservationStatus.PENDIENTE.name,
    val confirmationNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userPhotoUrl: String? = null,
    val establishmentId: String = "",
    val establishmentName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val photoUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = NotificationType.ACTUALIZACION.name,
    val relatedEstablishmentId: String? = null,
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserActivity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kind: String = "VIEW",
    val queryText: String? = null,
    val establishmentId: String? = null,
    val category: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SearchFilterState(
    val query: String = "",
    val selectedCategory: String? = null,
    val maxDistanceKm: Int? = null,
    val maxPriceCop: Long? = null,
    val minRating: Double? = null,
    val openNowOnly: Boolean = false,
    val reservationsOnly: Boolean = false,
    val preferredTimeWindow: String? = null, // "Mañana", "Tarde", "Noche"
    val feedTab: DiscoverFeedTab = DiscoverFeedTab.TODOS
)

data class UserLocationState(
    val latitude: Double = 4.6533, // Default center: Chapinero / Zona G, Bogotá
    val longitude: Double = -74.0586,
    val locationLabel: String = "Bogotá (Zona G)",
    val isGpsActive: Boolean = false,
    val permissionGranted: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class AppReleaseInfo(
    @DocumentId val id: String = "",
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "1.0",
    val apkDownloadUrl: String = "",
    val releaseNotes: String = "",
    val forceUpdate: Boolean = false,
    val sha256Checksum: String? = null,
    val publishedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
