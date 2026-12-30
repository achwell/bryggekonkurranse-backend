package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionOrganizer
import no.bryggerkonkurranse.model.CompetitionOrganizers
import no.bryggerkonkurranse.model.CompetitionOrganizersWrite
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CompetitionOrganizerService(
    private val competitionAccess: CompetitionAccessService,
    private val statusPolicy: CompetitionStatusPolicy,
    private val competitions: CompetitionRepository,
    private val users: UserRepository,
) {
    fun organizers(
        id: UUID,
        actorId: UUID,
    ): CompetitionOrganizers {
        val competition = organizerManagementCompetition(id, actorId, lock = false)
        val organizationId = checkNotNull(competition.organization?.id)
        val candidates =
            (users.findAllWithOrganizationRole(OrganizationRole.ORGANIZER, organizationId) + competition.coOrganizers)
                .distinctBy { it.id }
                .filter { it.id != competition.organizer?.id }
                .sortedWith(compareBy({ it.displayName }, { it.id }))
        return CompetitionOrganizers(
            candidates.map { candidate ->
                CompetitionOrganizer(
                    id = checkNotNull(candidate.id),
                    name = candidate.displayName,
                    active =
                        candidate.organizations.any {
                            it.organization.id == competition.organization?.id && it.role == OrganizationRole.ORGANIZER
                        },
                )
            },
            competition.coOrganizers.map { checkNotNull(it.id) }.sorted(),
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun updateOrganizers(
        id: UUID,
        actorId: UUID,
        body: CompetitionOrganizersWrite,
    ) {
        val competition = organizerManagementCompetition(id, actorId)
        if (competition.status !=
            CompetitionStatus.PLANNING
        ) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompetitionReadOnly"))
        }
        val ids = body.organizerIds.toSet()
        if (ids.size != body.organizerIds.size || competition.organizer?.id in ids) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidOrganizers"))
        }
        val selected = users.findAllById(ids).toList()
        val existing = competition.coOrganizers.map { it.id }.toSet()
        if (selected.size != ids.size ||
            selected.any { user ->
                user.organizations.none { membership ->
                    membership.organization.id == competition.organization?.id && membership.role == OrganizationRole.ORGANIZER
                } &&
                    user.id !in existing
            }
        ) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendSelectOrganizers"))
        }
        competition.coOrganizers.retainAll(selected.toSet())
        competition.coOrganizers.addAll(selected)
        competitions.saveAndFlush(competition)
    }

    private fun organizerManagementCompetition(
        id: UUID,
        actorId: UUID,
        lock: Boolean = true,
    ): Competition {
        val competition = competitionAccess.manageableCompetition(id, actorId, lock)
        val actor = users.findWithRolesAndOrganizationsById(actorId) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (!actor.isMaster() &&
            actor.organizations.none {
                it.organization.id == competition.organization?.id && it.role in setOf(OrganizationRole.ADMIN, OrganizationRole.ORGANIZER)
            }
        ) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN)
        }
        return competition
    }
}
