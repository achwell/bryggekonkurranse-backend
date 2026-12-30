package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingSiteWrite
import no.bryggerkonkurranse.service.JudgingSiteService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import java.util.UUID

class JudgingSetupResourceTest {
    @Test
    fun `passes authenticated actor and site request to site service`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val siteId = UUID.randomUUID()
        val request = JudgingSiteWrite("Room 1", listOf(UUID.randomUUID()))
        val expected = JudgingSite(siteId, UUID.randomUUID(), 1, request.name, request.judgeIds)
        val sites =
            mockk<JudgingSiteService> {
                every { updateSite(competitionId, actorId, siteId, request) } returns expected
            }
        val resource = JudgingSetupResource(sites)
        val authentication =
            UsernamePasswordAuthenticationToken(
                SessionUser(actorId, "judge@example.test", "password", "stamp", emptyList()),
                null,
                emptyList(),
            )

        val result = resource.updateJudgingSite(competitionId, siteId, authentication, request)

        assertEquals(expected, result)
        verify(exactly = 1) { sites.updateSite(competitionId, actorId, siteId, request) }
    }
}
