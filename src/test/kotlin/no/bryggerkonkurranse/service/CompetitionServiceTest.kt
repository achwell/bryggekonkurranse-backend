package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.spyk
import io.mockk.verify
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Test
import java.util.UUID

class CompetitionServiceTest {
    @Test
    fun `update loads judging rounds once when both validations need them`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val oldVersionId = UUID.randomUUID()
        val oldVersion = mockk<StyleGuidelineVersion> {
            every { id } returns oldVersionId
            every { label } returns "2026"
            every { guideline } returns mockk(relaxed = true)
        }
        val existingVersions = mutableSetOf(oldVersion)
        val competition = mockk<Competition>(relaxed = true) {
            every { id } returns competitionId
            every { name } returns "Competition"
            every { eventDate } returns null
            every { description } returns null
            every { registrationDeadline } returns null
            every { shareCategoryReviews } returns false
            every { showJudgeNames } returns false
            every { organizer } returns null
            every { coOrganizers } returns mutableSetOf()
            every { stages() } returns JudgingStage.entries
            every { advances(JudgingStage.PRELIMINARY) } returns 1
            every { advances(JudgingStage.CATEGORY_FINAL) } returns 1
            every { styleVersions } returns existingVersions
            every { styleCategories } returns mutableSetOf()
        }
        val competitions = mockk<CompetitionRepository> {
            every { saveAndFlush(any()) } answers { firstArg() }
        }
        val entries = mockk<BeerEntryRepository> {
            every { findUsedVersionIds(competitionId) } returns emptySet()
        }
        val judgingPlan = mockk<JudgingPlanRepository> {
            every { rounds(competitionId) } returns emptyList()
            every { sites(competitionId) } returns emptyList()
            every { syncSites(competitionId) } just runs
        }
        val versions = mockk<StyleGuidelineVersionRepository> {
            every { findAllById(emptySet()) } returns emptyList()
        }
        val guidelineSettings = mockk<StyleGuidelineSettingsRepository> {
            every { defaultGuidelineId() } returns null
        }
        val service = spyk(
            CompetitionService(
                competitions,
                entries,
                mockk<UserRepository>(),
                judgingPlan,
                guidelineSettings,
                versions,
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
