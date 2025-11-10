package com.abhisekh.tripventures.tripventures_backend

import java.util.Collections.emptyList

data class ExploreResponse(
    val city: String,
    val country: String?,
    val latitude: Double?,
    val longitude: Double?,
    val events: MutableList<out Any?>? = emptyList()
)

data class EventDto(
    val name: String,
    val date: String?,
    val url:String?,
    val venue: String?
)