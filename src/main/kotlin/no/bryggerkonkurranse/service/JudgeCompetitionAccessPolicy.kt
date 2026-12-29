package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationRole
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.server.ResponseStatusException

@Component
class JudgeCompetitionAccessPolicy {
    fun requireJudge(
        user: User,
        competition: Competition,
    ) {
        val organization = competition.organization
        if (!user.isMaster() && organization?.locked == true) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND)
        }
        if (!user.isMaster() && DemoTenantBoundary.isDemoFixtureUser(user) != DemoTenantBoundary.isDemoOrganization(organization?.id)) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND)
        }
        if (!user.isMaster() && user.organizations.none { it.organization.id == organization?.id && it.role == OrganizationRole.JUDGE }) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
    }
}
