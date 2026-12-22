package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.mapper.toEntity
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@Service
class AccountProfileUpdateService(
    private val accounts: LocalAccountRepository,
    private val users: UserRepository,
) {
    @Transactional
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
        try {
            users.flush()
        } catch (exception: DataIntegrityViolationException) {
            emailConflictFor(exception)?.let { throw it }
            throw exception
        }
    }

    fun updateJudgeQualifications(
        user: User,
        qualifications: List<JudgeQualification>,
    ) {
        val selected = validateJudgeQualifications(qualifications)
        user.judgeQualifications.retainAll(selected)
        user.judgeQualifications.addAll(selected)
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
