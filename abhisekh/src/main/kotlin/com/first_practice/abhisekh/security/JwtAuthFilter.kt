package com.first_practice.abhisekh.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.web.filter.OncePerRequestFilter

class JwtAuthFilter(private val jwtService: JwtService): OncePerRequestFilter() {
    override fun doFilterInternal(
        request:HttpServletRequest,
        response:HttpServletResponse,
        filterChain: FilterChain
    )
    {
        val autHeader = request.getHeader("Authorization")
        if(autHeader!=null && autHeader.startsWith("Bearer ")){
            if(jwtService.validateAccessToken(autHeader)){
                val userId = jwtService.getUserIdFromToken(autHeader)
                val auth = UsernamePasswordAuthenticationToken(userId,null)
                    SecurityContextHolder.getContext().authentication = auth
            }
        }
        filterChain.doFilter(request, response)


    }
}