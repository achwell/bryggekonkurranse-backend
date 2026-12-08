package no.bryggerkonkurranse.model

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.util.UUID

data class CompetitionCategorySelection(
    val versionId: UUID,
    @field:NotEmpty @field:Size(max = 100) val categoryNumbers: List<
        @Min(1)
        Int,
    >,
)
