package com.abhisekh.tripventures.tripventures_backend.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClient

@Service
class TicketMasterService(
    private val webClient:WebClient,
    @Value("\${ticketmaster.api.key}") private val TicketMasterApiKey: String
)
{
    fun searchEvents(city: String): String{
        val url = "https://app.ticketmaster.com/discovery/v2/events.json?city=$city&apikey=$TicketMasterApiKey"

        return webClient.get()
            .uri (url)
            .retrieve()
            .bodyToMono(String::class.java)
            .block()!!

    }

}