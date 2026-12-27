package com.example.core.data

import android.content.Context
import com.example.R
import com.example.core.model.AppReleaseInfo
import com.example.core.model.BusinessPlan
import com.example.core.model.BusinessSubscription
import com.example.core.model.activePlan
import com.example.core.model.ColombianCatalogSeed
import com.example.core.model.DaySchedule
import com.example.core.model.Establishment
import com.example.core.model.FavoriteItem
import com.example.core.model.FirestoreEstablishmentDto
import com.example.core.model.MenuItem
import com.example.core.model.NotificationType
import com.example.core.model.Promotion
import com.example.core.model.Reservation
import com.example.core.model.ReservationStatus
import com.example.core.model.Review
import com.example.core.model.UserActivity
import com.example.core.model.UserNotification
import com.example.core.model.UserProfile
import com.example.core.util.OperationType
import com.example.core.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MundiFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para continuar.")

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals("joanb7011@gmail.com", ignoreCase = true)
    }

    // --- USER PROFILE & EMPRESA ACCOUNT ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank())
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, docRef.path, userId)
                    throw error
                }
        )
    }

    suspend fun fetchUserProfileOnce(userId: String): Result<UserProfile?> {
        val path = "users/$userId"
        return try {
            require(userId.isNotBlank())
            val snap = db.collection("users").document(userId).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createUserProfileWithType(
        user: FirebaseUser,
        accountType: String,
        displayName: String,
        companyName: String? = null,
        companyNit: String? = null,
        companyDescription: String? = null
    ): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val safeType = if (accountType == "empresa") "empresa" else "personal"
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Ingresa tu nombre para continuar." }
            val cleanCompany = companyName?.trim()?.take(120)?.ifBlank { null }
            if (safeType == "empresa") {
                require(cleanCompany != null && cleanCompany.length >= 2) {
                    "Ingresa el nombre de tu empresa o local."
                }
            }
            val cleanNit = companyNit?.trim()?.take(40)?.ifBlank { null }
            val cleanDesc = companyDescription?.trim()?.take(400)?.ifBlank { null }

            val payload = mutableMapOf<String, Any>(
                "userId" to user.uid,
                "displayName" to cleanName,
                "email" to (user.email?.take(160)?.ifBlank { null } ?: "usuario@mundifood.co"),
                "city" to "Bogotá, Colombia",
                "preferredRadiusKm" to 15L,
                "favoriteCategories" to listOf("Restaurantes", "Cafeterías", "Comida tradicional"),
                "notificationsReservations" to true,
                "notificationsPromotions" to true,
                "notificationsNews" to true,
                "role" to "user",
                "accountType" to safeType,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            user.photoUrl?.toString()?.take(500)?.ifBlank { null }?.let { payload["photoUrl"] = it }
            if (safeType == "empresa") {
                if (cleanCompany != null) payload["companyName"] = cleanCompany
                if (cleanNit != null) payload["companyNit"] = cleanNit
                if (cleanDesc != null) payload["companyDescription"] = cleanDesc
            }

            db.collection("users").document(user.uid).set(payload).await()
            seedWelcomeNotification(user.uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to (user.displayName?.take(80)?.ifBlank { null } ?: "Explorador MUNDI"),
                    "email" to (user.email?.take(160)?.ifBlank { null } ?: "usuario@mundifood.co"),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "city" to "Bogotá, Colombia",
                    "preferredRadiusKm" to 15L,
                    "favoriteCategories" to listOf("Restaurantes", "Cafeterías", "Comida tradicional"),
                    "notificationsReservations" to true,
                    "notificationsPromotions" to true,
                    "notificationsNews" to true,
                    "role" to "user",
                    "accountType" to "personal",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                seedWelcomeNotification(user.uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        phone: String?,
        city: String?,
        bio: String?,
        preferredRadiusKm: Int,
        favoriteCategories: List<String>,
        notificationsReservations: Boolean,
        notificationsPromotions: Boolean,
        notificationsNews: Boolean
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "El nombre es obligatorio." }
            val cleanPhone = phone?.trim()?.take(30)?.ifBlank { null }
            val cleanCity = city?.trim()?.take(80)?.ifBlank { null }
            val cleanBio = bio?.trim()?.take(300)?.ifBlank { null }
            val cleanRadius = preferredRadiusKm.coerceIn(1, 50).toLong()
            val cleanCategories = favoriteCategories.take(15)

            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "preferredRadiusKm" to cleanRadius,
                "favoriteCategories" to cleanCategories,
                "notificationsReservations" to notificationsReservations,
                "notificationsPromotions" to notificationsPromotions,
                "notificationsNews" to notificationsNews,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhone != null) updates["phone"] = cleanPhone
            if (cleanCity != null) updates["city"] = cleanCity
            if (cleanBio != null) updates["bio"] = cleanBio

            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBusinessAccount(
        accountType: String,
        companyName: String?,
        companyNit: String?,
        companyDescription: String?
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val safeType = if (accountType == "empresa") "empresa" else "personal"
            val cleanCompany = companyName?.trim()?.take(120)?.ifBlank { null }
            if (safeType == "empresa") {
                require(cleanCompany != null && cleanCompany.length >= 2) {
                    "Ingresa el nombre de tu empresa o marca."
                }
            }
            val cleanNit = companyNit?.trim()?.take(40)?.ifBlank { null }
            val cleanDesc = companyDescription?.trim()?.take(400)?.ifBlank { null }

            val updates = mutableMapOf<String, Any>(
                "accountType" to safeType,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanCompany != null) updates["companyName"] = cleanCompany
            if (cleanNit != null) updates["companyNit"] = cleanNit
            if (cleanDesc != null) updates["companyDescription"] = cleanDesc

            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- FAVORITES ---
    fun observeFavorites(userId: String): Flow<List<FavoriteItem>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/favorites"
        emitAll(
            db.collection("users").document(userId).collection("favorites")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FavoriteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun toggleFavorite(establishment: Establishment, currentlyFavorite: Boolean): Result<Boolean> {
        var path = "users/unknown/favorites/${establishment.id}"
        return try {
            val uid = requireUserId()
            path = "users/$uid/favorites/${establishment.id}"
            val docRef = db.collection("users").document(uid)
                .collection("favorites").document(establishment.id)
            if (currentlyFavorite) {
                docRef.delete().await()
                Result.success(false)
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "establishmentId" to establishment.id,
                    "establishmentName" to establishment.name.take(120),
                    "category" to establishment.category.take(60),
                    "city" to establishment.city.take(80),
                    "rating" to establishment.rating.coerceIn(0.0, 5.0),
                    "coverImageUrl" to establishment.coverImageUrl.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- RESERVATIONS ---
    fun observeReservations(userId: String): Flow<List<Reservation>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/reservations"
        emitAll(
            db.collection("users").document(userId).collection("reservations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Reservation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeBusinessReservations(ownerUid: String): Flow<List<Reservation>> = flow {
        require(ownerUid.isNotBlank())
        val path = "collectionGroup/reservations"
        emitAll(
            db.collectionGroup("reservations")
                .whereEqualTo("establishmentOwnerId", ownerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Reservation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, ownerUid)
                    throw error
                }
        )
    }

    suspend fun createReservation(
        establishment: Establishment,
        dateLabel: String,
        timeLabel: String,
        partySize: Int,
        notes: String?,
        notifyUser: Boolean
    ): Result<String> {
        var path = "users/unknown/reservations"
        return try {
            val uid = requireUserId()
            require(dateLabel.length in 4..30) { "Fecha inválida." }
            require(timeLabel.length in 3..20) { "Hora inválida." }
            val boundedParty = partySize.coerceIn(1, 30).toLong()
            val cleanNotes = notes?.trim()?.take(400)?.ifBlank { null }

            val docRef = db.collection("users").document(uid).collection("reservations").document()
            path = docRef.path
            val confirmationMsg = if (establishment.directIntegration) {
                "Solicitud enviada directamente al panel del establecimiento."
            } else {
                "Pendiente de confirmación con ${establishment.name}."
            }

            val payload = mapOf(
                "userId" to uid,
                "establishmentId" to establishment.id,
                "establishmentOwnerId" to establishment.ownerId.takeIf { it.isNotBlank() }?.take(128),
                "establishmentName" to establishment.name.take(120),
                "establishmentPhone" to establishment.phone.take(40),
                "establishmentWhatsapp" to establishment.whatsapp?.take(40),
                "dateLabel" to dateLabel.take(30),
                "timeLabel" to timeLabel.take(20),
                "partySize" to boundedParty,
                "notes" to cleanNotes,
                "status" to ReservationStatus.PENDIENTE.name,
                "confirmationNote" to confirmationMsg.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            if (notifyUser) {
                createNotification(
                    title = "Solicitud de reserva enviada",
                    message = "${establishment.name} · $dateLabel a las $timeLabel ($boundedParty personas). Estado: Pendiente de confirmación.",
                    type = NotificationType.RESERVA,
                    relatedEstablishmentId = establishment.id
                )
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelReservation(reservation: Reservation, notifyUser: Boolean): Result<Unit> {
        var path = "users/unknown/reservations/${reservation.id}"
        return try {
            val uid = requireUserId()
            path = "users/$uid/reservations/${reservation.id}"
            db.collection("users").document(uid)
                .collection("reservations").document(reservation.id)
                .update(
                    mapOf(
                        "status" to ReservationStatus.CANCELADA.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            if (notifyUser) {
                createNotification(
                    title = "Reserva cancelada",
                    message = "Cancelaste tu solicitud en ${reservation.establishmentName} (${reservation.dateLabel} ${reservation.timeLabel}).",
                    type = NotificationType.RESERVA,
                    relatedEstablishmentId = reservation.establishmentId
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun manageReservationStatus(
        targetUserId: String,
        reservationId: String,
        newStatus: ReservationStatus,
        note: String?
    ): Result<Unit> {
        val path = "users/$targetUserId/reservations/$reservationId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            note?.trim()?.take(300)?.ifBlank { null }?.let { updates["confirmationNote"] = it }
            db.collection("users").document(targetUserId)
                .collection("reservations").document(reservationId)
                .update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REVIEWS ---
    fun observeReviewsForEstablishment(establishmentId: String): Flow<List<Review>> = flow {
        val uid = requireUserId()
        val path = "reviews"
        emitAll(
            db.collection("reviews")
                .whereEqualTo("establishmentId", establishmentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUserReviews(userId: String): Flow<List<Review>> = flow {
        require(userId.isNotBlank())
        val path = "reviews"
        emitAll(
            db.collection("reviews")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun upsertReview(
        establishment: Establishment,
        rating: Int,
        comment: String,
        photoUri: String?,
        existingReview: Review?
    ): Result<Unit> {
        var path = "reviews/unknown"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Inicia sesión para reseñar.")
            val cleanComment = comment.trim()
            require(cleanComment.length in 5..600) { "La reseña debe tener entre 5 y 600 caracteres." }
            val boundedRating = rating.coerceIn(1, 5).toLong()
            val reviewId = "${establishment.id}_${user.uid}"
            path = "reviews/$reviewId"
            val docRef = db.collection("reviews").document(reviewId)
            val cleanPhoto = photoUri?.trim()?.take(500)?.ifBlank { null }
            val userName = user.displayName?.take(80)?.ifBlank { null } ?: "Usuario MUNDI"

            if (existingReview == null) {
                val payload = mapOf(
                    "userId" to user.uid,
                    "userName" to userName,
                    "userPhotoUrl" to user.photoUrl?.toString()?.take(500),
                    "establishmentId" to establishment.id,
                    "establishmentName" to establishment.name.take(120),
                    "rating" to boundedRating,
                    "comment" to cleanComment,
                    "photoUri" to cleanPhoto,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "userName" to userName,
                    "rating" to boundedRating,
                    "comment" to cleanComment,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                user.photoUrl?.toString()?.take(500)?.let { updates["userPhotoUrl"] = it }
                if (cleanPhoto != null) updates["photoUri"] = cleanPhoto
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReview(reviewId: String): Result<Unit> {
        val path = "reviews/$reviewId"
        return try {
            requireUserId()
            db.collection("reviews").document(reviewId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---
    fun observeNotifications(userId: String): Flow<List<UserNotification>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createNotification(
        title: String,
        message: String,
        type: NotificationType,
        relatedEstablishmentId: String? = null
    ): Result<Unit> {
        var path = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.take(120),
                "message" to message.take(400),
                "type" to type.name,
                "relatedEstablishmentId" to relatedEstablishmentId?.take(128),
                "readFlag" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun seedWelcomeNotification(uid: String) {
        val docRef = db.collection("users").document(uid).collection("notifications").document("welcome_mundi")
        val payload = mapOf(
            "userId" to uid,
            "title" to "Bienvenido a MUNDI FOOD",
            "message" to "Explora restaurantes, cafeterías y promociones reales en Colombia con precios en COP y navegación con Google Maps. Si tienes un negocio, activa tu cuenta Empresa desde Perfil.",
            "type" to NotificationType.NOVEDAD.name,
            "readFlag" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications/$notificationId"
            db.collection("users").document(uid)
                .collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "readFlag" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- EXPLORATION & SEARCH HISTORY ---
    fun observeActivity(userId: String): Flow<List<UserActivity>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/activity"
        emitAll(
            db.collection("users").document(userId).collection("activity")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun logActivity(
        kind: String,
        queryText: String? = null,
        establishmentId: String? = null,
        category: String? = null
    ): Result<Unit> {
        var path = "users/unknown/activity"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("activity").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "kind" to kind,
                "queryText" to queryText?.trim()?.take(120)?.ifBlank { null },
                "establishmentId" to establishmentId?.take(128),
                "category" to category?.take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- CLOUD ESTABLISHMENTS (100% REAL BUSINESS & ADMIN CATALOG) ---
    fun observeCloudEstablishments(userId: String): Flow<List<Establishment>> = flow {
        require(userId.isNotBlank())
        val path = "establishments"
        emitAll(
            db.collection("establishments")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreEstablishmentDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toEstablishment() }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeOwnedEstablishments(ownerUid: String): Flow<List<Establishment>> = flow {
        require(ownerUid.isNotBlank())
        val path = "establishments"
        emitAll(
            db.collection("establishments")
                .whereEqualTo("ownerId", ownerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreEstablishmentDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toEstablishment() }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, ownerUid)
                    throw error
                }
        )
    }

    private fun serializeSchedule(schedule: List<DaySchedule>): List<Map<String, Any>> =
        schedule.take(7).map { d ->
            mapOf(
                "dayOfWeekIso" to d.dayOfWeekIso,
                "dayName" to d.dayName,
                "openHour" to d.openHour,
                "openMinute" to d.openMinute,
                "closeHour" to d.closeHour,
                "closeMinute" to d.closeMinute,
                "closedAllDay" to d.closedAllDay
            )
        }

    private fun serializeMenuItems(menuItems: List<MenuItem>): List<Map<String, Any>> =
        menuItems.take(100).map { m ->
            mapOf(
                "id" to m.id,
                "name" to m.name.trim().take(120),
                "description" to m.description.trim().take(300),
                "priceCop" to m.priceCop.coerceIn(500L, 5_000_000L),
                "category" to m.category.name,
                "imageUrl" to m.imageUrl.trim().take(500),
                "available" to m.available
            )
        }

    suspend fun saveBusinessEstablishment(
        existingId: String?,
        companyName: String?,
        name: String,
        description: String,
        category: String,
        cuisineType: String,
        address: String,
        neighborhood: String,
        city: String,
        latitude: Double,
        longitude: Double,
        phone: String,
        whatsapp: String?,
        averagePriceCop: Long,
        supportsReservations: Boolean,
        published: Boolean,
        coverImageUrl: String,
        schedule: List<DaySchedule> = ColombianCatalogSeed.standardWeekSchedule(),
        menuItems: List<MenuItem> = emptyList(),
        tags: List<String> = emptyList(),
        verifiedFlagForAdmin: Boolean = false,
        popularFlagForAdmin: Boolean = false
    ): Result<String> {
        val uid = requireUserId()
        val isAdmin = isCurrentUserAdmin()
        val cleanSlug = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40)
        val docId = existingId?.takeIf { it.isNotBlank() }
            ?: "est_${cleanSlug.ifBlank { "local" }}_${System.currentTimeMillis()}"
        val path = "establishments/$docId"

        return try {
            val cleanName = name.trim().take(120)
            val cleanDesc = description.trim().take(800)
            val cleanCategory = category.trim().take(60)
            val cleanCuisine = cuisineType.trim().take(60)
            val cleanAddress = address.trim().take(160)
            val cleanNeighborhood = neighborhood.trim().take(80)
            val cleanCity = city.trim().take(80)
            val cleanPhone = phone.trim().take(40)

            require(cleanName.length >= 2) { "El nombre debe tener al menos 2 caracteres." }
            require(cleanDesc.length >= 5) { "La descripción debe tener al menos 5 caracteres." }
            require(cleanAddress.length >= 3) { "Ingresa una dirección válida." }
            require(cleanNeighborhood.length >= 2) { "Ingresa el barrio o sector." }
            require(cleanCity.length >= 2) { "Ingresa la ciudad." }
            require(cleanPhone.length >= 3) { "Ingresa un teléfono de contacto válido." }

            val safeTags = tags.ifEmpty {
                listOf(cleanCategory.lowercase(), cleanCity.lowercase(), cleanNeighborhood.lowercase())
            }.take(30)

            val plan = if (isAdmin) {
                BusinessPlan.PREMIUM
            } else {
                val subSnap = db.collection("businessSubscriptions").document(uid).get().await()
                (subSnap.toObject(BusinessSubscription::class.java) ?: BusinessSubscription()).activePlan()
            }
            val verifiedByPlan = if (isAdmin) verifiedFlagForAdmin
                else plan == BusinessPlan.PRO || plan == BusinessPlan.PREMIUM
            val popularByPlan = if (isAdmin) popularFlagForAdmin
                else plan == BusinessPlan.PREMIUM

            val docRef = db.collection("establishments").document(docId)
            val isUpdate = existingId != null && existingId.isNotBlank()

            if (!isUpdate) {
                val payload = mapOf(
                    "ownerId" to uid,
                    "companyName" to companyName?.trim()?.take(120)?.ifBlank { null },
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "category" to cleanCategory,
                    "cuisineType" to cleanCuisine,
                    "address" to cleanAddress,
                    "neighborhood" to cleanNeighborhood,
                    "city" to cleanCity,
                    "latitude" to latitude.coerceIn(-90.0, 90.0),
                    "longitude" to longitude.coerceIn(-180.0, 180.0),
                    "phone" to cleanPhone,
                    "whatsapp" to whatsapp?.trim()?.take(40)?.ifBlank { null },
                    "averagePriceCop" to averagePriceCop.coerceIn(1000L, 5_000_000L),
                    "rating" to 0.0,
                    "reviewCount" to 0L,
                    "supportsReservations" to supportsReservations,
                    "directIntegration" to true,
                    "verifiedFlag" to verifiedByPlan,
                    "published" to published,
                    "popularFlag" to popularByPlan,
                    "newFlag" to true,
                    "coverImageUrl" to coverImageUrl.trim().take(500),
                    "schedule" to serializeSchedule(schedule),
                    "menuItems" to serializeMenuItems(menuItems),
                    "tags" to safeTags,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "category" to cleanCategory,
                    "cuisineType" to cleanCuisine,
                    "address" to cleanAddress,
                    "neighborhood" to cleanNeighborhood,
                    "city" to cleanCity,
                    "latitude" to latitude.coerceIn(-90.0, 90.0),
                    "longitude" to longitude.coerceIn(-180.0, 180.0),
                    "phone" to cleanPhone,
                    "averagePriceCop" to averagePriceCop.coerceIn(1000L, 5_000_000L),
                    "supportsReservations" to supportsReservations,
                    "published" to published,
                    "coverImageUrl" to coverImageUrl.trim().take(500),
                    "schedule" to serializeSchedule(schedule),
                    "menuItems" to serializeMenuItems(menuItems),
                    "tags" to safeTags,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                companyName?.trim()?.take(120)?.ifBlank { null }?.let { updates["companyName"] = it }
                whatsapp?.trim()?.take(40)?.ifBlank { null }?.let { updates["whatsapp"] = it }
                updates["verifiedFlag"] = verifiedByPlan
                updates["popularFlag"] = popularByPlan
                docRef.update(updates).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEstablishmentMenuAndSchedule(
        establishmentId: String,
        menuItems: List<MenuItem>,
        schedule: List<DaySchedule>
    ): Result<Unit> {
        val path = "establishments/$establishmentId"
        return try {
            requireUserId()
            db.collection("establishments").document(establishmentId).update(
                mapOf(
                    "menuItems" to serializeMenuItems(menuItems),
                    "schedule" to serializeSchedule(schedule),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setEstablishmentPublished(establishmentId: String, published: Boolean): Result<Unit> {
        val path = "establishments/$establishmentId"
        return try {
            requireUserId()
            db.collection("establishments").document(establishmentId).update(
                mapOf(
                    "published" to published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEstablishment(establishmentId: String): Result<Unit> {
        val path = "establishments/$establishmentId"
        return try {
            requireUserId()
            // Remove linked promotions owned by this user first
            val promos = db.collection("promotions")
                .whereEqualTo("establishmentId", establishmentId)
                .get().await()
            for (doc in promos.documents) {
                if (doc.getString("ownerId") == auth.currentUser?.uid || isCurrentUserAdmin()) {
                    doc.reference.delete().await()
                }
            }
            db.collection("establishments").document(establishmentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CLOUD PROMOTIONS (REAL BUSINESS OFFERS) ---
    fun observeCloudPromotions(userId: String): Flow<List<Promotion>> = flow {
        require(userId.isNotBlank())
        val path = "promotions"
        emitAll(
            db.collection("promotions")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Promotion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeOwnedPromotions(ownerUid: String): Flow<List<Promotion>> = flow {
        require(ownerUid.isNotBlank())
        val path = "promotions"
        emitAll(
            db.collection("promotions")
                .whereEqualTo("ownerId", ownerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Promotion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, ownerUid)
                    throw error
                }
        )
    }

    suspend fun createBusinessPromotion(
        establishment: Establishment,
        title: String,
        description: String,
        discountBadge: String,
        validUntilLabel: String,
        conditions: String,
        promoPriceCop: Long?,
        originalPriceCop: Long?
    ): Result<Unit> {
        var path = "promotions"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanDesc = description.trim().take(500)
            val cleanBadge = discountBadge.trim().take(40)
            val cleanValid = validUntilLabel.trim().take(60)
            val cleanCond = conditions.trim().take(300)

            require(cleanTitle.length >= 2) { "El título debe tener al menos 2 caracteres." }
            require(cleanDesc.length >= 5) { "La descripción debe tener al menos 5 caracteres." }
            require(cleanBadge.length >= 2) { "Indica la etiqueta de descuento (ej. 20% DCTO)." }
            require(cleanValid.length >= 2) { "Indica la vigencia de la oferta." }
            require(cleanCond.length >= 2) { "Indica las condiciones." }

            val docRef = db.collection("promotions").document()
            path = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "establishmentId" to establishment.id,
                "establishmentName" to establishment.name.take(120),
                "title" to cleanTitle,
                "description" to cleanDesc,
                "discountBadge" to cleanBadge,
                "validUntilLabel" to cleanValid,
                "conditions" to cleanCond,
                "promoPriceCop" to promoPriceCop?.coerceIn(500L, 5_000_000L),
                "originalPriceCop" to originalPriceCop?.coerceIn(500L, 5_000_000L),
                "imageUrl" to establishment.coverImageUrl.take(500),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBusinessPromotion(promotionId: String): Result<Unit> {
        val path = "promotions/$promotionId"
        return try {
            requireUserId()
            db.collection("promotions").document(promotionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- DELETE ACCOUNT & PERSONAL DATA ---
    suspend fun deleteAccountAndPersonalData(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sesión no activa.")
            val uid = user.uid
            path = "users/$uid"

            val userRef = db.collection("users").document(uid)
            val subcollections = listOf("favorites", "reservations", "notifications", "activity")
            for (sub in subcollections) {
                val docs = userRef.collection(sub).get().await()
                for (doc in docs.documents) {
                    doc.reference.delete().await()
                }
            }

            val myReviews = db.collection("reviews").whereEqualTo("userId", uid).get().await()
            for (rev in myReviews.documents) {
                rev.reference.delete().await()
            }

            val myPromos = db.collection("promotions").whereEqualTo("ownerId", uid).get().await()
            for (promo in myPromos.documents) {
                promo.reference.delete().await()
            }

            val myEstablishments = db.collection("establishments").whereEqualTo("ownerId", uid).get().await()
            for (est in myEstablishments.documents) {
                est.reference.delete().await()
            }

            db.collection("businessSubscriptions").document(uid).delete().await()
            userRef.delete().await()
            try {
                user.delete().await()
            } catch (_: Exception) {
                // If recent login required for Auth user deletion, Firestore PII is already purged and user is signed out.
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- BUSINESS PAID PLANS (businessSubscriptions/{uid}) ---
    fun observeBusinessSubscription(userId: String): Flow<BusinessSubscription> = flow {
        require(userId.isNotBlank())
        val docRef = db.collection("businessSubscriptions").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            BusinessSubscription::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = snap.id, userId = userId) ?: BusinessSubscription(userId = userId)
                    } else {
                        BusinessSubscription(userId = userId)
                    }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, docRef.path, userId)
                    emit(BusinessSubscription(userId = userId))
                }
        )
    }

    fun observePendingBusinessSubscriptions(): Flow<List<BusinessSubscription>> = flow {
        emitAll(
            db.collection("businessSubscriptions")
                .whereEqualTo("status", "pendiente")
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(
                            BusinessSubscription::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, "businessSubscriptions/pendientes", auth.currentUser?.uid.orEmpty())
                    emit(emptyList())
                }
        )
    }

    suspend fun requestBusinessPlan(
        userId: String,
        plan: BusinessPlan,
        paymentReference: String
    ): Result<Unit> {
        val path = "businessSubscriptions/$userId"
        return try {
            require(userId.isNotBlank())
            val ref = paymentReference.trim().take(80)
            if (plan != BusinessPlan.GRATIS) {
                require(ref.length >= 4) { "Ingresa la referencia de pago (mínimo 4 caracteres)." }
            }
            val payload = mutableMapOf<String, Any>(
                "userId" to userId,
                "plan" to plan.raw,
                "status" to if (plan == BusinessPlan.GRATIS) "activo" else "pendiente",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (plan == BusinessPlan.GRATIS) {
                payload["paymentReference"] = FieldValue.delete()
                payload["requestedAt"] = FieldValue.delete()
                payload["activatedAt"] = FieldValue.serverTimestamp()
                payload["activatedBy"] = "owner"
            } else {
                payload["paymentReference"] = ref
                payload["requestedAt"] = FieldValue.serverTimestamp()
                payload["activatedAt"] = FieldValue.delete()
                payload["activatedBy"] = FieldValue.delete()
            }
            db.collection("businessSubscriptions").document(userId)
                .set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun activateBusinessPlan(
        userId: String,
        plan: BusinessPlan,
        adminUid: String
    ): Result<Unit> {
        val path = "businessSubscriptions/$userId"
        return try {
            require(userId.isNotBlank())
            db.collection("businessSubscriptions").document(userId)
                .set(
                    mapOf(
                        "userId" to userId,
                        "plan" to plan.raw,
                        "status" to "activo",
                        "activatedAt" to FieldValue.serverTimestamp(),
                        "activatedBy" to adminUid.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()

            val owned = db.collection("establishments").whereEqualTo("ownerId", userId).get().await()
            val verified = plan == BusinessPlan.PRO || plan == BusinessPlan.PREMIUM
            val popular = plan == BusinessPlan.PREMIUM
            for (doc in owned.documents) {
                doc.reference.update(
                    mapOf(
                        "verifiedFlag" to verified,
                        "popularFlag" to popular,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectBusinessPlan(userId: String): Result<Unit> {
        val path = "businessSubscriptions/$userId"
        return try {
            db.collection("businessSubscriptions").document(userId)
                .set(
                    mapOf(
                        "status" to "rechazado",
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- IN-APP OTA RELEASE CONFIG (/app_config/release) ---
    fun observeAppRelease(userId: String): Flow<AppReleaseInfo?> = flow {
        require(userId.isNotBlank())
        val docRef = db.collection("app_config").document("release")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AppReleaseInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(null)
                }
        )
    }

    suspend fun fetchAppReleaseOnce(): Result<AppReleaseInfo?> {
        val path = "app_config/release"
        return try {
            requireUserId()
            val snap = db.collection("app_config").document("release").get().await()
            val release = if (snap.exists()) {
                snap.toObject(AppReleaseInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(release)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun publishAppRelease(
        latestVersionCode: Long,
        latestVersionName: String,
        apkDownloadUrl: String,
        releaseNotes: String,
        forceUpdate: Boolean,
        sha256Checksum: String?
    ): Result<Unit> {
        val path = "app_config/release"
        return try {
            val uid = requireUserId()
            require(isCurrentUserAdmin()) { "Solo el administrador autorizado puede publicar actualizaciones." }
            require(latestVersionCode in 1L..1_000_000L) { "El código de versión debe estar entre 1 y 1.000.000." }

            val cleanName = latestVersionName.trim().take(40)
            require(cleanName.isNotEmpty()) { "Ingresa el nombre de versión (ej. 1.1.0)." }

            val cleanUrl = apkDownloadUrl.trim().take(500)
            if (cleanUrl.isNotEmpty()) {
                AppUpdateManager.validateHttpsDownloadUrl(cleanUrl).getOrThrow()
            }

            val cleanNotes = releaseNotes.trim().take(1000)
            require(cleanNotes.isNotEmpty()) { "Describe las novedades de esta versión." }

            val cleanSha = sha256Checksum?.trim()?.lowercase()?.ifBlank { null }
            if (cleanSha != null) {
                require(AppUpdateManager.isValidChecksumFormat(cleanSha)) {
                    "El hash SHA-256 debe tener exactamente 64 caracteres hexadecimales."
                }
            }

            val payload = mutableMapOf<String, Any>(
                "latestVersionCode" to latestVersionCode,
                "latestVersionName" to cleanName,
                "apkDownloadUrl" to cleanUrl,
                "releaseNotes" to cleanNotes,
                "forceUpdate" to forceUpdate,
                "publishedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanSha != null) {
                payload["sha256Checksum"] = cleanSha
            }

            db.collection("app_config").document("release").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
