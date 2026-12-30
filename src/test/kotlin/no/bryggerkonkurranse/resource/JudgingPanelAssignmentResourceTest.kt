package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.JudgingPanelAssignment
import no.bryggerkonkurranse.service.JudgingPanelAssignmentService
import org.junit.jupiter.api.Test
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import java.util.UUID

class JudgingPanelAssignmentResourceTest {
    @Test
    fun `forwards panel assignment with authenticated actor`() {
        val competitionId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val panelId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val assignments =
            mockk<JudgingPanelAssignmentService> {
                every { assignPanel(competitionId, actorId, roundId, panelId) } returns Unit
            }
        val resource = JudgingPanelAssignmentResource(assignments)
        val authentication =
            UsernamePasswordAuthenticationToken(
                SessionUser(actorId, "judge@example.test", "password", "stamp", emptyList()),
                null,
                emptyList(),
            )

        resource.assignPanel(competitionId, roundId, authentication, JudgingPanelAssignment(panelId))

        verify(exactly = 1) { assignments.assignPanel(competitionId, actorId, roundId, panelId) }
    }
}
