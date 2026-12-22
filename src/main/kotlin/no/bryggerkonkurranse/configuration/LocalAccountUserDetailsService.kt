package no.bryggerkonkurranse.configuration

import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.util.credentialDigest
import no.bryggerkonkurranse.util.normalizeEmail
import org.springframework.security.authentication.DisabledException
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service

@Service
class LocalAccountUserDetailsService(
    private val accounts: LocalAccountRepository,
) : UserDetailsService {
    override fun loadUserByUsername(email: String): UserDetails {
        val normalized = normalizeEmail(email)
        val account = accounts.findByEmail(normalized) ?: throw UsernameNotFoundException("Unknown account")
        val user = account.user
        if (user.locked || (!user.isMaster() && user.organizations.isNotEmpty() && user.organizations.none { !it.organization.locked })) {
            throw DisabledException("Account is locked")
        }
        return SessionUser(
            checkNotNull(user.id),
            normalized,
            account.passwordHash,
            credentialDigest(account.passwordHash),
            user.roleAuthorities(),
        )
    }
}
