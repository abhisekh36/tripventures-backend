package com.abhisekh.tripventures.tripventures_backend.model

import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant

@Document("refreshToken")
data class RefreshToken(
    val userId: String?,
    @Indexed(expireAfter = "0s")
    val expireAt: Instant,
    val hashedToken: String,
    val createdAt: Instant = Instant.now()
)


