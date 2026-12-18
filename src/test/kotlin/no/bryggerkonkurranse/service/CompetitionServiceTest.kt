package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.spyk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate
import java.time.ZoneId
import java.util.Optional
import java.util.UUID

class CompetitionServiceTest {
    @Test
    fun `manageable competition allows an organizer in its organization`() {
        val actorId = UUID.randomUUID()
        val organizationId = UUID.randomUUID()
        val organization =
            mockk<Organization> {
                every { id } returns organizationId
                every { locked } returns false
            }
        val actor =
            User("Organizer").also {
                it.organizations.add(OrganizationMembership(organization, it, OrganizationRole.ORGANIZER))
            }
        val competition = mockk<Competition> { every { this@mockk.organization } returns organization }
        val service = accessService(actorId, actor, competition)

        assertSame(competition, service.manageableCompetition(UUID.randomUUID(), actorId))
    }

    @Test
    fun `manageable competition allows a co-organizer`() {
        val actorId = UUID.randomUUID()
        val actor = User("Co-organizer")
        val coOrganizer = mockk<User> { every { id } returns actorId }
        val competition =
            mockk<Competition> {
                every { organization } returns Organization("Test", "123456789")
                every { coOrganizers } returns mutableSetOf(coOrganizer)
            }
        val service = accessService(actorId, actor, competition)

        assertSame(competition, service.manageableCompetition(UUID.randomUUID(), actorId))
    }

