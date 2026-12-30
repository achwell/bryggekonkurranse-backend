package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.AdminUserUpdate
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class AdminUserAccountService(
    private val accounts: LocalAccountRepository,
    private val users: UserRepository,
    private val accountProfiles: AccountProfileUpdateService,
    private val organizationUserAccess: OrganizationUserAccessService,
) {
    @Transactional
    fun updateUser(
        userId: UUID,
        body: AdminUserUpdate,
        actorId: UUID,
    ) {
        val user = users.lockWithRolesAndOrganizationsById(userId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        organizationUserAccess.requireManagedUser(actorId, user)
        if (body.roles.any { it != Role.BREWER }) throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        user.roles.retainAll(setOf(Role.BREWER, Role.MASTER))
        user.roles.add(Role.BREWER)
        if (user.organizations.any { it.role == OrganizationRole.JUDGE }) {
            body.judgeQualifications.takeIf { it.isNotEmpty() }?.let { qualifications ->
                accountProfiles.updateJudgeQualifications(user = user, qualifications = qualifications)
            }
        }
        accountProfiles.updateProfile(user = user, fields = body.profile)
    }

    @Transactional
    fun setJudgeActive(
        userId: UUID,
        active: Boolean,
        actorId: UUID,
    ) {
        val user = users.lockWithRolesAndOrganizationsById(userId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        organizationUserAccess.requireManagedUser(actorId, user)
        if (user.organizations.none { it.role == OrganizationRole.JUDGE }) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendUserIsNotJudge"))
        }
        user.judgeActive = active
    }

    @Transactional
    fun setLocked(
        userId: UUID,
        locked: Boolean,
        actorId: UUID,
    ) {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        if (!actor.isMaster()) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        if (userId == actorId) throw ResponseStatusException(HttpStatus.CONFLICT, "You cannot lock your own account")
        val user = users.lockWithRolesAndOrganizationsById(userId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        organizationUserAccess.requireManagedUser(actorId, user)
        user.locked = locked
    }

    @Transactional
    fun delete(
        userId: UUID,
        actorId: UUID,
    ) {
        if (userId == actorId) throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendOwnAccountDelete"))
        val user = users.lockWithRolesAndOrganizationsById(userId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        organizationUserAccess.requireManagedUser(actorId, user)
        val account = accounts.findByUserId(userId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        accounts.delete(account)
        accounts.flush()
        users.delete(user)
    }
}
