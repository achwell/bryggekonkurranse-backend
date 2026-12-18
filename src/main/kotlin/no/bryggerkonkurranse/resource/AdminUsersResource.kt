package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import no.bryggerkonkurranse.configuration.ADMIN_USERS_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.model.AdminUser
import no.bryggerkonkurranse.model.AdminUserUpdate
import no.bryggerkonkurranse.model.CompleteProfile
import no.bryggerkonkurranse.model.JudgeActiveWrite
import no.bryggerkonkurranse.model.LockedWrite
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.OrganizationSummary
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.model.Registration
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.OrganizationRepository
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
    private val organizations: OrganizationRepository,
) {
    data class MembershipWrite(
        val userId: UUID,
        val roles: Set<OrganizationRole>,
        val member: Boolean = true,
    )

    @GetMapping("/organizations/{organizationId}/memberships")
    @Transactional(readOnly = true)
    fun memberships(
        @PathVariable organizationId: UUID,
        authentication: Authentication,
    ): List<MembershipWrite> {
        requireOrganizationAdmin(orgId = organizationId, userId = (authentication.principal as SessionUser).userId)
        return users.findAll().flatMap { user ->
            user.organizations
                .filter { it.organization.id == organizationId }
                .groupBy { it.user.id }
                .map { [userId, memberships] -> MembershipWrite(checkNotNull(userId), memberships.mapNotNull { it.role }.toSet(), true) }
        }
    }

    @PutMapping("/organizations/{organizationId}/memberships")
    @Transactional
    fun setMembership(
        @PathVariable organizationId: UUID,
        @RequestBody body: MembershipWrite,
        authentication: Authentication,
    ) {
        requireOrganizationAdmin(orgId = organizationId, userId = (authentication.principal as SessionUser).userId)
        val org = organizations.findById(organizationId).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND) }
        val user = users.lockById(body.userId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        user.organizations.removeIf { it.organization.id == organizationId }
        if (body.member) {
            if (body.roles.isEmpty()) {
                user.organizations.add(OrganizationMembership(organization = org, user = user, role = null))
            } else {
                body.roles.forEach { role -> user.organizations.add(OrganizationMembership(organization = org, user = user, role = role)) }
            }
        }
    }

    private fun requireOrganizationAdmin(
        orgId: UUID,
        userId: UUID,
    ) {
        val actor = users.findById(userId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        val organization = organizations.findById(orgId).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND) }
        if (!actor.isMaster() &&
            (organization.locked || actor.organizations.none { it.organization.id == orgId && it.role == OrganizationRole.ADMIN })
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
    }

    @GetMapping
    @Operation(summary = "List users for administration")
    @Transactional(readOnly = true)
    fun listUsers(): ResponseEntity<List<AdminUser>> {
        val entries =
            accounts.findAllByOrderByUserDisplayNameAsc().map { account ->
                val user = account.user
                val profile = user.profile?.toModel() ?: ProfileFields()
                AdminUser(
                    id = checkNotNull(user.id),
                    displayName = profile.fullName().ifBlank { user.displayName },
                    profile = profile,
                    roles = user.roles.sorted(),
                    organizations =
                        user.organizations.groupBy { it.organization.id }.map { [orgId, memberships] ->
                            OrganizationSummary(
                                id = checkNotNull(orgId),
                                name = memberships.first().organization.name,
                                roles = memberships.mapNotNull { it.role }.distinct(),
                                organizationNumber = memberships.first().organization.organizationNumber,
                                logoDataUrl = memberships.first().organization.logoDataUrl,
                            )
                        },
                    judgeQualifications =
                        if (user.organizations.any {
                                it.role == OrganizationRole.JUDGE
                            }
                        ) {
                            user.effectiveJudgeQualifications()
                        } else {
                            emptyList()
                        },
                    judgeActive = user.judgeActive,
                    locked = user.locked,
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
        val user = users.lockById(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (body.roles.any { it != Role.BREWER }) throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        user.roles.retainAll(setOf(Role.BREWER, Role.MASTER))
        user.roles.add(Role.BREWER)
        if (user.organizations.any { it.role == OrganizationRole.JUDGE }) {
            body.judgeQualifications.takeIf { it.isNotEmpty() }?.let { qualifications ->
                registrations.updateJudgeQualifications(user = user, qualifications = qualifications)
            }
        }
        registrations.updateProfile(user = user, fields = body.profile)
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
        if (user.organizations.none { it.role == OrganizationRole.JUDGE }) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendUserIsNotJudge"))
        }
        user.judgeActive = body.active
    }

    @PutMapping("/{id}/lock")
    @Operation(summary = "Lock or unlock a user account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    fun setLocked(
        @PathVariable id: UUID,
        @RequestBody body: LockedWrite,
        authentication: Authentication,
    ) {
        val actor =
            users.findById((authentication.principal as SessionUser).userId).orElseThrow {
                ResponseStatusException(HttpStatus.UNAUTHORIZED)
            }
        if (!actor.isMaster()) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        if (id == actor.id) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "You cannot lock your own account")
        }
        val user = users.lockById(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        user.locked = body.locked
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
}
