package com.first_practice.abhisekh.database.model

import org.bson.types.ObjectId
import org.springframework.data.annotation.Id
import java.time.Instant

data class Note(
    @Id val id: ObjectId = ObjectId.get(),
    val content:String,
    val description:String,
    val color: Long,
    val createdAt: Instant = Instant.now(),
    val ownerId:ObjectId = ObjectId.get()
)
