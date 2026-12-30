package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.service.CompetitionJudgeSheetDownloadService
import no.bryggerkonkurranse.service.JudgeSheetDownloadService
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.RequestMapping
import java.util.Locale
import java.util.UUID

class CompetitionDownloadsResourceTest {
    @Test
    fun `entry judge sheet still delegates to the entrant download service`() {
        val competitionId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val pdf = byteArrayOf(1, 2, 3)
        val judgeSheets =
            mockk<JudgeSheetDownloadService> {
                every { downloadJudgeSheets(competitionId, entryId, actorId, Locale.ENGLISH, null) } returns pdf
            }
        val resource = CompetitionDownloadsResource(judgeSheets, mockk())

        val response =
            resource.downloadJudgeSheets(
                competitionId = competitionId,
                entryId = entryId,
                authentication = authentication(actorId),
                lang = "en",
                locale = Locale.FRENCH,
                roundId = null,
            )

        assertArrayEquals(pdf, response.body)
        verify { judgeSheets.downloadJudgeSheets(competitionId, entryId, actorId, Locale.ENGLISH, null) }
    }

    @Test
    fun `competition judge sheet honors requested language and is delegated to organizer download service`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val pdf = byteArrayOf(8, 9, 10)
        val competitionJudgeSheets =
            mockk<CompetitionJudgeSheetDownloadService> {
                every { downloadCompetitionJudgeSheets(competitionId, actorId, Locale.ENGLISH) } returns pdf
            }
        val resource = CompetitionDownloadsResource(mockk(), competitionJudgeSheets)

        val response =
            resource.downloadCompetitionJudgeSheets(
                competitionId = competitionId,
                authentication = authentication(actorId),
                lang = "en",
                locale = Locale.FRENCH,
            )

        assertArrayEquals(pdf, response.body)
        assertEquals(MediaType.APPLICATION_PDF, response.headers.contentType)
        assertEquals(
            "attachment; filename=\"dommerskjema-konkurranse-$competitionId.pdf\"",
            response.headers.getFirst("Content-Disposition"),
        )
        assertEquals("$COMPETITIONS_API_PATH/{competitionId}/results", route())
        verify { competitionJudgeSheets.downloadCompetitionJudgeSheets(competitionId, actorId, Locale.ENGLISH) }
    }

    private fun authentication(userId: UUID): Authentication {
        val sessionUser =
            mockk<SessionUser> {
                every { this@mockk.userId } returns userId
            }
        return mockk {
            every { this@mockk.principal } returns sessionUser
        }
    }

    private fun route(): String =
        CompetitionDownloadsResource::class.java
            .getAnnotation(RequestMapping::class.java)
            .value
            .single()
}
