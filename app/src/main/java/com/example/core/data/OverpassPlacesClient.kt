package com.example.core.data

import com.example.core.model.GastronomyCategory
import com.example.core.util.Formatters
import com.example.core.util.OsmOpeningHoursParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class LiveMapPlace(
    val id: String,
    val name: String,
    val category: String,
    val cuisine: String? = null,
    val address: String? = null,
    val phone: String? = null,
    val openingHoursRaw: String? = null,
    val latitude: Double,
    val longitude: Double,
    val openStatus: OsmOpeningHoursParser.HoursStatus
)

/**
 * Queries real, live gastronomic businesses from OpenStreetMap via the free Overpass API
 * (zero API keys required), with automatic mirror fallback for reliability.
 */
object OverpassPlacesClient {

    private val endpoints = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )

    private const val MAX_RESULTS = 80
    private const val USER_AGENT = "MundiFoodAndroid/1.0 (OpenStreetMap gastronomy discovery)"

    suspend fun fetchNearbyPlaces(
        lat: Double,
        lon: Double,
        radiusMeters: Int = 2500
    ): Result<List<LiveMapPlace>> = withContext(Dispatchers.IO) {
        val safeRadius = radiusMeters.coerceIn(500, 6000)
        val query = """
            [out:json][timeout:12];
            (
              node["amenity"~"^(restaurant|cafe|fast_food|bakery|ice_cream|bar|pub|food_court|biergarten)$"]["name"](around:$safeRadius,$lat,$lon);
              way["amenity"~"^(restaurant|cafe|fast_food|bakery|ice_cream|bar|pub|food_court|biergarten)$"]["name"](around:$safeRadius,$lat,$lon);
              node["shop"~"^(bakery|pastry|coffee|confectionery|ice_cream)$"]["name"](around:$safeRadius,$lat,$lon);
            );
            out center tags 120;
        """.trimIndent()
        executeQuery(query, referenceLat = lat, referenceLon = lon)
    }

    suspend fun fetchPlacesInBounds(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): Result<List<LiveMapPlace>> = withContext(Dispatchers.IO) {
        val s = minLat.coerceIn(-90.0, 90.0)
        val n = maxLat.coerceIn(-90.0, 90.0)
        val w = minLon.coerceIn(-180.0, 180.0)
        val e = maxLon.coerceIn(-180.0, 180.0)
        // Guard against excessively huge world-level bounding boxes
        val clampedN = if (n - s > 0.25) s + 0.25 else n
        val clampedE = if (e - w > 0.25) w + 0.25 else e
        val centerLat = (s + clampedN) / 2.0
        val centerLon = (w + clampedE) / 2.0

        val query = """
            [out:json][timeout:12];
            (
              node["amenity"~"^(restaurant|cafe|fast_food|bakery|ice_cream|bar|pub|food_court|biergarten)$"]["name"]($s,$w,$clampedN,$clampedE);
              way["amenity"~"^(restaurant|cafe|fast_food|bakery|ice_cream|bar|pub|food_court|biergarten)$"]["name"]($s,$w,$clampedN,$clampedE);
              node["shop"~"^(bakery|pastry|coffee|confectionery|ice_cream)$"]["name"]($s,$w,$clampedN,$clampedE);
            );
            out center tags 120;
        """.trimIndent()
        executeQuery(query, referenceLat = centerLat, referenceLon = centerLon)
    }

    private fun executeQuery(
        query: String,
        referenceLat: Double,
        referenceLon: Double
    ): Result<List<LiveMapPlace>> {
        var lastError: Exception? = null
        val encodedBody = "data=" + URLEncoder.encode(query, "UTF-8")

        for (endpoint in endpoints) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 9000
                    readTimeout = 13000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(encodedBody)
                    writer.flush()
                }

                val code = conn.responseCode
                if (code !in 200..299) {
                    lastError = IllegalStateException("Servicio del mapa respondió con HTTP $code")
                    continue
                }

                val responseText = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use {
                    it.readText()
                }
                val parsed = parseOverpassJson(responseText, referenceLat, referenceLon)
                return Result.success(parsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            } finally {
                conn?.disconnect()
            }
        }

        return Result.failure(
            lastError ?: IllegalStateException("No se pudieron consultar negocios cercanos en el mapa.")
        )
    }

    private fun parseOverpassJson(
        rawJson: String,
        referenceLat: Double,
        referenceLon: Double
    ): List<LiveMapPlace> {
        val root = JSONObject(rawJson)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val seenKeys = mutableSetOf<String>()
        val results = mutableListOf<LiveMapPlace>()

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val tags = el.optJSONObject("tags") ?: continue
            val name = tags.optString("name").trim()
            if (name.length < 2) continue

            val type = el.optString("type", "node")
            val idNum = el.optLong("id", 0L)
            val centerObj = el.optJSONObject("center")
            val lat = if (el.has("lat")) el.optDouble("lat") else centerObj?.optDouble("lat") ?: Double.NaN
            val lon = if (el.has("lon")) el.optDouble("lon") else centerObj?.optDouble("lon") ?: Double.NaN
            if (lat.isNaN() || lon.isNaN()) continue

            val dedupeKey = "${name.lowercase()}_${(lat * 1000).toInt()}_${(lon * 1000).toInt()}"
            if (!seenKeys.add(dedupeKey)) continue

            val amenity = tags.optString("amenity").lowercase()
            val shop = tags.optString("shop").lowercase()
            val rawCuisine = tags.optString("cuisine").trim().ifBlank { null }
            val category = mapOsmCategory(amenity, shop, rawCuisine)

            val street = tags.optString("addr:street").trim()
            val house = tags.optString("addr:housenumber").trim()
            val suburb = tags.optString("addr:suburb").trim().ifBlank { tags.optString("addr:neighbourhood").trim() }
            val address = listOfNotNull(
                listOf(street, house).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null },
                suburb.ifBlank { null }
            ).joinToString(" · ").ifBlank { null }

            val phone = tags.optString("contact:phone").trim()
                .ifBlank { tags.optString("phone").trim() }
                .ifBlank { null }

            val openingHoursRaw = tags.optString("opening_hours").trim().ifBlank { null }
            val openStatus = OsmOpeningHoursParser.evaluate(openingHoursRaw)

            results.add(
                LiveMapPlace(
                    id = "osm_${type}_$idNum",
                    name = name,
                    category = category,
                    cuisine = rawCuisine?.replace(';', ',')
                        ?.split(",")
                        ?.map { it.trim().replace('_', ' ') }
                        ?.filter { it.isNotBlank() }
                        ?.take(2)
                        ?.joinToString(" · ") { token ->
                            token.replaceFirstChar { ch -> ch.uppercaseChar() }
                        },
                    address = address,
                    phone = phone,
                    openingHoursRaw = openingHoursRaw,
                    latitude = lat,
                    longitude = lon,
                    openStatus = openStatus
                )
            )
        }

        // Prioritize closest places while keeping those with verified opening hours easily accessible
        return results.sortedWith(
            compareBy<LiveMapPlace>(
                { Formatters.haversineMeters(referenceLat, referenceLon, it.latitude, it.longitude) },
                { if (it.openStatus.isOpenNow != null) 0 else 1 }
            )
        ).take(MAX_RESULTS)
    }

    private fun mapOsmCategory(amenity: String, shop: String, cuisine: String?): String {
        val c = cuisine?.lowercase().orEmpty()
        if (c.contains("pizza")) return GastronomyCategory.PIZZERIAS.label
        if (c.contains("burger")) return GastronomyCategory.HAMBURGUESERIAS.label
        if (c.contains("coffee")) return GastronomyCategory.CAFETERIAS.label
        if (c.contains("ice_cream") || c.contains("dessert")) return GastronomyCategory.POSTRES.label
        if (c.contains("colombian") || c.contains("regional") || c.contains("traditional")) {
            return GastronomyCategory.COMIDA_TRADICIONAL.label
        }

        return when {
            amenity == "cafe" || shop == "coffee" -> GastronomyCategory.CAFETERIAS.label
            amenity == "bakery" || shop == "bakery" || shop == "pastry" -> GastronomyCategory.PANADERIAS.label
            amenity == "fast_food" || amenity == "food_court" -> GastronomyCategory.COMIDA_RAPIDA.label
            amenity == "ice_cream" || shop == "ice_cream" || shop == "confectionery" -> GastronomyCategory.POSTRES.label
            amenity == "bar" || amenity == "pub" || amenity == "biergarten" -> GastronomyCategory.BEBIDAS.label
            else -> GastronomyCategory.RESTAURANTES.label
        }
    }
}
