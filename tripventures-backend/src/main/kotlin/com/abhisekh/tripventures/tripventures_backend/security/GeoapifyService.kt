package com.abhisekh.tripventures.tripventures_backend.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClient

@Service
class GeoapifyService(
    private val webClient: WebClient,
    @Value("\${geoapify.api.key}") private val geoapifyApiKey: String
)
{
    fun geoCodeCity(city: String): String{
        val url = "https://api.geoapify.com/v1/geocode/search?text=$city&apiKey=$geoapifyApiKey"

        return webClient.get()
            .uri(url)
            .retrieve()
            .bodyToMono(String::class.java)
            .block()!!
    }



}