package com.first_practice.abhisekh.security

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Component


@Component
class HashedPassword {
    private val bcrypt =  BCryptPasswordEncoder()
    fun encode(raw:String):String = bcrypt.encode(raw)
    fun matches(raw:String,hashed:String): Boolean = bcrypt.matches(raw,hashed)
}