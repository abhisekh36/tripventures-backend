package com.first_practice.abhisekh.security

import com.first_practice.abhisekh.database.model.RefreshToken
import com.first_practice.abhisekh.database.model.User
import com.first_practice.abhisekh.database.repository.RefreshTokenRepository
import com.first_practice.abhisekh.database.repository.UserRepository
import org.bson.types.ObjectId
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Instant

open class AuthService(
    private val hashedPassword: HashedPassword,
    private val jwtService: JwtService,
    private val userRepository: UserRepository,
    private val refreshTokenRepository: RefreshTokenRepository
    )
{
    data class TokenPair(
            val accessToken:String,
            val refreshToken:String
    )

    fun register(email:String,password: String): User{
        return userRepository.save(
            User(email = email, hashedPassword = hashedPassword.encode(password))
        )
    }

    fun login(email:String,password: String): TokenPair{
        val user = userRepository.findByEmail(email)?:throw BadCredentialsException("User Not Found")
        if (!hashedPassword.matches(password,user.hashedPassword)){
            throw BadCredentialsException("Invalid Credentials")
        }
        val newAccessToken = jwtService.generateAccessToken(user.id.toHexString())
        val newRefreshToken = jwtService.generateRefreshToken(user.id.toHexString())
        storeRefreshToken(user.id, newRefreshToken)

        return TokenPair(
            accessToken = newAccessToken,
            refreshToken = newRefreshToken
        )
    }


    @Transactional
    open fun refresh(refreshToken: String):TokenPair{
        if (!jwtService.validateRefreshToken(refreshToken)){
            throw BadCredentialsException("Invalid Refresh Token")
        }
        val user = jwtService.getUserIdFromToken(refreshToken)
        val userId = userRepository.findById(ObjectId(user)).orElseThrow{ BadCredentialsException("User Not Found") }

    }





    private fun storeRefreshToken(userId: ObjectId, rawRefreshToken:String){
        val hashed = hashToken(rawRefreshToken)
        val expiryMs = jwtService.refreshTokenValidityMs
        val expiresAt = Instant.now().plusSeconds(expiryMs)


        refreshTokenRepository.save(
            RefreshToken(
                userId = userId,
                hashedToken = hashed,
                expiresAt = expiresAt
            )
        )
    }



    private fun hashToken(token:String):String{
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(token.encodeToByteArray())
        return java.util.Base64.getEncoder().encodeToString(hashBytes)
    }


}