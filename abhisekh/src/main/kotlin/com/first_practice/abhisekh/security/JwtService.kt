package com.first_practice.abhisekh.security

import io.jsonwebtoken.Claims
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import java.util.Date
import kotlin.math.exp

class JwtService(@Value("\${jwt.secret}")
        private val jwtSecret: String) {
    private val secretKey = Keys.hmacShaKeyFor(jwtSecret.toByteArray())
    private val accessTokenValidityMs = 15L * 60L * 1000L
    val refreshTokenValidityMs = 30L * 24 * 60 * 60 * 1000L


    private fun generateToken(
        userId: String,
        type: String,
        expiry: Long

    ): String {
        val now = Date()
        val expiryDate = Date(now.time + expiry)
        return Jwts.builder()
            .subject(userId)
            .claim("type", type)
            .issuedAt(now)
            .expiration(expiryDate)
            .signWith(secretKey, Jwts.SIG.HS256)
            .compact()
    }


    fun generateAccessToken(userId: String): String {
        return generateToken(userId, "accessToken", accessTokenValidityMs)
    }


    fun generateRefreshToken(userId: String): String {
        return generateToken(userId, "refreshToken", refreshTokenValidityMs)
    }


    fun validateAccessToken(token: String): Boolean {
        val claims  = parseAllClaims(token)?:return false
        val tokenType  = claims["type"] as? String ?: return false
        return tokenType == "accessToken"
    }

    fun validateRefreshToken(token: String): Boolean{
        val claims = parseAllClaims(token)?:return false
        val tokenType = claims["type"] as? String ?: return false
        return tokenType == "refreshToken"
    }

    fun getUserIdFromToken(token: String): String{
        val claims = parseAllClaims(token)?: throw IllegalArgumentException("Invalid Token")
       return claims.subject
    }




    private fun parseAllClaims(token: String): Claims? {
        val rawToken = if (token.startsWith("Bearer")) {
            token.removePrefix("Bearer")
        } else token
        return try {
            Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(rawToken)
                .payload
        } catch (e:Exception){
            null
        }
    }
}