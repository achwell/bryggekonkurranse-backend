package no.bryggerkonkurranse.service

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import no.bryggerkonkurranse.configuration.LocaleConfiguration
import no.bryggerkonkurranse.configuration.Messages
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.support.DefaultListableBeanFactory
import org.springframework.context.i18n.LocaleContextHolder
import org.springframework.http.HttpStatus
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.JavaMailSenderImpl
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockMultipartFile
import org.springframework.web.server.ResponseStatusException
import java.util.Locale

class PasswordResetLanguageTest {
    @Test
    fun `reset mailer rejects incomplete delivery configuration`() {
        val mailer =
            PasswordResetMailer(
                DefaultListableBeanFactory().getBeanProvider(JavaMailSender::class.java),
                Messages(),
                SimpleMeterRegistry(),
                "sender@example.test",
                "https://example.test",
            )

        val exception = assertThrows(ResponseStatusException::class.java) { mailer.requireConfigured() }

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.statusCode)
    }

    @Test
    fun `reset mail uses the language captured when the request was made`() {
        val sent = mutableListOf<SimpleMailMessage>()
        val smtp =
            object : JavaMailSenderImpl() {
                override fun send(message: SimpleMailMessage) {
                    sent.add(message)
                }
            }
        val beans = DefaultListableBeanFactory().apply { registerSingleton("smtp", smtp) }
        val registry = SimpleMeterRegistry()
        val mailer =
            PasswordResetMailer(
                beans.getBeanProvider(JavaMailSender::class.java),
                Messages(),
                registry,
                "sender@example.test",
                "https://example.test",
            )
        mailer.send(PasswordResetEmail("user@example.test", "abc", Locale.ENGLISH))
        mailer.send(PasswordResetEmail("user@example.test", "def", Locale.forLanguageTag("nb")))
        assertEquals("Reset your password", sent[0].subject)
        assertEquals("Tilbakestill passordet ditt", sent[1].subject)
        assertEquals(
            2.0,
            registry
                .get("app.email.delivery")
                .tag("operation", "password_reset")
                .tag("outcome", "sent")
                .counter()
                .count(),
        )
        assertTrue(sent[0].text!!.contains("https://example.test/tilbakestill-passord#token=abc"))
        assertTrue(sent[1].text!!.contains("https://example.test/tilbakestill-passord#token=def"))
    }

    @Test
    fun `reset mail failure increments low cardinality delivery metric`() {
        val smtp =
            object : JavaMailSenderImpl() {
                override fun send(message: SimpleMailMessage): Unit = throw org.springframework.mail.MailSendException("SMTP unavailable")
            }
        val beans = DefaultListableBeanFactory().apply { registerSingleton("smtp", smtp) }
        val registry = SimpleMeterRegistry()
        val mailer =
            PasswordResetMailer(
                beans.getBeanProvider(JavaMailSender::class.java),
                Messages(),
                registry,
                "sender@example.test",
                "https://example.test",
            )

        mailer.send(PasswordResetEmail("private@example.test", "abc", Locale.ENGLISH))

        assertEquals(
            1.0,
            registry
                .get("app.email.delivery")
                .tag("operation", "password_reset")
                .tag("outcome", "failed")
                .counter()
                .count(),
        )
        assertEquals(
            0,
            registry.meters
                .single()
                .id.tags
                .count { it.value.contains("private@example.test") },
        )
    }

    @Test
    fun `locale resolver uses requested supported language and defaults to Norwegian`() {
        val resolver = LocaleConfiguration().localeResolver()
        val request = MockHttpServletRequest()
        assertEquals("nb", resolver.resolveLocale(request).language)
        request.addHeader("Accept-Language", "en-GB,en;q=0.9")
        assertEquals("en", resolver.resolveLocale(request).language)
    }

    @Test
    fun `backend errors follow request language and interpolate user fields`() {
        try {
            LocaleContextHolder.setLocale(Locale.ENGLISH)
            val error =
                assertThrows(ResponseStatusException::class.java) {
                    normalizeProfilePicture(MockMultipartFile("picture", ByteArray(0)))
                }
            assertEquals("Invalid image file", error.reason)
            assertEquals(
                "Complete “My field”.",
                no.bryggerkonkurranse.configuration.backendText("backendEntryFieldRequired", "field" to "My field"),
            )
            LocaleContextHolder.setLocale(Locale.forLanguageTag("nb"))
            val norwegian =
                assertThrows(ResponseStatusException::class.java) {
                    normalizeProfilePicture(MockMultipartFile("picture", ByteArray(0)))
                }
            assertEquals("Ugyldig bildefil", norwegian.reason)
        } finally {
            LocaleContextHolder.resetLocaleContext()
        }
    }
}
