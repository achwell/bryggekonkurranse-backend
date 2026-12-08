package no.bryggerkonkurranse.model

import java.util.UUID

data class CompetitionStyleVersion(
    val guidelineId: UUID,
    val guidelineName: String,
    val versionId: UUID,
    val versionLabel: String,
    val categoryNumbers: List<Int> = emptyList(),
)
