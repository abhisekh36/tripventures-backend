package com.first_practice.abhisekh.database.repository

import com.first_practice.abhisekh.database.model.User
import org.bson.types.ObjectId
import org.springframework.data.mongodb.repository.MongoRepository

interface UserRepository: MongoRepository<User, ObjectId > {
    fun findByEmail(email:String):User?
}