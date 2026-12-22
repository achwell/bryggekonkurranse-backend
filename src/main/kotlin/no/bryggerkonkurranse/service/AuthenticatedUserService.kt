package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.repository.LocalAccountRepository
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException

@Service
class AuthenticatedUserService(
    private val accounts: LocalAccountRepository,
) {
    fun requireUser(authentication: Authentication): User {
        val principal = authentication.principal as? SessionUser ?: throw unauthorized()
        return accounts.findByUserId(principal.userId)?.user ?: throw unauthorized()
    }

    private fun unauthorized() = ResponseStatusException(HttpStatus.UNAUTHORIZED)
}
