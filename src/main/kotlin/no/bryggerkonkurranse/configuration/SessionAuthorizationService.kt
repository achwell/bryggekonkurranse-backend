package no.bryggerkonkurranse.configuration

import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.util.credentialDigest
import org.springframework.security.authentication.CredentialsExpiredException
import org.springframework.security.authorization.AuthorizationDecision
import org.springframework.security.core.Authentication
import org.springframework.security.core.userdetails.User as SecurityUser
import org.springframework.stereotype.Service

@Service
class SessionAuthorizationService(
    private val accounts: LocalAccountRepository,
) {
    fun authorize(
        authentication: Authentication,
        requiredRole: OrganizationRole? = null,
        masterOnly: Boolean = false,
    ): AuthorizationDecision {
        val principal = authentication.principal
        if (principal !is SessionUser) {
            if (principal is SecurityUser) throw CredentialsExpiredException("Sign in again")
            return AuthorizationDecision(false)
        }
        val account = accounts.findByUserId(principal.userId)
        if (account == null || credentialDigest(account.passwordHash) != principal.credentialStamp) {
            throw CredentialsExpiredException("Sign in again")
        }
        val user = account.user
        if (user.locked || (!user.isMaster() && user.organizations.isNotEmpty() && user.organizations.none { !it.organization.locked })) {
            throw CredentialsExpiredException("Account is locked")
        }
        if (user.isMaster()) return AuthorizationDecision(true)
        if (masterOnly) return AuthorizationDecision(false)
        return AuthorizationDecision(requiredRole == null || user.organizations.any { !it.organization.locked && it.role == requiredRole })
    }
}
