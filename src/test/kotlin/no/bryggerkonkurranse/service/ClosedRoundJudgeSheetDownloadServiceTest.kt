package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.Locale
import java.util.UUID

class ClosedRoundJudgeSheetDownloadServiceTest {
    @Test
    fun `hides closed round sheets from users without brewer or master role`() {
        val competitionId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val actor =
            mockk<User> {
                every { id } returns actorId
                every { isMaster() } returns false
                every { roles } returns mutableSetOf()
            }
        val users =
            mockk<UserRepository> {
                every { findWithRolesById(actorId) } returns actor
            }
        val entries = mockk<BeerEntryRepository>(relaxed = true)
        val service =
            ClosedRoundJudgeSheetDownloadService(
                entries = entries,
                assignments = mockk<JudgingAssignmentRepository>(relaxed = true),
                users = users,
                competitionAccess = mockk<CompetitionAccessService>(relaxed = true),
                roundDetailRepository = mockk<JudgingRoundDetailsRepository>(relaxed = true),
                judgeNumbers = mockk<CompetitionJudgeNumberRepository>(relaxed = true),
                judgeSheetPdf = mockk<JudgeSheetPdf>(relaxed = true),
            )

        val exception =
            assertThrows(ResponseStatusException::class.java) {
                service.download(competitionId, roundId, entryId, actorId, Locale.ENGLISH)
            }

        assertEquals(HttpStatus.NOT_FOUND, exception.statusCode)
        verify(exactly = 0) { entries.findForJudgeSheetByIdAndCompetitionId(any(), any()) }
    }

    @Test
    fun `hides demo round sheets from a brewer in another tenant`() {
        val competitionId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val actor =
            mockk<User> {
                every { isMaster() } returns false
                every { roles } returns mutableSetOf(no.bryggerkonkurranse.model.Role.BREWER)
            }
        val users = mockk<UserRepository> { every { findWithRolesById(actorId) } returns actor }
        val entries = mockk<BeerEntryRepository>(relaxed = true)
        val access =
            mockk<CompetitionAccessService> {
                every { visibleCompetition(competitionId, actorId) } throws ResponseStatusException(HttpStatus.NOT_FOUND)
            }
        val service =
            ClosedRoundJudgeSheetDownloadService(
                entries = entries,
                assignments = mockk<JudgingAssignmentRepository>(relaxed = true),
                users = users,
                competitionAccess = access,
                roundDetailRepository = mockk<JudgingRoundDetailsRepository>(relaxed = true),
                judgeNumbers = mockk<CompetitionJudgeNumberRepository>(relaxed = true),
                judgeSheetPdf = mockk<JudgeSheetPdf>(relaxed = true),
            )

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.download(competitionId, roundId, entryId, actorId, Locale.ENGLISH)
            }

        assertEquals(HttpStatus.NOT_FOUND, failure.statusCode)
        verify(exactly = 0) { entries.findForJudgeSheetByIdAndCompetitionId(any(), any()) }
    }
}
