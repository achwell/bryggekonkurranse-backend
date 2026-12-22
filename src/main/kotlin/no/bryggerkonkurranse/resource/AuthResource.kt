package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.model.CompleteProfile
import no.bryggerkonkurranse.model.CsrfResponse
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.Profile
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.repository.UserRepository
import no.bryggerkonkurranse.service.AuthenticatedUserService
import no.bryggerkonkurranse.service.AccountProfileUpdateService
import no.bryggerkonkurranse.service.CurrentUserProfileService
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.transaction.annotation.Transactional
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@Tag(name = "Authentication and profile")
@RequestMapping(AUTH_API_PATH, version = AUTH_VERSION)
class AuthResource(
    private val users: UserRepository,
    private val accountProfiles: AccountProfileUpdateService,
    private val currentUserProfile: CurrentUserProfileService,
    private val authenticatedUser: AuthenticatedUserService,
) {
    @GetMapping("/csrf")
    @Operation(summary = "Get a CSRF token for session-protected requests")
    fun csrf(
        @Parameter(hidden = true) token: CsrfToken,
    ): CsrfResponse = CsrfResponse(parameterName = token.parameterName, token = token.token, headerName = token.headerName)

    @Operation(summary = "Hent profilen til den innloggede brukeren")
    @GetMapping("/me")
    @Transactional(readOnly = true)
    fun profile(authentication: Authentication): Profile =
        currentUserProfile.profile(authenticatedUser.requireUser(authentication))

    @Operation(summary = "Lagre en komplett brukerprofil for den innloggede brukeren")
    @PutMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    fun updateProfile(
        authentication: Authentication,
        @Validated(CompleteProfile::class) @RequestBody fields: ProfileFields,
    ) {
        val user =
            users.lockById(checkNotNull(authenticatedUser.requireUser(authentication).id))
                ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (user.organizations.any { it.role == OrganizationRole.JUDGE }) {
            fields.judgeQualifications.takeIf { it.isNotEmpty() }?.let { qualifications ->
                accountProfiles.updateJudgeQualifications(user = user, qualifications = qualifications)
            }
        }
        accountProfiles.updateProfile(user = user, fields = fields)
    }
}
