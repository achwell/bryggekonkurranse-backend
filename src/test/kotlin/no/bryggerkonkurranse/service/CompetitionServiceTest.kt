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
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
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
                every { rounds(competitionId) } returns emptyList()
                every { sites(competitionId) } returns emptyList()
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

        verify(exactly = 1) { judgingPlan.rounds(competitionId) }
    }
}
