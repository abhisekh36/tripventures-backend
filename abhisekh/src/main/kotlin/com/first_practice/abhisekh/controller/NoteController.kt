package com.first_practice.abhisekh.controller

import com.first_practice.abhisekh.database.model.Note
import com.first_practice.abhisekh.database.repository.NoteRepository
import org.bson.types.ObjectId
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Instant

@RestController
@RequestMapping("/note")
class NoteController(private val repository: NoteRepository) {


    data class NoteRequest(
        val id: String?,
        val content:String,
        val description: String,
        val color: Long
    )

    data class NoteResponse(
        val id:String,
        val content:String,
        val description:String,
        val color:Long,
        val createdAt: Instant
    )


    @PostMapping
    fun save(@RequestBody request: NoteRequest): NoteResponse {
        val ownerId = SecurityContextHolder.getContext().authentication.principal as String
        val note = repository.save(
            Note(
                id = request.id?.let { ObjectId(it)}?:ObjectId.get(),
                content = request.content,
                description  = request.description,
                color = request.color,
                createdAt = Instant.now(),
                ownerId = ObjectId(ownerId)
            )
        )
        return note.toResponse()

    }


    @GetMapping
    fun findByOwnerId(): List<NoteResponse> {
        val ownerId = SecurityContextHolder.getContext().authentication.principal as String

        return repository.findByOwnerId(ObjectId(ownerId)).map {
            it.toResponse()
        }


    }


    @DeleteMapping(path = ["/{id}"])
    fun deleteByOwnerId(@PathVariable id: String) {

        val note  = repository.findById(ObjectId(id)).orElseThrow{
            IllegalArgumentException("Note not found")
        }
        val ownerId = SecurityContextHolder.getContext().authentication.principal as String

        if(note.ownerId.toHexString() == ownerId){
            repository.deleteById(ObjectId(id))
        }

    }




}



private fun Note.toResponse(): NoteController.NoteResponse{
    return NoteController.NoteResponse(
        id = id.toHexString(),
        content = content,
        description = description,
        color = color,
        createdAt = createdAt
    )

}