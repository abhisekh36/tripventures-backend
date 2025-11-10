package com.abhisekh.tripventures.tripventures_backend.security.ai

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.reactive.function.client.WebClientResponseException
import reactor.core.publisher.Mono
import java.time.Duration
import java.util.UUID
import org.slf4j.LoggerFactory

// DTOs for type safety
data class ItineraryResponse(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val location: String,
    val budget: String,
    val currency: String,
    val days: List<DayPlan>,
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "generated"
)

data class DayPlan(
    val day: Int,
    val theme: String,
    val activities: List<Activity>
)

data class Activity(
    val id: String = UUID.randomUUID().toString(),
    val time: String,
    val title: String,
    val description: String,
    val cost: String = "",
    val image_url: String = "",
    val image_search_keyword: String = ""
)

@Service
class ItineraryService(
    @Value("\${openrouter.api.key}") private val openRouterApiKey: String,
    @Value("\${unsplash.api.key}") private val unsplashAccessKey: String
) {

    private val logger = LoggerFactory.getLogger(ItineraryService::class.java)
    private val mapper = jacksonObjectMapper()

    private val openRouterClient = WebClient.builder()
        .baseUrl("https://openrouter.ai/api/v1/chat/completions")
        .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
        .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer $openRouterApiKey")
        .build()

    private val unsplashClient = WebClient.builder()
        .baseUrl("https://api.unsplash.com")
        .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
        .build()

    fun generateItinerary(
        city: String,
        days: Int,
        preferences: String?,
        includeCosts: Boolean?,
        budget: String?,
        currency: String?
    ): Mono<ItineraryResponse> {

        val prefsText = preferences?.takeIf { it.isNotBlank() } ?: "general sightseeing"
        val budgetText = budget ?: "medium"
        val currencyText = currency ?: "USD"
        val includeCostsText = if (includeCosts == true) "Include approximate costs in $currencyText for each activity." else ""

        // Simplified prompt - reasoning models don't need as much structure guidance
        val prompt = """
            Create a $days-day travel itinerary for $city focused on: $prefsText.
            Budget level: $budgetText. $includeCostsText
            
            Return ONLY valid JSON with this structure:
            {
              "title": "X-Day Adventure in $city",
              "location": "$city",
              "budget": "$budgetText",
              "currency": "$currencyText",
              "days": [
                {
                  "day": 1,
                  "theme": "Day theme",
                  "activities": [
                    {
                      "time": "Morning/Afternoon/Evening",
                      "title": "Activity name",
                      "description": "Brief description (2-3 sentences)",
                      "cost": "100-200 $currencyText",
                      "image_search_keyword": "search term for image"
                    }
                  ]
                }
              ]
            }
            
            Rules:
            - Return ONLY the JSON, no other text
            - At least 3 activities per day (morning, afternoon, evening)
            - Keep descriptions concise
            - No trailing commas
        """.trimIndent()

        logger.info("Generating itinerary for $city, $days days, preferences: $prefsText")

        // CHANGED: Using Google Gemini Flash - best free model for structured JSON output
        val requestBody = mapOf(
            "model" to "meta-llama/llama-3.3-8b-instruct:free", // Fast, reliable, excellent at JSON
            "messages" to listOf(
                mapOf("role" to "user", "content" to prompt)
            ),
            "temperature" to 0.7,
            "max_tokens" to 4000
        )

        return openRouterClient.post()
            .bodyValue(requestBody)
            .retrieve()
            .bodyToMono(String::class.java)
            .timeout(Duration.ofSeconds(90))
            .doOnNext { rawResponse ->
                logger.debug("=== RAW OPENROUTER RESPONSE ===")
                logger.debug(rawResponse.take(500)) // Log first 500 chars
                logger.debug("=== END RAW RESPONSE ===")
            }
            .flatMap { rawResponse ->
                try {
                    val response = mapper.readValue(rawResponse, Map::class.java)

                    // Check for error in response
                    if (response.containsKey("error")) {
                        val error = response["error"] as? Map<*, *>
                        val errorMessage = error?.get("message") as? String ?: "Unknown OpenRouter error"
                        logger.error("OpenRouter API error: $errorMessage")
                        return@flatMap Mono.error<ItineraryResponse>(
                            Exception("OpenRouter API error: $errorMessage")
                        )
                    }

                    // CHANGED: Handle both content and reasoning fields
                    val content = extractContentOrReasoning(response)
                    if (content.isNullOrBlank()) {
                        logger.error("No content in OpenRouter response. Keys: ${response.keys}")
                        return@flatMap Mono.error<ItineraryResponse>(
                            Exception("Empty response from AI")
                        )
                    }

                    logger.debug("Extracted AI content length: ${content.length}")

                    // Clean and parse JSON
                    val cleaned = cleanAiOutput(content)
                    logger.debug("Cleaned content (first 300 chars): ${cleaned.take(300)}")

                    val parsed = parseJsonToItinerary(cleaned)

                    if (parsed == null) {
                        logger.error("Failed to parse JSON")
                        return@flatMap Mono.error<ItineraryResponse>(
                            Exception("Invalid JSON from AI: Could not parse response")
                        )
                    }

                    logger.info("Successfully parsed itinerary with ${parsed.days.size} days")

                    // Fetch images in parallel
                    attachImagesInParallel(parsed)
                } catch (e: Exception) {
                    logger.error("Error processing OpenRouter response: ${e.message}", e)
                    Mono.error<ItineraryResponse>(e)
                }
            }
            .onErrorResume(WebClientResponseException::class.java) { e ->
                logger.error("WebClient error - Status: ${e.statusCode}, Body: ${e.responseBodyAsString}")
                Mono.error(Exception("OpenRouter API request failed: ${e.statusCode}"))
            }
            .onErrorResume { e ->
                logger.error("Itinerary generation failed: ${e.message}", e)
                Mono.error(e)
            }
    }

    // CHANGED: New method to handle both content and reasoning fields
    private fun extractContentOrReasoning(response: Map<*, *>): String? {
        return try {
            val choices = response["choices"] as? List<*>
            val first = choices?.firstOrNull() as? Map<*, *>
            val message = first?.get("message") as? Map<*, *>

            // Try content first, then reasoning (for reasoning models), then refusal
            val content = message?.get("content") as? String
            if (!content.isNullOrBlank()) {
                return content
            }

            // For reasoning models like deepseek-r1
            val reasoning = message?.get("reasoning") as? String
            if (!reasoning.isNullOrBlank()) {
                logger.info("Using reasoning field from response")
                return reasoning
            }

            null
        } catch (e: Exception) {
            logger.error("Failed to extract content/reasoning: ${e.message}")
            null
        }
    }

    private fun cleanAiOutput(raw: String): String {
        var s = raw.trim()

        // Remove markdown code fences
        s = s.replace(Regex("```(json)?"), "")
        s = s.replace("`", "")

        // Remove common prefixes
        s = s.replace(Regex("^(JSON:|Here's the JSON:|Here is the itinerary:?)\\s*", RegexOption.IGNORE_CASE), "")

        // Find first { and last }
        val firstBrace = s.indexOf('{')
        val lastBrace = s.lastIndexOf('}')

        if (firstBrace >= 0 && lastBrace > firstBrace) {
            s = s.substring(firstBrace, lastBrace + 1)
        }

        s = s.trim()

        // Balance braces/brackets
        val openCurly = s.count { it == '{' }
        val closeCurly = s.count { it == '}' }
        val openSquare = s.count { it == '[' }
        val closeSquare = s.count { it == ']' }

        if (closeCurly < openCurly) s += "}".repeat(openCurly - closeCurly)
        if (closeSquare < openSquare) s += "]".repeat(openSquare - closeSquare)

        return s.trim()
    }

    private fun parseJsonToItinerary(text: String): ItineraryResponse? {
        return try {
            val map = mapper.readValue(text, Map::class.java)

            val title = (map["title"] as? String) ?: "Untitled Itinerary"
            val location = (map["location"] as? String) ?: "Unknown"
            val budget = (map["budget"] as? String) ?: "medium"
            val currency = (map["currency"] as? String) ?: "USD"

            val daysData = (map["days"] as? List<*>) ?: emptyList<Any>()
            val dayPlans = daysData.mapNotNull { dayAny ->
                parseDayPlan(dayAny)
            }

            if (dayPlans.isEmpty()) {
                logger.error("No valid days parsed from JSON")
                return null
            }

            ItineraryResponse(
                title = title,
                location = location,
                budget = budget,
                currency = currency,
                days = dayPlans
            )
        } catch (e: Exception) {
            logger.error("JSON parsing error: ${e.message}", e)
            null
        }
    }

    private fun parseDayPlan(dayAny: Any?): DayPlan? {
        return try {
            val dayMap = dayAny as? Map<*, *> ?: return null
            val dayNum = (dayMap["day"] as? Number)?.toInt() ?: 1
            val theme = (dayMap["theme"] as? String) ?: "Day $dayNum"

            val activitiesData = (dayMap["activities"] as? List<*>) ?: emptyList<Any>()
            val activities = activitiesData.mapNotNull { actAny ->
                parseActivity(actAny)
            }

            if (activities.isEmpty()) {
                logger.warn("No activities parsed for day $dayNum")
                return null
            }

            DayPlan(day = dayNum, theme = theme, activities = activities)
        } catch (e: Exception) {
            logger.error("Day plan parsing error: ${e.message}")
            null
        }
    }

    private fun parseActivity(actAny: Any?): Activity? {
        return try {
            val actMap = actAny as? Map<*, *> ?: return null
            Activity(
                time = (actMap["time"] as? String) ?: "TBD",
                title = (actMap["title"] as? String) ?: "Activity",
                description = (actMap["description"] as? String) ?: "",
                cost = (actMap["cost"] as? String) ?: "",
                image_search_keyword = (actMap["image_search_keyword"] as? String) ?: ""
            )
        } catch (e: Exception) {
            logger.error("Activity parsing error: ${e.message}")
            null
        }
    }

    private fun attachImagesInParallel(itinerary: ItineraryResponse): Mono<ItineraryResponse> {
        val allActivities = itinerary.days.flatMapIndexed { dayIdx, day ->
            day.activities.mapIndexed { actIdx, activity ->
                Triple(dayIdx, actIdx, activity)
            }
        }

        if (allActivities.isEmpty()) {
            return Mono.just(itinerary)
        }

        logger.info("Fetching images for ${allActivities.size} activities")

        val imageFetches = allActivities.map { (dayIdx, actIdx, activity) ->
            fetchActivityImage(activity).map { imageUrl ->
                Triple(dayIdx, actIdx, activity.copy(image_url = imageUrl))
            }
        }

        return if (imageFetches.isEmpty()) {
            Mono.just(itinerary)
        } else {
            reactor.core.publisher.Flux.merge(imageFetches)
                .collectList()
                .map { updatedActivities ->
                    val newDays = itinerary.days.toMutableList()

                    updatedActivities.forEach { (dayIdx, actIdx, updatedActivity) ->
                        val day = newDays.getOrNull(dayIdx) ?: return@forEach
                        val activities = day.activities.toMutableList()
                        if (actIdx < activities.size) {
                            activities[actIdx] = updatedActivity
                            newDays[dayIdx] = day.copy(activities = activities)
                        }
                    }

                    itinerary.copy(days = newDays)
                }
                .doOnSuccess { logger.info("Itinerary generation complete with images") }
                .doOnError { e -> logger.warn("Some images failed to fetch: ${e.message}") }
                .onErrorReturn(itinerary)
        }
    }

    private fun fetchActivityImage(activity: Activity): Mono<String> {
        val keyword = activity.image_search_keyword.takeIf { it.isNotBlank() } ?: activity.title

        return unsplashClient.get()
            .uri { b ->
                b.path("/search/photos")
                    .queryParam("query", keyword)
                    .queryParam("per_page", 1)
                    .queryParam("client_id", unsplashAccessKey)
                    .build()
            }
            .retrieve()
            .bodyToMono(Map::class.java)
            .timeout(Duration.ofSeconds(10))
            .map { response ->
                val results = (response["results"] as? List<*>) ?: emptyList<Any>()
                val first = results.firstOrNull() as? Map<*, *>
                val urls = first?.get("urls") as? Map<*, *>
                (urls?.get("regular") as? String) ?: (urls?.get("small") as? String) ?: ""
            }
            .doOnError { e -> logger.warn("Failed to fetch image for '$keyword': ${e.message}") }
            .onErrorReturn("")
    }
}