    @Test
    fun `organizer management forbids co-organizer without organization admin or organizer membership`() {
        val actorId = UUID.randomUUID()
        val organization = Organization("Test", "123456789")
        val actor = User("Co-organizer")
        val competition =
            mockk<Competition> {
                every { this@mockk.organization } returns organization
                every { coOrganizers } returns mutableSetOf(mockk<User> { every { id } returns actorId })
            }
        val service = accessService(actorId, actor, competition)

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.organizers(UUID.randomUUID(), actorId)
            }

        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
    }

    @Test
    fun `organizer management allows organization admin`() {
        assertOrganizerMembershipCanManage(OrganizationRole.ADMIN)
    }

    @Test
    fun `organizer management allows organization organizer`() {
        assertOrganizerMembershipCanManage(OrganizationRole.ORGANIZER)
    }

    private fun assertOrganizerMembershipCanManage(role: OrganizationRole) {
        val actorId = UUID.randomUUID()
        val organizationId = UUID.randomUUID()
        val organization =
            mockk<Organization> {
                every { id } returns organizationId
                every { locked } returns false
            }
        val actor =
            User("Organizer").also {
                it.organizations.add(OrganizationMembership(organization, it, role))
            }
        val competition =
            mockk<Competition> {
                every { this@mockk.organization } returns organization
                every { coOrganizers } returns mutableSetOf()
                every { organizer } returns actor
            }
        val service = accessService(actorId, actor, competition, organizationId)

        service.organizers(UUID.randomUUID(), actorId)
    }

    @Test
    fun `manageable competition rejects a user without an organizer role`() {
        val actorId = UUID.randomUUID()
        val organization = Organization("Test", "123456789")
        val actor =
            User("Judge").also {
                it.organizations.add(OrganizationMembership(organization, it, OrganizationRole.JUDGE))
            }
        val competition =
            mockk<Competition> {
                every { this@mockk.organization } returns organization
                every { coOrganizers } returns mutableSetOf()
            }
        val service = accessService(actorId, actor, competition)

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.manageableCompetition(UUID.randomUUID(), actorId)
            }
        assertEquals(HttpStatus.FORBIDDEN, failure.statusCode)
    }

    @Test
    fun `manageable competition hides locked organization from non-master`() {
        val actorId = UUID.randomUUID()
        val organization = Organization("Locked", "123456789").also { it.locked = true }
        val actor =
            User("Organizer").also {
                it.organizations.add(OrganizationMembership(organization, it, OrganizationRole.ORGANIZER))
            }
        val competition = mockk<Competition> { every { this@mockk.organization } returns organization }
        val service = accessService(actorId, actor, competition)

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.manageableCompetition(UUID.randomUUID(), actorId)
            }
        assertEquals(HttpStatus.NOT_FOUND, failure.statusCode)
    }

    @Test
    fun `manageable competition allows master to access locked organization`() {
        val actorId = UUID.randomUUID()
        val actor = User("Master").also { it.roles.add(Role.MASTER) }
        val organization = Organization("Locked", "123456789").also { it.locked = true }
        val competition =
            mockk<Competition> {
                every { this@mockk.organization } returns organization
                every { coOrganizers } returns mutableSetOf()
            }
        val service = accessService(actorId, actor, competition)

        assertSame(competition, service.manageableCompetition(UUID.randomUUID(), actorId))
    }

    @Test
    fun `manageable competition rejects a user that does not exist`() {
        val actorId = UUID.randomUUID()
        val users = mockk<UserRepository> { every { lockWithRolesAndOrganizationsById(actorId) } returns null }
        val service =
            CompetitionService(
                mockk(relaxed = true),
                mockk(relaxed = true),
                users,
                mockk(relaxed = true),
                mockk(relaxed = true),
                mockk(relaxed = true),
                mockk(relaxed = true),
                mockk(relaxed = true),
            )

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.manageableCompetition(UUID.randomUUID(), actorId)
            }

        assertEquals(HttpStatus.UNAUTHORIZED, failure.statusCode)
    }

    private fun accessService(
        actorId: UUID,
        actor: User,
        competition: Competition,
        organizationId: UUID? = null,
    ): CompetitionService {
        val users =
            mockk<UserRepository> {
                every { findById(actorId) } returns Optional.of(actor)
                every { findWithRolesAndOrganizationsById(actorId) } returns actor
                every { lockWithRolesAndOrganizationsById(actorId) } returns actor
                if (organizationId != null) {
                    every { findAllWithOrganizationRole(OrganizationRole.ORGANIZER, organizationId) } returns emptyList()
                }
            }
        val competitions =
            mockk<CompetitionRepository> {
                every { findById(any()) } returns Optional.of(competition)
                every { findWithOrganization(any()) } returns competition
                every { lockByIdWithOrganization(any()) } returns competition
            }
        return CompetitionService(
            competitions,
            mockk(relaxed = true),
            users,
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
        )
    }

    @Test
    fun `cannot return to registration after the registration deadline`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val actor = mockk<User>(relaxed = true)
        val org = Organization("Test", "123456789")
        every { actor.organizations } returns mutableSetOf(OrganizationMembership(org, actor, OrganizationRole.ADMIN))
        val users = mockk<UserRepository> { every { findById(actorId) } returns Optional.of(actor) }
        val competition =
            mockk<Competition>(relaxed = true) {
                every { id } returns competitionId
                every { status } returns CompetitionStatus.JUDGING
                every { registrationDeadline } returns LocalDate.now(ZoneId.of("Europe/Oslo")).minusDays(1)
            }
        val judgingPlan =
            mockk<JudgingPlanRepository> {
                every { hasJudgingBeenDone(competitionId) } returns false
            }
        val service =
            spyk(
                CompetitionService(
                    mockk(relaxed = true),
                    mockk(relaxed = true),
                    users,
                    judgingPlan,
                    mockk(relaxed = true),
                    mockk(relaxed = true),
                    mockk(relaxed = true),
                    mockk(relaxed = true),
                ),
            )
        every { service.manageableCompetition(competitionId, actorId, true) } returns competition

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.update(
                    competitionId,
                    actorId,
                    CompetitionWrite(
                        name = "Competition",
                        status = CompetitionStatus.REGISTRATION,
                    ),
                )
            }

        assertEquals(HttpStatus.CONFLICT, failure.statusCode)
    }

    @Test
    fun `update loads judging rounds once when both validations need them`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val actor = mockk<User>(relaxed = true)
        val org = Organization("Test", "123456789")
        every { actor.organizations } returns mutableSetOf(OrganizationMembership(org, actor, OrganizationRole.ORGANIZER))
        val users = mockk<UserRepository> { every { findById(actorId) } returns Optional.of(actor) }
        val oldVersionId = UUID.randomUUID()
        val oldVersion =
            mockk<StyleGuidelineVersion> {
                every { id } returns oldVersionId
                every { label } returns "2026"
                every { guideline } returns mockk(relaxed = true)
            }
        val existingVersions = mutableSetOf(oldVersion)
        val competition =
            mockk<Competition>(relaxed = true) {
                every { id } returns competitionId
                every { name } returns "Competition"
                every { eventDate } returns null
                every { description } returns null
                every { registrationDeadline } returns null
                every { shareCategoryReviews } returns false
                every { showJudgeNames } returns false
                every { status } returns CompetitionStatus.PLANNING
                every { organizer } returns null
                every { coOrganizers } returns mutableSetOf()
                every { stages() } returns JudgingStage.entries
                every { advances(JudgingStage.PRELIMINARY) } returns 1
                every { advances(JudgingStage.CATEGORY_FINAL) } returns 1
                every { styleVersions } returns existingVersions
                every { styleCategories } returns mutableSetOf()
            }
        val competitions =
            mockk<CompetitionRepository> {
                every { saveAndFlush(any()) } answers { firstArg() }
            }
        val entries =
            mockk<BeerEntryRepository> {
                every { findUsedVersionIds(competitionId) } returns emptySet()
                every { existsByCompetitionId(competitionId) } returns false
            }
        val judgingPlan =
            mockk<JudgingPlanRepository> {
                every { rounds(competitionId, includePanelMembers = false) } returns emptyList()
                every { sites(competitionId) } returns emptyList()
                every { hasSiteForVersionsAndIds(competitionId, any(), any()) } returns false
                every { hasJudgingBeenDone(competitionId) } returns false
                every { syncSites(competitionId) } just runs
            }
        val versions =
            mockk<StyleGuidelineVersionRepository> {
                every { findAllById(emptySet()) } returns emptyList()
            }
        val guidelineSettings =
            mockk<StyleGuidelineSettingsRepository> {
                every { defaultGuidelineId() } returns null
            }
        val service =
            spyk(
                CompetitionService(
                    competitions,
                    entries,
                    users,
                    judgingPlan,
                    guidelineSettings,
                    versions,
                    mockk(relaxed = true),
                    mockk(relaxed = true),
                ),
            )
        every { service.manageableCompetition(competitionId, actorId, true) } returns competition

        service.update(
            competitionId,
            actorId,
            CompetitionWrite(
                name = "Updated",
                styleVersionIds = emptyList(),
                judgingStages = listOf(JudgingStage.PRELIMINARY),
            ),
        )

        verify(exactly = 1) { judgingPlan.rounds(competitionId, includePanelMembers = false) }
    }
}
