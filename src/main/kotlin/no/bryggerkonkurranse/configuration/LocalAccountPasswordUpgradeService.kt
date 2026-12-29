package no.bryggerkonkurranse.configuration

import io.micrometer.core.instrument.MeterRegistry
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.util.credentialDigest
import org.springframework.security.authentication.CredentialsExpiredException
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsPasswordService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class LocalAccountPasswordUpgradeService(
    private val accounts: LocalAccountRepository,
    private val meterRegistry: MeterRegistry,
) : UserDetailsPasswordService {
    @Transactional
    override fun updatePassword(
        user: UserDetails,
        newPassword: String?,
    ): UserDetails {
        val sessionUser = user as? SessionUser ?: throw CredentialsExpiredException("Sign in again")
        val upgradedPassword = newPassword ?: throw CredentialsExpiredException("Sign in again")
        val account = accounts.lockByUserId(sessionUser.userId) ?: throw CredentialsExpiredException("Sign in again")
        if (account.passwordHash != sessionUser.password) throw CredentialsExpiredException("Sign in again")

        account.passwordHash = upgradedPassword
        sessionUser.credentialStamp = credentialDigest(upgradedPassword)
        meterRegistry.counter("app.security.password_hash.upgrades", "to", "pbkdf2_v5_8").increment()
        return sessionUser
    }
}
