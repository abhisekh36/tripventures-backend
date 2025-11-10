package com.abhisekh.tripventures.tripventures_backend.controller

import com.abhisekh.tripventures.tripventures_backend.security.ai.ItineraryService
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Mono

data class ErrorResponse(
    val error: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

@RestController
@RequestMapping("/api/ai")
class ItineraryController(private val itineraryService: ItineraryService) {

    private val logger = LoggerFactory.getLogger(ItineraryController::class.java)

    @GetMapping("/generate")
    fun generateItinerary(
        @RequestParam city: String,
        @RequestParam days: Int,
        @RequestParam(required = false) preferences: String?,
        @RequestParam(required = false) includeCosts: Boolean?,
        @RequestParam(required = false) budget: String?,
        @RequestParam(required = false) currency: String?
    ): Mono<ResponseEntity<Any>> {

        // Validate inputs
        if (city.isBlank()) {
            return Mono.just(
                ResponseEntity.badRequest().body(
                    ErrorResponse("INVALID_INPUT", "City parameter cannot be empty")
                )
            )
        }

        if (days < 1 || days > 30) {
            return Mono.just(
                ResponseEntity.badRequest().body(
                    ErrorResponse("INVALID_INPUT", "Days must be between 1 and 30")
                )
            )
        }

        logger.info("Received request to generate itinerary: city=$city, days=$days, budget=$budget")

        return itineraryService.generateItinerary(city, days, preferences, includeCosts, budget, currency)
            .map { itinerary ->
                logger.info("Itinerary generated successfully with ID: ${itinerary.id}")
                ResponseEntity.ok(itinerary) as ResponseEntity<Any>
            }
            .onErrorResume { e ->
                logger.error("Error generating itinerary: ${e.message}", e)
                Mono.just(
                    ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                        ErrorResponse(
                            "GENERATION_FAILED",
                            e.message ?: "Failed to generate itinerary. Please try again."
                        )
                    ) as ResponseEntity<Any>
                )
            }
    }

    @GetMapping("/health")
    fun health(): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(mapOf("status" to "ok"))
    }
}
