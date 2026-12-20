package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.service.CompetitionReportService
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
    fun `competition report csv is delegated and returned as an attachment`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val csv = byteArrayOf(1, 2, 3)
        val reports = mockk<CompetitionReportService> {
            every { downloadCsv(competitionId, actorId) } returns csv
        }
        val resource = CompetitionDownloadsResource(reports, mockk())

        val response = resource.downloadCompetitionReportCsv(competitionId, authentication(actorId))

        assertArrayEquals(csv, response.body)
        assertEquals(MediaType.parseMediaType("text/csv;charset=UTF-8"), response.headers.contentType)
        assertEquals("attachment; filename=konkurranserapport-$competitionId.csv", response.headers.getFirst("Content-Disposition"))
        verify { reports.downloadCsv(competitionId, actorId) }
    }

    @Test
    fun `competition judge sheet honors requested language and preserves the download route`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val pdf = byteArrayOf(4, 5, 6)
        val judgeSheets = mockk<JudgeSheetDownloadService> {
            every { downloadCompetitionJudgeSheets(competitionId, actorId, Locale.ENGLISH) } returns pdf
        }
        val resource = CompetitionDownloadsResource(mockk(), judgeSheets)

        val response =
            resource.downloadCompetitionJudgeSheets(
                competitionId = competitionId,
                authentication = authentication(actorId),
                lang = "en",
                locale = Locale.FRENCH,
            )

        assertArrayEquals(pdf, response.body)
        assertEquals(MediaType.APPLICATION_PDF, response.headers.contentType)
        assertEquals("attachment; filename=\"dommerskjema-konkurranse-$competitionId.pdf\"", response.headers.getFirst("Content-Disposition"))
        assertEquals("$COMPETITIONS_API_PATH/{competitionId}/results", route())
        verify { judgeSheets.downloadCompetitionJudgeSheets(competitionId, actorId, Locale.ENGLISH) }
    }

    private fun authentication(userId: UUID): Authentication {
        val sessionUser = mockk<SessionUser> {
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
