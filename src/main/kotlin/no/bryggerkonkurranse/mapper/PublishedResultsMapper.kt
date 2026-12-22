package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.service.JudgingCategory
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PublishedResultsMapper(
    private val roundResults: PublishedRoundResultsMapper,
) {
    fun toModel(
        publication: CompetitionResultPublication,
        brewerId: UUID?,
        sharedCategories: Set<JudgingCategory>,
        includeResults: Boolean = true,
    ): PublishedCompetitionResults {
        val rows = publication.rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId }))
        val results =
            if (includeResults) {
                var placing = 0
                rows.mapIndexed { index, row ->
                    if (index == 0 || rows[index - 1].placing != row.placing) placing = index + 1
                    row.toRankedResult().copy(rank = placing)
                }
            } else {
                emptyList()
            }
        return PublishedCompetitionResults(
            publishedAt = publication.publishedAt,
            results = results,
            unscoredEntries = publication.unscoredEntries,
            ownEntryIds = rows.filter { it.brewerId == brewerId }.map { it.entryId },
            hasJudgeSheets = rows.any { row -> row.reviews.any { it.sheet != null } },
            publishedRounds =
                roundResults.toModels(
                    rows = rows,
                    brewerId = brewerId,
                    sharedCategories = sharedCategories,
                    showJudgeNames = publication.competition.showJudgeNames,
                    includeResults = includeResults,
                ),
        )
    }
}

internal fun CompetitionResultRow.toRankedResult() =
    no.bryggerkonkurranse.model.RankedBeerResult(
        entryId = entryId,
        rank = placing,
        name = entryName,
        style = style.toModel(),
        averageScore = averageScore,
        reviewCount = reviewCount,
        judgingStage = judgingStage,
        breweryName = breweryName,
    )
