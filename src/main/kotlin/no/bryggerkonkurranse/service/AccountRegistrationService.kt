package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.LocalAccount
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.OrganizationRegistration
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.model.Registration
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.repository.UserRepository
import no.bryggerkonkurranse.resource.toEntity
import org.hibernate.exception.ConstraintViolationException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@Service
class AccountRegistrationService(
    private val accounts: LocalAccountRepository,
    private val users: UserRepository,
    private val passwords: PasswordEncoder,
    private val jdbc: JdbcTemplate,
    private val organizations: OrganizationRepository,
) {
    @Transactional
    fun create(registration: Registration): User {
        val profile = registration.profile.normalized()
        val user = User(displayName = profile.fullName().take(255), profile = profile.toEntity())
        val passwordHash = checkNotNull(passwords.encode(registration.password))
        val firstUser =
            jdbc.update(
                "UPDATE registration_state SET first_user_created = TRUE WHERE first_user_created = FALSE",
            ) == 1
        user.roles.add(Role.BREWER)
        if (firstUser) user.roles.add(Role.MASTER)
        saveWithUniqueEmail { accounts.saveAndFlush(LocalAccount(passwordHash = passwordHash, user = user)) }
        return user
    }

    @Transactional
    fun createOrganization(registration: OrganizationRegistration) {
        val user = create(registration.account)
        val (name, organizationNumber, logoDataUrl) = registration.organization
        val organization =
            try {
                organizations.saveAndFlush(
                    Organization(name = name.trim(), organizationNumber = organizationNumber, logoDataUrl = logoDataUrl),
                )
            } catch (failure: DataIntegrityViolationException) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "Organization name or number already exists", failure)
            }
        user.organizations.add(
            OrganizationMembership(
                organization = organization,
                user = user,
                role = no.bryggerkonkurranse.model.OrganizationRole.ADMIN,
            ),
        )
        users.saveAndFlush(user)
    }

    fun updateProfile(
        user: User,
        fields: ProfileFields,
    ) {
        val profile = fields.normalized()
        if (user.profile?.email != profile.email) {
            accounts.findByUserId(checkNotNull(user.id))?.clearPasswordReset()
        }
        user.profile = profile.toEntity()
        user.displayName = profile.fullName().take(255)
        saveWithUniqueEmail { users.flush() }
    }

    fun updateJudgeQualifications(
        user: User,
        qualifications: List<JudgeQualification>,
    ) {
        val selected = validateJudgeQualifications(qualifications)
        user.judgeQualifications.retainAll(selected)
        user.judgeQualifications.addAll(selected)
    }

    private fun saveWithUniqueEmail(save: () -> Unit) {
        try {
            save()
        } catch (exception: DataIntegrityViolationException) {
            emailConflictFor(exception)?.let { throw it }
            throw exception
        }
    }
}

internal fun validateJudgeQualifications(qualifications: List<JudgeQualification>): Set<JudgeQualification> {
    val selected = qualifications.toSet()
    if (selected.isEmpty() || selected.size != qualifications.size) {
        throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendQualificationRequired"))
    }
    if (JudgeQualification.NOT_CERTIFIED in selected && selected.size > 1) {
        throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendQualificationExclusive"))
    }
    return selected
}

internal fun emailConflictFor(exception: DataIntegrityViolationException): ResponseStatusException? {
    val constraint =
        (exception.mostSpecificCause as? ConstraintViolationException)?.constraintName
            ?: (exception.cause as? ConstraintViolationException)?.constraintName
    val emailConstraint = constraint?.contains("uq_app_users_email", ignoreCase = true) == true
    return if (emailConstraint) {
        ResponseStatusException(HttpStatus.CONFLICT, backendText("backendEmailInUse"), exception)
    } else {
        null
    }
}
