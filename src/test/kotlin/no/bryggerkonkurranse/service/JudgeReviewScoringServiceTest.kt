package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.JudgeCriterion
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.JudgeReviewWrite
import no.bryggerkonkurranse.model.JudgeSheet
import no.bryggerkonkurranse.model.SampleBody
import no.bryggerkonkurranse.model.SampleCarbonation
import no.bryggerkonkurranse.model.SampleClarity
import no.bryggerkonkurranse.model.SampleColor
import no.bryggerkonkurranse.model.SampleContainer
import no.bryggerkonkurranse.model.SampleFill
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate
import java.util.UUID

class JudgeReviewScoringServiceTest {
    private val service = JudgeReviewScoringService()

    @Test
    fun `scores a beer sheet and stores its date and trimmed feedback`() {
        val date = LocalDate.of(2026, 12, 20)
        val assignment = assignment(BeverageType.BEER)
        val judge = User("Judge").apply { judgeQualifications += JudgeQualification.BJCP }

        val qualifications = service.apply(assignment, judge, JudgeReviewWrite(feedback = "  Good beer  ", sheet = beerSheet()), date)

        assertEquals(50, assignment.score)
        assertEquals(date, assignment.sheet?.date)
        assertEquals("Good beer", assignment.feedback)
        assertEquals(listOf(JudgeQualification.BJCP), qualifications)
    }

    @Test
    fun `rejects a beer sheet whose qualification is not held by the judge`() {
        val assignment = assignment(BeverageType.BEER)
        val judge = User("Judge")

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.apply(assignment, judge, JudgeReviewWrite(sheet = beerSheet()), LocalDate.now())
            }

        assertEquals(HttpStatus.BAD_REQUEST, failure.statusCode)
        assertEquals(null, assignment.score)
    }

    @Test
    fun `stores a whole score for a non beer entry`() {
        val date = LocalDate.of(2026, 12, 20)
        val assignment = assignment(BeverageType.MEAD)

        service.apply(assignment, User("Judge"), JudgeReviewWrite(score = 41.0, feedback = "  Clear  "), date)

        assertEquals(41, assignment.score)
        assertEquals(date, assignment.reviewDate)
        assertEquals("Clear", assignment.feedback)
        assertEquals(null, assignment.sheet)
    }

    private fun assignment(beverageType: BeverageType): JudgingAssignment {
        val entry = mockk<BeerEntry> { every { this@mockk.beverageType } returns beverageType }
        return JudgingAssignment(entry, User("Judge"), UUID.randomUUID())
    }

    private fun beerSheet(): JudgeSheet {
        val criterion = { score: Double -> JudgeCriterion(score, "Notes") }
        return JudgeSheet(
            qualification = JudgeQualification.BJCP,
            container = SampleContainer.CAN,
            fill = SampleFill.NORMAL,
            aroma = criterion(15.0),
            appearance = criterion(5.0),
            color = SampleColor.AMBER,
            clarity = SampleClarity.CLEAR,
            flavor = criterion(25.0),
            mouthfeel = criterion(5.0),
            body = SampleBody.MEDIUM,
            carbonation = SampleCarbonation.HIGH,
        )
    }
}
