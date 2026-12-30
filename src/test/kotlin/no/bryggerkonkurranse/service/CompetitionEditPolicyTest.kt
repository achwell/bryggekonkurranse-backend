package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

class CompetitionEditPolicyTest {
    private val policy = CompetitionEditPolicy()

    @Test
    fun `rejects judging stages that are not in canonical order`() {
        val failure =
            assertThrows(ResponseStatusException::class.java) {
                policy
                    .requestedStages(
                        CompetitionWrite(
                            name = "Competition",
                            judgingStages = listOf(JudgingStage.OVERALL_FINAL, JudgingStage.PRELIMINARY),
                        ),
                    )
            }

        assertEquals(HttpStatus.BAD_REQUEST, failure.statusCode)
    }

    @Test
    fun `keeps canonical requested stages`() {
        val stages = listOf(JudgingStage.PRELIMINARY, JudgingStage.CATEGORY_FINAL)

        assertEquals(stages, policy.requestedStages(CompetitionWrite(name = "Competition", judgingStages = stages)))
    }
}
