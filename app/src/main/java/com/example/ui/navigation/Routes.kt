package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object MapsRoute
@Serializable object DiscoverRoute
@Serializable object FavoritesRoute
@Serializable object ProfileRoute

@Serializable data class EstablishmentDetailRoute(val establishmentId: String)
@Serializable object NotificationsRoute
@Serializable object ReservationsRoute
@Serializable object AdminRoute
@Serializable object BusinessRoute
