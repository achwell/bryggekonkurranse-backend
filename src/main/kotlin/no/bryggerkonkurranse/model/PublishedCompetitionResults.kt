package no.bryggerkonkurranse.model

import java.time.Instant
import java.util.UUID

data class PublishedCompetitionResults(
    val publishedAt: Instant?,
    val results: List<RankedBeerResult>,
    val unscoredEntries: Int,
    val ownEntryIds: List<UUID> = emptyList(),
    val hasJudgeSheets: Boolean = false,
    val closedRounds: List<ClosedRoundResults> = emptyList(),
    val publishedRounds: List<PublishedRoundResults> = emptyList(),
)
