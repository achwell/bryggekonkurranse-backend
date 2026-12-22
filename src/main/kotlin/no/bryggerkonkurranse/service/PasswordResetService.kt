package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.PasswordResetConfirmation
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.UserRepository
import no.bryggerkonkurranse.util.credentialDigest
import no.bryggerkonkurranse.util.normalizeEmail
import org.springframework.context.ApplicationEventPublisher
import org.springframework.http.HttpStatus
import org.springframework.scheduling.annotation.Async
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Locale

private val resetLifetime = Duration.ofMinutes(30)
private val requestCooldown = Duration.ofMinutes(2)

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
