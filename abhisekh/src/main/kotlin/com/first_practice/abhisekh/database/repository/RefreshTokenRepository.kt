package com.first_practice.abhisekh.database.repository

import com.first_practice.abhisekh.database.model.RefreshToken
import com.first_practice.abhisekh.database.model.User
import org.bson.types.ObjectId
import org.springframework.data.mongodb.repository.MongoRepository

interface RefreshTokenRepository: MongoRepository<RefreshToken, ObjectId> {
    fun findByUserIdAndHashedToken(userId:ObjectId, hashedToken:String):RefreshToken?
    fun deleteByUserIdAndHashedToken(userId:ObjectId, hashedToken: String)
}