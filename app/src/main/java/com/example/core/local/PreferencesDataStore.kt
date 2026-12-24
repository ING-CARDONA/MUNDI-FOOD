package com.example.core.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.DiscoverFeedTab
import com.example.core.model.SearchFilterState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mundi_food_prefs")

class PreferencesDataStore(private val context: Context) {

    private object Keys {
        val FILTER_CATEGORY = stringPreferencesKey("filter_category")
        val FILTER_MAX_DISTANCE_KM = intPreferencesKey("filter_max_distance_km")
        val FILTER_MAX_PRICE_COP = longPreferencesKey("filter_max_price_cop")
        val FILTER_MIN_RATING = stringPreferencesKey("filter_min_rating")
        val FILTER_OPEN_NOW = booleanPreferencesKey("filter_open_now")
        val FILTER_RESERVATIONS_ONLY = booleanPreferencesKey("filter_reservations_only")
        val FILTER_TIME_WINDOW = stringPreferencesKey("filter_time_window")
        val FILTER_FEED_TAB = stringPreferencesKey("filter_feed_tab")
        val SEARCH_RADIUS_KM = intPreferencesKey("search_radius_km")
        val GITHUB_UPDATE_REPO = stringPreferencesKey("github_update_repo")
    }

    val persistedFilters: Flow<SearchFilterState> = context.dataStore.data.map { prefs ->
        val feedTabRaw = prefs[Keys.FILTER_FEED_TAB]
        val feedTab = DiscoverFeedTab.entries.firstOrNull { it.name == feedTabRaw } ?: DiscoverFeedTab.TODOS
        SearchFilterState(
            query = "",
            selectedCategory = prefs[Keys.FILTER_CATEGORY],
            maxDistanceKm = prefs[Keys.FILTER_MAX_DISTANCE_KM],
            maxPriceCop = prefs[Keys.FILTER_MAX_PRICE_COP],
            minRating = prefs[Keys.FILTER_MIN_RATING]?.toDoubleOrNull(),
            openNowOnly = prefs[Keys.FILTER_OPEN_NOW] ?: false,
            reservationsOnly = prefs[Keys.FILTER_RESERVATIONS_ONLY] ?: false,
            preferredTimeWindow = prefs[Keys.FILTER_TIME_WINDOW],
            feedTab = feedTab
        )
    }

    val searchRadiusKm: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.SEARCH_RADIUS_KM] ?: 15
    }

    companion object {
        const val DEFAULT_GITHUB_UPDATE_REPO = "ING-CARDONA/MUNDI-FOOD"
    }

    val githubUpdateRepo: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.GITHUB_UPDATE_REPO] ?: DEFAULT_GITHUB_UPDATE_REPO
    }

    suspend fun saveFilters(state: SearchFilterState) {
        context.dataStore.edit { prefs ->
            if (state.selectedCategory != null) prefs[Keys.FILTER_CATEGORY] = state.selectedCategory
            else prefs.remove(Keys.FILTER_CATEGORY)

            if (state.maxDistanceKm != null) prefs[Keys.FILTER_MAX_DISTANCE_KM] = state.maxDistanceKm
            else prefs.remove(Keys.FILTER_MAX_DISTANCE_KM)

            if (state.maxPriceCop != null) prefs[Keys.FILTER_MAX_PRICE_COP] = state.maxPriceCop
            else prefs.remove(Keys.FILTER_MAX_PRICE_COP)

            if (state.minRating != null) prefs[Keys.FILTER_MIN_RATING] = state.minRating.toString()
            else prefs.remove(Keys.FILTER_MIN_RATING)

            prefs[Keys.FILTER_OPEN_NOW] = state.openNowOnly
            prefs[Keys.FILTER_RESERVATIONS_ONLY] = state.reservationsOnly

            if (state.preferredTimeWindow != null) prefs[Keys.FILTER_TIME_WINDOW] = state.preferredTimeWindow
            else prefs.remove(Keys.FILTER_TIME_WINDOW)

            prefs[Keys.FILTER_FEED_TAB] = state.feedTab.name
        }
    }

    suspend fun saveSearchRadiusKm(radiusKm: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SEARCH_RADIUS_KM] = radiusKm.coerceIn(1, 50)
        }
    }

    suspend fun saveGithubUpdateRepo(repo: String) {
        context.dataStore.edit { prefs ->
            val clean = repo.trim()
            if (clean.isEmpty()) prefs.remove(Keys.GITHUB_UPDATE_REPO)
            else prefs[Keys.GITHUB_UPDATE_REPO] = clean
        }
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
