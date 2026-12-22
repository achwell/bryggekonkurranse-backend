package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class JudgingPanelJudgeValidator(
    private val users: UserRepository,
) {
    fun distinctIds(ids: List<UUID>): Set<UUID> =
        ids.toSet().also {
            if (it.size != ids.size) throw invalid(backendText("backendDuplicateSelection"))
        }

    fun requireJudges(
        ids: Set<UUID>,
        organizationId: UUID?,
        minimum: Int = 0,
        errorKey: String = "backendSelectJudgesRole",
        requireActive: Boolean = true,
    ): List<User> {
        val judges =
            if (ids.isEmpty() || organizationId == null) {
                emptyList()
            } else {
                users.findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, organizationId, ids)
            }
        if (ids.size < minimum || judges.size != ids.size) throw invalid(backendText(errorKey))
        if (requireActive && judges.any { !it.judgeActive }) throw invalid(backendText(errorKey))
        return judges
    }

    private fun invalid(message: String) = ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message)
}
