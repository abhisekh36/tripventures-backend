package com.abhisekh.tripventures.tripventures_backend.security

import com.abhisekh.tripventures.tripventures_backend.model.RefreshToken
import com.abhisekh.tripventures.tripventures_backend.model.User
import com.abhisekh.tripventures.tripventures_backend.repository.RefreshTokenRepository
import com.abhisekh.tripventures.tripventures_backend.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64

@Service
class UserService(
    private val userRepository: UserRepository,
    private val hashEncoder: HashEncoder,
    private val jwtService: JwtService,
    private val refreshTokenRepository: RefreshTokenRepository
)
{
    data class TokenPair(
        val accessToken:String,
        val refreshToken: String
    )


    fun register(userName: String, email:String, password:String, confirmPassword: String): User{

        if(password != confirmPassword){
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match")
        }

        if(userRepository.existsByEmail(email)){
            throw IllegalArgumentException("User with email $email already exists")
        }

        val encodePassword = hashEncoder.encode(password)
        val user = User(
            username = userName,
            email = email,
            hashedPassword = encodePassword
        )
        return userRepository.save(user)
    
    }


    fun login(email:String,password:String): TokenPair {
        val user = userRepository.findByEmail(email)?: throw BadCredentialsException("Invalid Credentials")
        if(!hashEncoder.matches(raw = password, hashed = user.hashedPassword)){
            throw BadCredentialsException("Invalid Credentials")
        }
        val newAccessToken = jwtService.generateAccessToken(user.id!!)
        val newRefreshToken = jwtService.generateRefreshToken(user.id!!)

        storeRefreshToken(user.id,newRefreshToken)
        return TokenPair(
            newAccessToken,
            newRefreshToken
        )

    }


    @Transactional
    fun refresh(refreshToken: String): TokenPair {
        if(!jwtService.validateRefreshToken(refreshToken)){
            throw ResponseStatusException(HttpStatus.valueOf(401),"Refresh token is not recognized(maybe it's used or invalid)")

        }
        val userId = jwtService.getUserIdFromToken(refreshToken)
        val user = userRepository.findById(userId).orElseThrow{
            ResponseStatusException(HttpStatus.valueOf(401),"Invalid Refresh token")
        }

        val hashed = hashedToken(refreshToken)
        refreshTokenRepository.findByUserIdAndHashedToken(user.id,hashed)?:throw
                ResponseStatusException(HttpStatus.valueOf(401),"Refresh token not Recognised")
        refreshTokenRepository.deleteByUserIdAndHashedToken(user.id,hashed)


        val newAccessToken  = jwtService.generateAccessToken(userId)
        val newRefreshToken = jwtService.generateRefreshToken(userId)

        storeRefreshToken(user.id,newRefreshToken)

        return TokenPair(
            newAccessToken,
            newRefreshToken
        )
    }





    fun storeRefreshToken(userId: String?, rawRefreshToken: String){
        val hashed = hashedToken(rawRefreshToken)
        val expiryMs = jwtService.refreshTokenValidity
        val expiresAt = Instant.now().plusMillis(expiryMs)

        refreshTokenRepository.save(
            RefreshToken(
                userId = userId,
                expireAt = expiresAt,
                hashedToken = hashed
            )
        )

    }


    private fun hashedToken(token:String):String{
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes  = digest.digest(token.toByteArray())
        return Base64.getEncoder().encodeToString(hashBytes)

    }

}