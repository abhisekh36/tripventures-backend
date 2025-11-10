package com.abhisekh.tripventures.tripventures_backend.controller

import com.abhisekh.tripventures.tripventures_backend.security.PasswordResetService
import com.abhisekh.tripventures.tripventures_backend.security.UserService
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/users")
class UserController(
    private val userService: UserService,
    private val passwordResetService: PasswordResetService
) {
    data class RegisterRequest(
        @field:NotBlank(message = "Username Required")
        val username: String,
        @field:Email(message = "Invalid Email Format")
        val email: String,
        @field:Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{9,}\$", message = "Password must be at least 9 characters long and contain at least one digit, uppercase and lowercase character.")
        val password: String,
        @field:NotBlank(message = "Please confirm your password")
        val confirmPassword: String
    )

    data class RefreshRequest(
        val refreshToken: String
    )

    data class LoginRequest(
        @field:Email(message = "Invalid Email Format")
        @field:NotBlank(message = "Email is Required")
        val email: String,
        @field:NotBlank(message = "Password is Required")
        val password: String
    )

    // Step 1: Only email field
    data class ForgotPasswordRequest(
        @field:Email(message = "Invalid Email Format")
        @field:NotBlank(message = "Email is Required")
        val email: String
    )

    // Step 2: Only OTP field (frontend keeps the email in state)
    data class VerifyOtpRequest(
        @field:NotBlank(message = "OTP is Required")
        val otp: String
    )

    // Step 3: Only password fields (frontend keeps the email in state)
    data class ResetPasswordRequest(
        @field:Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{9,}\$", message = "Password must be at least 9 characters long and contain at least one digit, uppercase and lowercase character.")
        val newPassword: String,
        @field:NotBlank(message = "Please confirm your password")
        val confirmPassword: String
    )

    @PostMapping("/register")
    fun registerUser(@Valid @RequestBody req: RegisterRequest): ResponseEntity<Any> {
        return try {
            val tokenPair = userService.register(req.username, req.email, req.password, req.confirmPassword)
            ResponseEntity.ok(tokenPair)
        } catch (ex: Exception) {
            ResponseEntity.status(HttpStatus.BAD_REQUEST).body(mapOf("error" to ex.message))
        }
    }

    @PostMapping("/login")
    fun loginUser(@Valid @RequestBody req: LoginRequest): ResponseEntity<Any> {
        return try {
            val tokenPair = userService.login(req.email, req.password)
            ResponseEntity.ok(tokenPair)
        } catch (ex: Exception) {
            ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(mapOf("error" to ex.message))
        }
    }

    @PostMapping("/refresh")
    fun refreshUser(@Valid @RequestBody req: RefreshRequest): ResponseEntity<Any> {
        return try {
            val tokenPair = userService.refresh(req.refreshToken)
            ResponseEntity.ok(tokenPair)
        } catch (ex: Exception) {
            ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(mapOf("error" to ex.message))
        }
    }

    // Step 1: Only EMAIL field on frontend
    @PostMapping("/forgot-password")
    fun forgotPassword(@Valid @RequestBody req: ForgotPasswordRequest): ResponseEntity<Any> {
        return try {
            passwordResetService.requestPasswordReset(req.email)
            ResponseEntity.ok(mapOf("message" to "OTP sent to your email"))
        } catch (ex: Exception) {
            ResponseEntity.status(HttpStatus.BAD_REQUEST).body(mapOf("error" to ex.message))
        }
    }

    // Step 2: Only OTP field on frontend (frontend sends email + otp)
    @PostMapping("/verify-otp")
    fun verifyOtp(@RequestBody payload: Map<String, String>): ResponseEntity<Any> {
        val email = payload["email"]
        val otp = payload["otp"]

        if (email.isNullOrBlank()) return ResponseEntity.badRequest().body(mapOf("error" to "Email is required"))
        if (otp.isNullOrBlank()) return ResponseEntity.badRequest().body(mapOf("error" to "OTP is required"))

        return try {
            passwordResetService.verifyOTP(email, otp)
            ResponseEntity.ok(mapOf("message" to "OTP verified successfully"))
        } catch (ex: Exception) {
            ResponseEntity.status(HttpStatus.BAD_REQUEST).body(mapOf("error" to ex.message))
        }
    }

    // Step 3: Only PASSWORD fields on frontend (frontend sends email + passwords)
    @PostMapping("/reset-password")
    fun resetPassword(@RequestBody payload: Map<String, String>): ResponseEntity<Any> {
        val email = payload["email"]
        val newPassword = payload["newPassword"]
        val confirmPassword = payload["confirmPassword"]

        if (email.isNullOrBlank()) return ResponseEntity.badRequest().body(mapOf("error" to "Email is required"))
        if (newPassword.isNullOrBlank()) return ResponseEntity.badRequest().body(mapOf("error" to "New password is required"))
        if (confirmPassword.isNullOrBlank()) return ResponseEntity.badRequest().body(mapOf("error" to "Confirm password is required"))

        return try {
            passwordResetService.resetPassword(email, newPassword, confirmPassword)
            ResponseEntity.ok(mapOf("message" to "Password reset successful"))
        } catch (ex: Exception) {
            ResponseEntity.status(HttpStatus.BAD_REQUEST).body(mapOf("error" to ex.message))
        }
    }
}