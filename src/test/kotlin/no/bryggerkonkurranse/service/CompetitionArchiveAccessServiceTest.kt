package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.Optional
import java.util.UUID

class CompetitionArchiveAccessServiceTest {
    @Test
    fun `master receives access for visible archived competitions only`() {
        val actorId = UUID.randomUUID()
        val archived = competition(status = CompetitionStatus.ARCHIVED, locked = false)
        val locked = competition(status = CompetitionStatus.ARCHIVED, locked = true)
        val active = competition(status = CompetitionStatus.JUDGING, locked = false)
        val actor = mockk<User> {
            every { isMaster() } returns true
            every { organizations } returns mutableSetOf()
        }
        val competitions = mockk<CompetitionRepository> {
            every { findAllByOrderByNameAsc() } returns listOf(archived, locked, active)
        }
        val entries = mockk<BeerEntryRepository> { every { findCompetitionIdsForBrewer(actorId, any()) } returns emptySet() }
        val assignments = mockk<JudgingAssignmentRepository> { every { findJudgedCompetitionIds(actorId) } returns emptySet() }
        val users = mockk<UserRepository> { every { findById(actorId) } returns Optional.of(actor) }
        val service = CompetitionArchiveAccessService(competitions, entries, users, assignments)

        val result = service.archiveAccess(actorId, null)

        assertEquals(1, result.size)
        assertEquals(archived.id, result.single().competitionId)
        assertEquals(true, result.single().canAccess)
    }

    @Test
    fun `non master cannot request archive access for an unrelated organization`() {
        val actorId = UUID.randomUUID()
        val organizationId = UUID.randomUUID()
        val actor = mockk<User> {
            every { isMaster() } returns false
            every { organizations } returns mutableSetOf()
        }
        val users = mockk<UserRepository> { every { findById(actorId) } returns Optional.of(actor) }
        val service = CompetitionArchiveAccessService(mockk(), mockk(), users, mockk())

        val failure = assertThrows(ResponseStatusException::class.java) {
            service.archiveAccess(actorId, organizationId)
        }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
    }

    private fun competition(status: CompetitionStatus, locked: Boolean): Competition {
        val organization = mockk<Organization>()
        every { organization.locked } returns locked
        val competition = mockk<Competition>()
        every { competition.id } returns UUID.randomUUID()
        every { competition.status } returns status
        every { competition.organization } returns organization
        every { competition.openToAllBrewers } returns false
        return competition
    }
}
