package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import no.bryggerkonkurranse.configuration.ADMIN_USERS_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.AdminUser
import no.bryggerkonkurranse.model.AdminUserUpdate
import no.bryggerkonkurranse.model.CompleteProfile
import no.bryggerkonkurranse.model.JudgeActiveWrite
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.model.Registration
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.UserRepository
import no.bryggerkonkurranse.service.AccountRegistrationService
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.transaction.annotation.Transactional
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@RestController
@RequestMapping(ADMIN_USERS_API_PATH, version = AUTH_VERSION)
class AdminUsersResource(
    private val accounts: LocalAccountRepository,
    private val users: UserRepository,
    private val registrations: AccountRegistrationService,
) {
    @GetMapping
    @Operation(summary = "List users for administration")
    @Transactional(readOnly = true)
    fun listUsers(): ResponseEntity<List<AdminUser>> {
        val entries =
            accounts.findAllByOrderByUserDisplayNameAsc().map { account ->
                val user = account.user
                val profile = user.profile?.toModel() ?: ProfileFields()
                AdminUser(
                    checkNotNull(user.id),
                    profile.fullName().ifBlank { user.displayName },
                    profile,
                    user.roles.sorted(),
                    if (Role.JUDGE in user.roles) user.effectiveJudgeQualifications() else emptyList(),
                    user.judgeActive,
                )
            }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(entries)
    }

    @PostMapping
    @Operation(summary = "Create a user")
    @ResponseStatus(HttpStatus.CREATED)
    fun createUser(
        @Validated(CompleteProfile::class) @RequestBody registration: Registration,
    ) {
        registrations.create(registration)
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a user's profile, roles and judge qualifications")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    fun updateUser(
        @PathVariable id: UUID,
        @Validated(CompleteProfile::class) @RequestBody body: AdminUserUpdate,
        authentication: Authentication,
    ) {
        val roles = validRoles(body.roles)
        if (id == (authentication.principal as SessionUser).userId && Role.ADMIN !in roles) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendOwnAdminRole"))
        }
        val user = users.lockById(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        user.roles.retainAll(roles)
        user.roles.addAll(roles)
        if (Role.JUDGE in roles) {
            body.judgeQualifications.takeIf { it.isNotEmpty() }?.let { registrations.updateJudgeQualifications(user, it) }
        }
        registrations.updateProfile(user, body.profile)
    }

    @PutMapping("/{id}/judge-active")
    @Operation(summary = "Set whether a judge can receive new judging assignments")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    fun updateJudgeActive(
        @PathVariable id: UUID,
        @RequestBody body: JudgeActiveWrite,
    ) {
        val user = users.lockById(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (Role.JUDGE !in user.roles) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendUserIsNotJudge"))
        }
        user.judgeActive = body.active
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a user")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    fun deleteUser(
        @PathVariable id: UUID,
        authentication: Authentication,
    ) {
        if (id == (authentication.principal as SessionUser).userId) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendOwnAccountDelete"))
        }
        val user = users.lockById(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val account = accounts.findByUserId(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        accounts.delete(account)
        accounts.flush()
        users.delete(user)
    }

    private fun validRoles(roles: Set<Role>): Set<Role> = roles
}
