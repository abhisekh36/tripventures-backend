package com.abhisekh.tripventures.tripventures_backend.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class JwtAuthFilter(private val jwtService: JwtService): OncePerRequestFilter() {

    // ADDED: Public endpoints that don't need JWT tokens
    private val publicPaths = listOf(
        "/api/users/register",
        "/api/users/login",
        "/api/users/refresh",
        "/api/users/forgot-password",
        "/api/users/verify-otp",
        "/api/users/reset-password",
        "/api/test/",
        "/test/",
        "/api/explore",
        "/api/itinerary",
        "/api/ai/",
        "/ai/",
        "/error"
    )

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ){
        val requestPath = request.requestURI

        // ADDED: Skip JWT check for public endpoints
        if (publicPaths.any { requestPath.startsWith(it) }) {
            filterChain.doFilter(request, response)
            return
        }

        val authHeader = request.getHeader("Authorization")
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            val token = authHeader.removePrefix("Bearer ").trim()
            try {
                if (jwtService.validateAccessToken(token)) {
                    val userId = jwtService.getUserIdFromToken(token)
                    val auth = UsernamePasswordAuthenticationToken(userId, null, emptyList())
                    SecurityContextHolder.getContext().authentication = auth
                } else {
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired token")
                    return
                }
            } catch (ex: Exception) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired token")
                return
            }
        }
        filterChain.doFilter(request, response)
    }
}