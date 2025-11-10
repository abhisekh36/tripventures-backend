package com.abhisekh.tripventures.tripventures_backend.controller

import com.abhisekh.tripventures.tripventures_backend.security.GeoapifyService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
class GeoApifyController(private val geoApifyService: GeoapifyService) {
    @GetMapping("/test/geoapify")
    fun testGeoCode(@RequestParam city: String): String{
        return geoApifyService.geoCodeCity(city)
    }

}