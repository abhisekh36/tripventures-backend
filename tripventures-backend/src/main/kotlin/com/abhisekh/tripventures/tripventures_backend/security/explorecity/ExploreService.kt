package com.abhisekh.tripventures.tripventures_backend.security.explorecity


import com.abhisekh.tripventures.tripventures_backend.EventDto
import com.abhisekh.tripventures.tripventures_backend.ExploreResponse
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.util.UriComponentsBuilder
import java.util.Collections.emptyList


@Service
class ExploreService(
    private val webClient: WebClient,

    // keys from application.properties (which you already set to environment variables)
    @Value("\${geodb.api.key}") private val geodbApiKey: String,
    @Value("\${geoapify.api.key}") private val geoapifyApiKey: String,
    @Value("\${ticketmaster.api.key}") private val ticketmasterApiKey: String
) {
    private val log = LoggerFactory.getLogger(ExploreService::class.java)
    private val mapper = jacksonObjectMapper()

    // Public function the controller will call
    fun exploreCity(city: String): ExploreResponse {
        // Step A: try to get a basic geo metadata (name, country, lat/lon) from GeoDB (RapidAPI)
        val geodbInfo = try {
            callGeoDb(city)
        } catch (ex: Exception) {
            log.warn("GeoDB call failed: ${ex.message}")
            null
        }

        // Step B: try to get coordinates from Geoapify (fallback/verification). Use it if available.
        val geoapifyCoords = try {
            callGeoapify(city)
        } catch (ex: Exception) {
            log.warn("Geoapify call failed: ${ex.message}")
            null
        }

        // Decide coordinates: prefer Geoapify if present, else GeoDB
        val latitude = geoapifyCoords?.first ?: geodbInfo?.get("latitude")?.asDouble()
        val longitude = geoapifyCoords?.second ?: geodbInfo?.get("longitude")?.asDouble()

        // Step C: fetch events from Ticketmaster (use city name; you can improve later by using lat/lon)
        val events = try {
            callTicketmaster(city)
        } catch (ex: Exception) {
            log.warn("Ticketmaster call failed: ${ex.message}")
            emptyList()
        }

        val cityName = geodbInfo?.get("city")?.asText() ?: city
        val country = geodbInfo?.get("country")?.asText()

        return ExploreResponse(
            city = cityName,
            country = country,
            latitude = latitude,
            longitude = longitude,
            events = events
        )
    }

    // --- helper methods ---

    // GeoDB: get first matched city (RapidAPI)
    private fun callGeoDb(city: String): JsonNode? {
        val url = UriComponentsBuilder
            .fromHttpUrl("https://wft-geo-db.p.rapidapi.com/v1/geo/cities")
            .queryParam("namePrefix", city)
            .queryParam("limit", 1)
            .build()
            .toUriString()

        val resp = webClient.get()
            .uri(url)
            .header("X-RapidAPI-Key", geodbApiKey)
            .header("X-RapidAPI-Host", "wft-geo-db.p.rapidapi.com")
            .retrieve()
            .bodyToMono(String::class.java)
            .block() ?: throw RuntimeException("Empty response from GeoDB")

        val root = mapper.readTree(resp)
        val data = root["data"]
        if (data == null || !data.isArray || data.size() == 0) return null
        return data[0]
    }

    // Geoapify: return Pair(lat, lon) if found
    private fun callGeoapify(city: String): Pair<Double, Double>? {
        val url = UriComponentsBuilder
            .fromHttpUrl("https://api.geoapify.com/v1/geocode/search")
            .queryParam("text", city)
            .queryParam("limit", 1)
            .queryParam("apiKey", geoapifyApiKey)
            .build()
            .toUriString()

        val resp = webClient.get()
            .uri(url)
            .retrieve()
            .bodyToMono(String::class.java)
            .block() ?: return null

        val root = mapper.readTree(resp)
        val results = root["results"]
        if (results == null || !results.isArray || results.size() == 0) return null
        val r = results[0]
        val lat = r["lat"]?.asDouble()
        val lon = r["lon"]?.asDouble()
        return if (lat != null && lon != null) Pair(lat, lon) else null
    }

    // Ticketmaster: parse events list into EventDto
    private fun callTicketmaster(city: String): MutableList<out Any?>? {
        val url = UriComponentsBuilder
            .fromHttpUrl("https://app.ticketmaster.com/discovery/v2/events.json")
            .queryParam("city", city)
            .queryParam("apikey", ticketmasterApiKey)
            .queryParam("size", 10) // limit result size for performance
            .build()
            .toUriString()

        val resp = webClient.get()
            .uri(url)
            .retrieve()
            .bodyToMono(String::class.java)
            .block() ?: return emptyList()

        val root = mapper.readTree(resp)
        val eventsNode = root.path("_embedded").path("events")
        if (eventsNode.isMissingNode || !eventsNode.isArray) return emptyList()

        val list = mutableListOf<EventDto>()
        for (ev in eventsNode) {
            val name = ev["name"]?.asText()
            // date extraction: try localDate
            val date = ev.path("dates").path("start").path("localDate").asText(null)
            val urlStr = ev["url"]?.asText(null)
            // venue: try to grab first venue name
            val venue = ev.path("_embedded").path("venues").let { vnode ->
                if (vnode.isArray && vnode.size() > 0) vnode[0]["name"]?.asText(null) else null
            }
            if (name != null) {
                list.add(EventDto(name = name, date = date, url = urlStr, venue = venue))
            }
        }
        return list
    }
}


