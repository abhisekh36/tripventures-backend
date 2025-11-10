package com.abhisekh.tripventures.tripventures_backend.controller

import com.abhisekh.tripventures.tripventures_backend.security.GeoDBService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import com.abhisekh.tripventures.tripventures_backend.security.CityResponse

@RestController
class GeoDBController(private val geoDbService: GeoDBService) {

    @GetMapping("/api/test/geodb")
    fun testCity(@RequestParam city: String): List<CityResponse> {
        return geoDbService.searchCity(city)
    }
}


