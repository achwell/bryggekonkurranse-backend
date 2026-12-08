package no.bryggerkonkurranse.model

import jakarta.validation.Validation
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class WriteModelValidationTest {
    private val validator = Validation.buildDefaultValidatorFactory().validator

    @Test
    fun `competition write validates nested category selections and collection bounds`() {
        val invalid =
            CompetitionWrite(
                name = "Competition",
                judgingStages = List(4) { JudgingStage.PRELIMINARY },
                styleCategorySelections = listOf(CompetitionCategorySelection(UUID.randomUUID(), emptyList())),
            )
        val paths = validator.validate(invalid).map { it.propertyPath.toString() }.toSet()
        assertTrue(paths.any { it.contains("judgingStages") }, paths.toString())
        assertTrue(paths.any { it.contains("styleCategorySelections") }, paths.toString())
    }

    @Test
    fun `admin update requires at least one role and limits judge qualifications`() {
        val invalid =
            AdminUserUpdate(
                profile = ProfileFields(),
                roles = emptySet(),
                judgeQualifications = List(6) { JudgeQualification.BJCP },
            )
        val paths = validator.validate(invalid).map { it.propertyPath.toString() }.toSet()
        assertTrue(paths.contains("roles"), paths.toString())
        assertTrue(paths.any { it.contains("judgeQualifications") }, paths.toString())
    }
}
