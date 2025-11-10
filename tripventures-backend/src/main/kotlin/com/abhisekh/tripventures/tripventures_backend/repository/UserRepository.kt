package com.abhisekh.tripventures.tripventures_backend.repository

import com.abhisekh.tripventures.tripventures_backend.model.User
import org.springframework.data.mongodb.repository.MongoRepository
import java.util.Optional

interface UserRepository: MongoRepository<User, String> {
    fun findByEmail(email:String): User?
    fun existsByEmail(email:String):Boolean
}