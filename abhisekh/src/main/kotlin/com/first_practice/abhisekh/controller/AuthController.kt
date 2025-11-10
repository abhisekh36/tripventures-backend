package com.first_practice.abhisekh.controller

import com.first_practice.abhisekh.security.AuthService
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController


@RestController
@RequestMapping("/auth")
class AuthController(private val authService: AuthService) {
    data class AuthRequest(
        val email:String,
        val password:String
    )
    data class RefreshTokenRequest(
        val refreshToken: String
    )


    @PostMapping("/register")
    fun register(@RequestBody body: AuthRequest){
            authService.register(body.email,body.password)
    }


    @PostMapping("/login")
    fun login(@RequestBody body: AuthRequest): AuthService.TokenPair{
        return authService.login(body.email,body.password)
    }



    @PostMapping("/refresh")
    fun refresh(@RequestBody body: RefreshTokenRequest): AuthService.TokenPair{
        return authService.refresh(body.refreshToken)
    }
}