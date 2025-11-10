package com.abhisekh.tripventures.tripventures_backend.repository

import com.abhisekh.tripventures.tripventures_backend.model.RefreshToken
import org.springframework.data.mongodb.repository.MongoRepository

interface RefreshTokenRepository: MongoRepository<RefreshToken, String > {
    fun findByUserIdAndHashedToken(userId: String?, hashedToken: String):RefreshToken?
    fun deleteByUserIdAndHashedToken(userId: String?, hashedToken: String)
}