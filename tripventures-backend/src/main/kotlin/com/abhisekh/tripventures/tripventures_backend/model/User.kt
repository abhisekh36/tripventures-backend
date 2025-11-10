package com.abhisekh.tripventures.tripventures_backend.model


import org.apache.logging.log4j.util.StringMap
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document

@Document(collection = "users")
data class User(
    @Id
    val id: String? = null,
    val username: String,
    val email: String,
    var hashedPassword: String,   // stored encrypted (BCrypt)
    val roles: List<String> = listOf("USER"), //who can access, it's set default as USER (in future we can add admin)
    val createdAt: Long = System.currentTimeMillis() //when account is created, useful for analytics
)
