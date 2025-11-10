package com.abhisekh.tripventures.tripventures_backend.security

import org.springframework.stereotype.Service
import org.springframework.web.client.RestTemplate
import org.springframework.web.util.UriComponentsBuilder
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper

import org.springframework.beans.factory.annotation.Value


@Service
class GeoDBService(
    @Value("\${geodb.api.key}") private val apiKey: String // inject API key from application.properties
) {

    private val restTemplate = RestTemplate()
    private val apiUrl = "https://wft-geo-db.p.rapidapi.com/v1/geo/cities"

    fun searchCity(city: String): List<CityResponse> {
        val url = UriComponentsBuilder
            .fromUriString(apiUrl) // updated method
            .queryParam("namePrefix", city)
            .queryParam("limit", 5)
            .build()
            .toUriString()

        val headers = org.springframework.http.HttpHeaders().apply {
            set("x-rapidapi-key", apiKey)
            set("x-rapidapi-host", "wft-geo-db.p.rapidapi.com")
        }

        val entity = org.springframework.http.HttpEntity<String>(headers)
        val response = restTemplate.exchange(url, org.springframework.http.HttpMethod.GET, entity, String::class.java)

        val mapper = jacksonObjectMapper()
        val root: JsonNode = mapper.readTree(response.body)
        val dataNodes = root["data"]

        return dataNodes.map {
            CityResponse(
                name = it["city"].asText(),
                country = it["country"].asText(),
                region = it["region"].asText(),
                latitude = it["latitude"].asDouble(),
                longitude = it["longitude"].asDouble()
            )
        }
    }
}

// Make sure this is either in the same file or imported correctly
data class CityResponse(
    val name: String,
    val country: String,
    val region: String,
    val latitude: Double,
    val longitude: Double
)
