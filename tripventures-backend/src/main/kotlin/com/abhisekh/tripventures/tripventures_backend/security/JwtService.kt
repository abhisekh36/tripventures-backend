package com.abhisekh.tripventures.tripventures_backend.security

import io.jsonwebtoken.Claims
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatusCode
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.*


@Service
class JwtService(@Value("\${jwt.secret}") private val jwtSecret: String )
{
    private val secretKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(jwtSecret))
    private val accessTokenValidity = 15L*60L*1000L
    val refreshTokenValidity = 30L*24*60*60*1000L


    private fun generateToken(userId:String,type:String,expiry: Long):String{
        val now = Date()
        val expiryDate = Date(now.time + expiry)

        return Jwts.builder()
            .setSubject(userId)
            .claim("type",type)
            .setIssuedAt(now)
            .setExpiration(expiryDate)
            .signWith(secretKey, SignatureAlgorithm.HS256)
            .compact()
    }

    fun generateAccessToken(userId:String): String{
        return generateToken(userId,"access",accessTokenValidity)
    }

    fun generateRefreshToken(userId:String):String{
        return generateToken(userId, "refresh",refreshTokenValidity)
    }


    fun validateAccessToken(token:String):Boolean{
        val claims = parseAllClaims(token)?: return false
        val tokenType = claims["type"] as? String ?: return false
        return tokenType == "access"
    }


    fun validateRefreshToken(token: String):Boolean{
        val claims = parseAllClaims(token)?: return false
        val tokenType = claims["type"] as? String ?: return false
        return tokenType == "refresh"
    }

    fun getUserIdFromToken(token:String): String{
        val claims = parseAllClaims(token)?: throw ResponseStatusException(HttpStatusCode.valueOf(401) ,"Invalid token")
        return claims.subject
    }




    private fun parseAllClaims(token:String): Claims?{
        val rawToken = if (token.startsWith("Bearer ")){
            token.removePrefix("Bearer ")
        }else
            token
        return try {
            Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(rawToken)
                .body
        } catch (e:Exception){
            null
        }

    }

}