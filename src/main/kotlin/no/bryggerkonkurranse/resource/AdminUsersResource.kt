package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import no.bryggerkonkurranse.configuration.ADMIN_USERS_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.AdminUserUpdate
import no.bryggerkonkurranse.model.CompleteProfile
import no.bryggerkonkurranse.model.JudgeActiveWrite
import no.bryggerkonkurranse.model.LockedWrite
import no.bryggerkonkurranse.model.OrganizationMembershipWrite
import no.bryggerkonkurranse.model.Registration
import no.bryggerkonkurranse.service.AccountRegistrationService
import no.bryggerkonkurranse.service.AdminUserAccountService
import no.bryggerkonkurranse.service.DemoTenantBoundary
import no.bryggerkonkurranse.service.OrganizationMembershipAdminService
import no.bryggerkonkurranse.service.OrganizationUserAccessService
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.transaction.annotation.Transactional
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping(ADMIN_USERS_API_PATH, version = AUTH_VERSION)
class AdminUsersResource(
    private val registrations: AccountRegistrationService,
    private val userAccounts: AdminUserAccountService,
    private val organizationMemberships: OrganizationMembershipAdminService,
    private val organizationUserAccess: OrganizationUserAccessService,
) {
    @PostMapping
    @Operation(summary = "Create a user")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    fun createUser(
        @Validated(CompleteProfile::class) @RequestBody registration: Registration,
        authentication: Authentication,
        @RequestParam(required = false) organizationId: UUID?,
    ) {
        val actorId = (authentication.principal as SessionUser).userId
        val scope = organizationUserAccess.scopeFor(actorId)
        val targetOrganizationId =
            organizationId ?: if (scope.allOrganizations) {
                null
            } else {
                scope.organizationIds.singleOrNull()
                    ?: throw org.springframework.web.server
                        .ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an organization")
            }
        targetOrganizationId?.let {
            organizationUserAccess.requireCanAdminister(actorId, it)
            if (DemoTenantBoundary.isDemoOrganization(it)) {
                throw org.springframework.web.server
                    .ResponseStatusException(HttpStatus.FORBIDDEN)
            }
        }
        val user = registrations.create(registration)
        targetOrganizationId?.let {
            organizationMemberships.setMembership(
                it,
                OrganizationMembershipWrite(checkNotNull(user.id), emptySet()),
                actorId,
            )
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a user's profile, roles and judge qualifications")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun updateUser(
        @PathVariable id: UUID,
        @Validated(CompleteProfile::class) @RequestBody body: AdminUserUpdate,
        authentication: Authentication,
    ) {
        userAccounts.updateUser(id, body, (authentication.principal as SessionUser).userId)
    }

    @PutMapping("/{id}/judge-active")
    @Operation(summary = "Set whether a judge can receive new judging assignments")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun updateJudgeActive(
        @PathVariable id: UUID,
        @RequestBody body: JudgeActiveWrite,
        authentication: Authentication,
    ) {
        userAccounts.setJudgeActive(id, body.active, (authentication.principal as SessionUser).userId)
    }

    @PutMapping("/{id}/lock")
    @Operation(summary = "Lock or unlock a user account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun setLocked(
        @PathVariable id: UUID,
        @RequestBody body: LockedWrite,
        authentication: Authentication,
    ) {
        userAccounts.setLocked(id, body.locked, (authentication.principal as SessionUser).userId)
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a user")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteUser(
        @PathVariable id: UUID,
        authentication: Authentication,
    ) {
        userAccounts.delete(id, (authentication.principal as SessionUser).userId)
    }
}
