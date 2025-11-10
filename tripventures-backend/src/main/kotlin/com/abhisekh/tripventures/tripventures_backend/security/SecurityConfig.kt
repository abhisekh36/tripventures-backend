package com.abhisekh.tripventures.tripventures_backend.security

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.HttpStatusEntryPoint
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter


@Configuration
class SecurityConfig {

    @Bean
    fun filterChain(httpSecurity: HttpSecurity, jwtAuthFilter: JwtAuthFilter): SecurityFilterChain {
        return httpSecurity
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->
                auth
                    .requestMatchers(
                        "/api/geodb/**",
                        "/api/events/**",
                        "/api/geoapify/**",
                        "/api/explore/**",
                        "/api/hotels/**",
                        "/api/search/**",
                        "/api/users/register",
                        "/api/users/login",
                        "/api/users/refresh",
                        "/api/users/forgot-password",
                        "/api/users/verify-otp",
                        "/api/users/reset-password",
                        "/api/test/**",
                        "/test/**",
                        "/api/explore",
                        "/api/itinerary",   // keep if you also expose this path
                        "/api/ai/generate",  // ADDED: Explicit matcher for generate endpoint
                        "/api/ai/health",
                        "/ai/**",           // legacy /ai root
                        "/api/ai/**",       // <-- important: matches your controller (/api/ai/generate)
                        "/error"
                    )
                    .permitAll()
                    .anyRequest()
                    .authenticated()
            }
            .exceptionHandling { it.authenticationEntryPoint(HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)) }
            // jwtAuthFilter stays but must be tolerant (see next snippet)
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter::class.java)
            .build()
    }
}
