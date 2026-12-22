package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import org.springframework.stereotype.Component

@Component
class CompetitionResultRowFactory {
    fun create(
        publication: CompetitionResultPublication,
        ranked: List<RankedBeer>,
    ): List<CompetitionResultRow> =
        ranked.map { (position, scored) ->
            val entry = scored.entry
            CompetitionResultRow(
                publication = publication,
                entryId = checkNotNull(entry.id),
                brewerId = checkNotNull(entry.brewer.id),
                placing = position,
                entryName = entry.name,
                averageScore = scored.displayAverage(),
                reviewCount = scored.rankingReviews.size,
                style = entry.style,
                judgingStage = scored.stage,
                breweryName = entry.brewer.breweryDisplayName(),
            ).apply { reviews.addAll(scored.reviews) }
        }
}
