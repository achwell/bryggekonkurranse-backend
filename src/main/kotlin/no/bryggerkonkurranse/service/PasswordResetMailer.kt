package no.bryggerkonkurranse.service

import io.micrometer.core.instrument.MeterRegistry
import no.bryggerkonkurranse.configuration.Messages
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.mail.MailException
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionalEventListener
import org.springframework.web.server.ResponseStatusException
import java.net.URI
import java.util.Locale

internal class PasswordResetEmail(
    val address: String,
    val token: String,
    val locale: Locale,
)

@Component
class PasswordResetMailer(
    private val smtp: ObjectProvider<JavaMailSender>,
    private val messages: Messages,
    private val meterRegistry: MeterRegistry,
    @Value($$"${app.password-reset.from:}") private val fromAddress: String,
    @Value($$"${app.public-url:}") publicUrl: String,
) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val appUrl =
        publicUrl.trim().trimEnd('/').takeIf { value ->
            val uri = runCatching { URI(value) }.getOrNull()
            uri?.host != null && uri.userInfo == null && uri.rawQuery == null && uri.rawFragment == null &&
                (uri.scheme == "https" || (uri.scheme == "http" && uri.host in setOf("localhost", "127.0.0.1")))
        }

    fun requireConfigured() {
        if (appUrl == null || fromAddress.isBlank() || smtp.ifAvailable == null) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)
        }
    }

    @TransactionalEventListener
    internal fun send(event: PasswordResetEmail) {
        val sender = smtp.ifAvailable ?: return
        val url = appUrl ?: return
        val message =
            SimpleMailMessage().apply {
                from = fromAddress
                setTo(event.address)
                subject = messages.text(event.locale, "backendPasswordResetEmailSubject")
                text =
                    messages.text(
                        event.locale,
                        "backendPasswordResetEmailBody",
                        mapOf("url" to "$url/tilbakestill-passord#token=${event.token}"),
                    )
            }
        try {
            sender.send(message)
            meterRegistry.counter("app.email.delivery", "operation", "password_reset", "outcome", "sent").increment()
        } catch (_: MailException) {
            meterRegistry.counter("app.email.delivery", "operation", "password_reset", "outcome", "failed").increment()
            logger.warn("SMTP-kallet for tilbakestilling av passord mislyktes.")
        }
    }
}
