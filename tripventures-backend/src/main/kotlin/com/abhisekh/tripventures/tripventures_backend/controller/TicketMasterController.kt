package com.abhisekh.tripventures.tripventures_backend.controller

import com.abhisekh.tripventures.tripventures_backend.security.TicketMasterService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
class TicketMasterController(private val ticketMasterService: TicketMasterService) {
    @GetMapping("/test/ticketmaster")
    fun techEvents(@RequestParam  city: String): String {
        return ticketMasterService.searchEvents(city)
    }
}