package com.abhisekh.tripventures.tripventures_backend.controller

import com.abhisekh.tripventures.tripventures_backend.security.GeoDBService
import com.abhisekh.tripventures.tripventures_backend.security.GeoapifyService
import com.abhisekh.tripventures.tripventures_backend.security.TicketMasterService
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.reactive.function.client.WebClient
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

data class PlaceWithImage(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val country: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val imageUrl: String,
    val rating: String = "4.5",
    val reviewCount: String = "100+",
    val available: Boolean = true
)

data class EventWithImage(
    val id: String,
    val name: String,
    val date: String?,
    val venue: String?,
    val url: String?,
    val imageUrl: String,
    val city: String,
    val priceRange: String = "$$",
    val available: Boolean = true
)

data class TripPackage(
    val id: String,
    val title: String,
    val destination: String,
    val duration: String,
    val price: String,
    val description: String,
    val imageUrl: String,
    val rating: String,
    val available: Boolean,
    val spotsLeft: Int,
    val includes: List<String>
)

@RestController
@RequestMapping("/api")
class ExploreController(
    private val geoDbService: GeoDBService,
    private val ticketMasterService: TicketMasterService,
    private val geoApifyService: GeoapifyService,
    @Value("\${unsplash.api.key}") private val unsplashApiKey: String
) {

    private val webClient = WebClient.builder()
        .baseUrl("https://api.unsplash.com")
        .build()

    // IMPROVED: Larger cache with TTL consideration
    private val imageCache = ConcurrentHashMap<String, String>(500)

    // EXPANDED: More cities for better variety
    private val topCities = listOf(
        "Paris", "Tokyo", "New York", "London", "Dubai", "Singapore", "Barcelona",
        "Rome", "Amsterdam", "Sydney", "Bangkok", "Istanbul", "Prague", "Vienna",
        "Madrid", "Berlin", "Athens", "Lisbon", "Copenhagen", "Stockholm",
        "Oslo", "Helsinki", "Reykjavik", "Dublin", "Edinburgh", "Brussels",
        "Zurich", "Geneva", "Munich", "Hamburg", "Frankfurt", "Milan",
        "Venice", "Florence", "Naples", "Montreal", "Toronto", "Vancouver",
        "Los Angeles", "San Francisco", "Chicago", "Miami", "Las Vegas",
        "Seattle", "Boston", "Washington DC", "Philadelphia", "Denver",
        "Austin", "Portland", "San Diego", "Phoenix", "Budapest", "Warsaw",
        "Cairo", "Marrakech", "Cape Town", "Rio de Janeiro", "Buenos Aires",
        "Lima", "Mexico City", "Havana", "Seoul", "Beijing", "Shanghai",
        "Hong Kong", "Mumbai", "Delhi", "Kuala Lumpur", "Ho Chi Minh City"
    )

    // TOP DESTINATIONS WITH IMAGES (50-100 results)
    @GetMapping("/geodb/top-destinations")
    fun getTopDestinations(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") limit: Int
    ): ResponseEntity<List<PlaceWithImage>> {

        val startIndex = page * limit
        val endIndex = minOf(startIndex + limit, topCities.size)

        // Handle pagination beyond available cities
        val pageCities = if (startIndex >= topCities.size) {
            topCities.shuffled().take(limit) // Return shuffled cities for infinite scroll
        } else {
            topCities.subList(startIndex, endIndex)
        }

        val destinations = pageCities.mapIndexed { index, city ->
            val cityData = try {
                geoDbService.searchCity(city).firstOrNull()
            } catch (e: Exception) {
                null
            }

            PlaceWithImage(
                id = "dest_${startIndex + index}_${city.hashCode()}",
                name = cityData?.name ?: city,
                description = "Explore the beauty and culture of ${cityData?.name ?: city}",
                category = "destination",
                country = cityData?.country ?: "International",
                region = cityData?.region ?: "Popular",
                latitude = cityData?.latitude ?: 0.0,
                longitude = cityData?.longitude ?: 0.0,
                imageUrl = fetchUnsplashImage("$city skyline cityscape downtown", startIndex + index),
                rating = String.format("%.1f", 4.0 + Math.random() * 1.0),
                reviewCount = "${(100..5000).random()}",
                available = true
            )
        }

        return ResponseEntity.ok(destinations)
    }

    // UPCOMING EVENTS WITH IMAGES (50-100 results)
    @GetMapping("/events/upcoming")
    fun getUpcomingEvents(
        @RequestParam(defaultValue = "New York") city: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") limit: Int
    ): ResponseEntity<List<EventWithImage>> {

        val rawEvents = generateFallbackEvents(city, page, limit)
        return ResponseEntity.ok(rawEvents)
    }

    // NEARBY ATTRACTIONS WITH IMAGES (50-100 results)
    @GetMapping("/geoapify/places")
    fun getNearbyAttractions(
        @RequestParam(defaultValue = "Paris") city: String,
        @RequestParam(defaultValue = "tourist_attraction") category: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") limit: Int
    ): ResponseEntity<List<PlaceWithImage>> {

        val attractions = generateAttractions(city, category, page, limit)
        return ResponseEntity.ok(attractions)
    }

    // TRENDING TRIPS WITH IMAGES (50-100 results)
    @GetMapping("/explore/trending")
    fun getTrendingTrips(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") limit: Int
    ): ResponseEntity<List<TripPackage>> {

        val trips = generateTrendingTrips(page, limit)
        return ResponseEntity.ok(trips)
    }

    // HOTELS WITH IMAGES (50-100 results)
    @GetMapping("/hotels")
    fun getHotels(
        @RequestParam(defaultValue = "Paris") city: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") limit: Int
    ): ResponseEntity<List<PlaceWithImage>> {

        val hotels = generateHotels(city, page, limit)
        return ResponseEntity.ok(hotels)
    }

    // SEARCH ALL (destinations, events, hotels, attractions)
    @GetMapping("/search/all")
    fun searchAll(
        @RequestParam query: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") limit: Int
    ): ResponseEntity<Map<String, Any>> {

        val destinations = try {
            geoDbService.searchCity(query).take(10).mapIndexed { index, city ->
                PlaceWithImage(
                    id = "search_city_${city.name}_${index}",
                    name = city.name,
                    description = "${city.region}, ${city.country}",
                    category = "destination",
                    country = city.country,
                    region = city.region,
                    latitude = city.latitude,
                    longitude = city.longitude,
                    imageUrl = fetchUnsplashImage("${city.name} city", index),
                    rating = String.format("%.1f", 4.0 + Math.random() * 1.0),
                    available = true
                )
            }
        } catch (e: Exception) {
            emptyList()
        }

        val events = generateFallbackEvents(query, 0, 10)

        val results = mapOf(
            "destinations" to destinations,
            "events" to events,
            "hotels" to generateHotels(query, 0, 10),
            "attractions" to generateAttractions(query, "all", 0, 10)
        )

        return ResponseEntity.ok(results)
    }

    // IMPROVED: FETCH UNSPLASH IMAGE WITH UNIQUE KEYWORDS
    private fun fetchUnsplashImage(keyword: String, index: Int = 0): String {
        val cacheKey = "$keyword-$index"

        // Return cached image if available
        imageCache[cacheKey]?.let { return it }

        return try {
            // CRITICAL FIX: Add random seed to make each search truly unique
            val randomSeed = (index * 37 + keyword.hashCode()) % 1000

            val variations = listOf(
                "landscape photography", "aerial drone view", "golden hour sunset", "modern architecture",
                "street scene bustling", "famous landmark iconic", "wide panorama", "night skyline lights",
                "travel destination paradise", "colorful cityscape", "urban exploring", "stunning scenic view",
                "photography professional", "amazing place", "beautiful location", "tourist attraction popular"
            )
            val variation = variations[randomSeed % variations.size]

            // Add extra uniqueness by using multiple query strategies
            val searchQuery = when (randomSeed % 4) {
                0 -> "$keyword $variation"
                1 -> "$variation $keyword"
                2 -> keyword.split(" ").shuffled().joinToString(" ") + " $variation"
                else -> "$keyword ${variations[(randomSeed + index) % variations.size]}"
            }

            val response = webClient.get()
                .uri { builder ->
                    builder.path("/search/photos")
                        .queryParam("query", searchQuery)
                        .queryParam("page", ((randomSeed + index) % 30) + 1) // Use pages 1-30
                        .queryParam("per_page", 30)
                        .queryParam("orientation", "landscape")
                        .queryParam("order_by", if (index % 2 == 0) "relevant" else "latest")
                        .queryParam("client_id", unsplashApiKey)
                        .build()
                }
                .retrieve()
                .bodyToMono(Map::class.java)
                .timeout(Duration.ofSeconds(5))
                .block()

            val results = response?.get("results") as? List<*>
            if (!results.isNullOrEmpty()) {
                // CRITICAL: Use different images from the result set
                val imageIndex = (index * 7 + randomSeed) % minOf(results.size, 30)
                val photo = results[imageIndex] as? Map<*, *>
                val urls = photo?.get("urls") as? Map<*, *>
                val imageUrl = urls?.get("regular") as? String
                    ?: "https://images.unsplash.com/photo-1488646953014-85cb44e25828"

                // Cache the result
                imageCache[cacheKey] = imageUrl
                imageUrl
            } else {
                val fallback = "https://images.unsplash.com/photo-1488646953014-85cb44e25828"
                imageCache[cacheKey] = fallback
                fallback
            }
        } catch (e: Exception) {
            val fallback = "https://images.unsplash.com/photo-1488646953014-85cb44e25828"
            imageCache[cacheKey] = fallback
            fallback
        }
    }

    // HELPER: Generate Fallback Events with better variety
    private fun generateFallbackEvents(city: String, page: Int, limit: Int): List<EventWithImage> {
        val eventTypes = listOf(
            "Music Festival", "Art Exhibition", "Food Festival", "Tech Conference",
            "Sports Event", "Theater Show", "Comedy Night", "Cultural Fair",
            "Film Festival", "Jazz Concert", "Rock Concert", "Dance Performance"
        )

        return (0 until limit).map { i ->
            val index = page * limit + i
            val eventType = eventTypes[index % eventTypes.size]

            EventWithImage(
                id = "event_${city}_$index",
                name = "$eventType in $city",
                date = "2025-${(11..12).random()}-${String.format("%02d", (1..28).random())}",
                venue = listOf("Downtown Arena", "Central Hall", "Main Theatre", "Convention Center")[index % 4],
                url = "https://events.tripventures.com/$index",
                imageUrl = fetchUnsplashImage("$eventType concert performance", index),
                city = city,
                priceRange = listOf("$", "$$", "$$$")[(index % 3)],
                available = (index % 5) != 0 // 80% available
            )
        }
    }

    // HELPER: Generate Attractions with better names
    private fun generateAttractions(city: String, category: String, page: Int, limit: Int): List<PlaceWithImage> {
        val attractions = listOf(
            "Museum", "Park", "Monument", "Art Gallery", "Theater", "Central Square",
            "Botanical Garden", "Cathedral", "Historic Castle", "Famous Bridge",
            "Science Center", "Aquarium", "Zoo", "Observatory", "Cultural Center"
        )

        return (0 until limit).map { i ->
            val index = page * limit + i
            val attraction = attractions[index % attractions.size]

            PlaceWithImage(
                id = "attr_${city}_$index",
                name = "$city $attraction",
                description = "Visit the iconic $attraction featuring stunning architecture and rich cultural history",
                category = category,
                country = "International",
                region = city,
                latitude = 48.8566 + (Math.random() - 0.5) * 0.2,
                longitude = 2.3522 + (Math.random() - 0.5) * 0.2,
                imageUrl = fetchUnsplashImage("$city $attraction landmark", index),
                rating = String.format("%.1f", 4.0 + Math.random() * 1.0),
                reviewCount = "${(50..2000).random()}",
                available = true
            )
        }
    }

    // HELPER: Generate Hotels with better variety
    private fun generateHotels(city: String, page: Int, limit: Int): List<PlaceWithImage> {
        val hotelTypes = listOf(
            "Grand Hotel", "Boutique Inn", "Resort & Spa", "City Hotel",
            "Luxury Suite", "Beach Resort", "Mountain Lodge", "Palace Hotel",
            "Historic Hotel", "Modern Hotel"
        )

        return (0 until limit).map { i ->
            val index = page * limit + i
            val hotelType = hotelTypes[index % hotelTypes.size]

            PlaceWithImage(
                id = "hotel_${city}_$index",
                name = "$hotelType $city",
                description = "Experience world-class luxury and comfort in the heart of $city with premium amenities",
                category = "hotel",
                country = "International",
                region = city,
                latitude = 48.8566 + (Math.random() - 0.5) * 0.2,
                longitude = 2.3522 + (Math.random() - 0.5) * 0.2,
                imageUrl = fetchUnsplashImage("luxury hotel $city room interior", index),
                rating = String.format("%.1f", 4.0 + Math.random() * 1.0),
                reviewCount = "${(100..5000).random()}",
                available = (index % 6) != 0 // 83% available
            )
        }
    }

    // HELPER: Generate Trending Trips with more destinations
    private fun generateTrendingTrips(page: Int, limit: Int): List<TripPackage> {
        val destinations = listOf(
            "Paris", "Tokyo", "Bali", "Maldives", "Switzerland", "Iceland",
            "New Zealand", "Thailand", "Greece", "Spain", "Italy", "Norway",
            "Australia", "Dubai", "Morocco", "Egypt", "Peru", "Brazil"
        )

        return (0 until limit).map { i ->
            val index = page * limit + i
            val dest = destinations[index % destinations.size]
            val duration = listOf("3D/2N", "5D/4N", "7D/6N", "10D/9N", "14D/13N")[(index % 5)]
            val spotsLeft = (0..20).random()

            TripPackage(
                id = "trip_${dest}_$index",
                title = "Unforgettable $dest Adventure",
                destination = dest,
                duration = duration,
                price = "$${(500..5000).random()}",
                description = "Discover the wonders of $dest with expert local guides, premium accommodations, and exclusive experiences",
                imageUrl = fetchUnsplashImage("$dest travel vacation destination", index),
                rating = String.format("%.1f", 4.0 + Math.random() * 1.0),
                available = spotsLeft > 0,
                spotsLeft = spotsLeft,
                includes = listOf("Flights", "Hotels", "Meals", "Tour Guide", "Airport Transfer", "Travel Insurance")
            )
        }
    }
}