package com.abhisekh.tripventures.tripventures_backend.security

import com.abhisekh.tripventures.tripventures_backend.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

@Service
class PasswordResetService(
    private val userRepository: UserRepository,
    private val emailService: EmailService,
    private val hashEncoder: HashEncoder
) {
    data class OTPDetails(
        val code: String,
        val expiry: Instant,
        val lastSent: Instant,
        val isVerified: Boolean = false
    )

    private val otpStorage = ConcurrentHashMap<String, OTPDetails>()
    private val otpValiditySeconds = 600L // OTP expires in 10 minutes
    private val resendTimeoutSeconds = 60L // Must wait 60 seconds before resending

    // Step 1: Request password reset (email entry page)
    fun requestPasswordReset(email: String) {
        val user = userRepository.findByEmail(email)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "No user found with email $email")

        val now = Instant.now()
        val existingOtp = otpStorage[email]

        // Check if resend timeout has passed
        if (existingOtp != null && !existingOtp.isVerified && now.isBefore(existingOtp.lastSent.plusSeconds(resendTimeoutSeconds))) {
            val secondsLeft = existingOtp.lastSent.plusSeconds(resendTimeoutSeconds).epochSecond - now.epochSecond
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Please wait $secondsLeft seconds before resending OTP")
        }

        val otp = generateOTP()
        val expiry = now.plusSeconds(otpValiditySeconds)
        otpStorage[email] = OTPDetails(otp, expiry, now, isVerified = false)

        val message = """
            Hi ${user.username},
            
            You requested to reset your TripVentures password.
            Your verification code is: $otp
            
            This code will expire in 10 minutes.
            
            TripVentures Team
        """.trimIndent()


        emailService.sendEmail(user.email, "TripVentures Password Reset", message)
    }

    // Step 2: Verify OTP (OTP verification page)
    fun verifyOTP(email: String, code: String) {
        val otpDetails = otpStorage[email]
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "No OTP request found for this email. Please request a new OTP.")

        if (Instant.now().isAfter(otpDetails.expiry)) {
            otpStorage.remove(email)
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP expired. Please request a new OTP.")
        }

        if (otpDetails.code != code) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid OTP")
        }

        // Mark OTP as verified without removing it (needed for password reset)
        otpStorage[email] = otpDetails.copy(isVerified = true)
    }

    // Step 3: Reset password (new password page)
    fun resetPassword(email: String, newPassword: String, confirmPassword: String) {
        if (newPassword != confirmPassword) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match")
        }

        val otpDetails = otpStorage[email]
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP verification required. Please verify OTP first.")

        if (!otpDetails.isVerified) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP not verified. Please verify OTP first.")
        }

        if (Instant.now().isAfter(otpDetails.expiry)) {
            otpStorage.remove(email)
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP expired. Please restart the password reset process.")
        }

        val user = userRepository.findByEmail(email)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "User not found")

        user.hashedPassword = hashEncoder.encode(newPassword)
        userRepository.save(user)

        // Remove OTP from storage after successful password reset
        otpStorage.remove(email)
    }

    private fun generateOTP(): String = (100000..999999).random().toString()
}