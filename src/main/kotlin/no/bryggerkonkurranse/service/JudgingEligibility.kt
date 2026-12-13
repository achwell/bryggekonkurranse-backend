package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import java.util.UUID

internal data class JudgingCategory(
    val versionId: UUID,
    val number: Int,
)

internal fun BeerStyle.category() =
    JudgingCategory(versionId = checkNotNull(category.version.id), number = category.number)

internal class JudgingEligibility(
    entries: List<BeerEntry>,
    rounds: List<JudgingRound>,
) {
    private val categoriesByEntry = entries.associate { it.id to it.catalogStyle.category() }
    private val entrantsByCategory =
        entries
            .groupBy { it.catalogStyle.category() }
            .mapValues { [_, entrants] -> entrants.map { checkNotNull(it.brewer.id) }.toSet() }
    private val overallCategories =
        rounds
            .filter { it.stage == JudgingStage.OVERALL_FINAL }
            .associate { (val id, val entryIds) -> id to entryIds.mapNotNull(categoriesByEntry::get).toSet() }

    fun categoriesFor(
        entryId: UUID,
        roundId: UUID,
    ): Set<JudgingCategory> = overallCategories[roundId] ?: setOfNotNull(categoriesByEntry[entryId])

    fun ineligibleForCategory(category: JudgingCategory): Set<UUID> = entrantsByCategory[category].orEmpty()

    fun ineligibleForOverallRound(roundId: UUID): Set<UUID> = overallCategories[roundId].orEmpty().flatMap(::ineligibleForCategory).toSet()

    fun ineligibleForAssignment(
        entryId: UUID,
        roundId: UUID,
        judgeId: UUID,
    ): Boolean = categoriesFor(entryId, roundId).any { judgeId in ineligibleForCategory(it) }
}
