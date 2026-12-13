package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.PasswordResetConfirmation
import no.bryggerkonkurranse.model.normalizeEmail
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.mail.MailException
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.scheduling.annotation.Async
import org.springframework.scheduling.annotation.EnableAsync
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.event.TransactionalEventListener
import org.springframework.web.server.ResponseStatusException
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.HexFormat
import java.util.Locale
import java.util.concurrent.ThreadPoolExecutor

internal fun credentialDigest(value: String): String =
    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)))

private val resetLifetime = Duration.ofMinutes(30)
private val requestCooldown = Duration.ofMinutes(2)

@Configuration
@EnableAsync
class PasswordResetExecutorConfiguration {
    @Bean
    fun passwordResetExecutor() =
        ThreadPoolTaskExecutor().apply {
            corePoolSize = 2
            maxPoolSize = 2
            queueCapacity = 100
            setThreadNamePrefix("password-reset-")
            setRejectedExecutionHandler(ThreadPoolExecutor.DiscardPolicy())
        }
}

@Service
class PasswordResetService(
    private val accounts: LocalAccountRepository,
    private val users: UserRepository,
    private val passwords: PasswordEncoder,
    private val events: ApplicationEventPublisher,
) {
    private val random = SecureRandom()

    @Async("passwordResetExecutor")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun request(
        address: String,
        locale: Locale,
    ) {
        val email = normalizeEmail(address)
        val userId = accounts.findUserIdByEmail(email) ?: return
        val user = users.lockById(userId) ?: return
        if (user.profile?.email != email) return
        val account = accounts.findByUserId(userId) ?: return
        val now = Instant.now()
        if (account.resetRequestedAt?.plus(requestCooldown)?.isAfter(now) == true) return

        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
        account.resetTokenHash = credentialDigest(token)
        account.resetRequestedAt = now
        account.resetEmail = email
        events.publishEvent(PasswordResetEmail(address = email, token = token, locale = locale))
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun confirm(body: PasswordResetConfirmation) {
        val hash = credentialDigest(body.token)
        val userId = accounts.findUserIdByResetTokenHash(hash) ?: throw invalidToken()
        val user = users.lockById(userId) ?: throw invalidToken()
        val account = accounts.findByUserId(userId) ?: throw invalidToken()
        if (account.resetTokenHash != hash || account.resetEmail != user.profile?.email ||
            account.resetRequestedAt?.plus(resetLifetime)?.isAfter(Instant.now()) != true
        ) {
            throw invalidToken()
        }

        account.passwordHash = checkNotNull(passwords.encode(body.password))
        account.clearPasswordReset()
    }

    private fun invalidToken() = ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidResetLink"))
}

internal class PasswordResetEmail(
    val address: String,
    val token: String,
    val locale: Locale,
)

@Component
class PasswordResetMailer(
    private val smtp: ObjectProvider<JavaMailSender>,
    private val messages: Messages,
    @Value($$"${app.password-reset.from:}") private val from: String,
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
        if (appUrl == null || from.isBlank() || smtp.ifAvailable == null) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)
        }
    }

    @TransactionalEventListener
    internal fun send(event: PasswordResetEmail) {
        val sender = smtp.ifAvailable ?: return
        val url = appUrl ?: return
        val message =
            SimpleMailMessage().apply {
                from = from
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
        } catch (_: MailException) {
            logger.warn("SMTP-kallet for tilbakestilling av passord mislyktes.")
        }
    }
}
