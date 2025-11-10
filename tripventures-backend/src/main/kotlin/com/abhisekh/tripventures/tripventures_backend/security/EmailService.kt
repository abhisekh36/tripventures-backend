package com.abhisekh.tripventures.tripventures_backend.security



import com.sendgrid.*
import com.sendgrid.helpers.mail.Mail
import com.sendgrid.helpers.mail.objects.Content
import com.sendgrid.helpers.mail.objects.Email
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service

@Service
class EmailService(
    @Value("\${sendgrid.api.key}") private val apiKey: String,
    @Value("\${sendgrid.from.email}") private val fromEmail: String,
    @Value("\${sendgrid.from.name}") private val fromName: String
) {
    private val sendGrid = SendGrid(apiKey)

    fun sendEmail(to: String, subject: String, content: String) {
        val from = Email(fromEmail, fromName)
        val toEmail = Email(to)
        val mailContent = Content("text/plain", content)
        val mail = Mail(from, subject, toEmail, mailContent)
        val request = Request()
        request.method = Method.POST
        request.endpoint = "mail/send"
        request.body = mail.build()
        sendGrid.api(request)
    }
}
