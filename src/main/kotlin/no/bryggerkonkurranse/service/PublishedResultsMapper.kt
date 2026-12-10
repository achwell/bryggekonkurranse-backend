package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OwnBeerResult
import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.model.PublishedJudgeReview
import no.bryggerkonkurranse.model.PublishedRoundResults
import no.bryggerkonkurranse.model.RankedBeerResult
import org.springframework.stereotype.Component

@Component
class PublishedResultsMapper {
    internal fun toModel(
        publication: CompetitionResultPublication,
        brewerId: java.util.UUID?,
        sharedCategories: Set<JudgingCategory>,
    ): PublishedCompetitionResults {
        val rows = publication.rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId }))
        var placing = 0
        val results =
            rows.mapIndexed { index, row ->
                if (index == 0 || rows[index - 1].placing != row.placing) placing = index + 1
                row.toModel().copy(rank = placing)
            }
        return PublishedCompetitionResults(
            publication.publishedAt,
            results,
            publication.unscoredEntries,
            ownEntryIds = rows.filter { it.brewerId == brewerId }.map { it.entryId },
            hasJudgeSheets = rows.any { row -> row.reviews.any { it.sheet != null } },
            publishedRounds = publishedRounds(rows, brewerId, sharedCategories, publication.competition.showJudgeNames),
        )
    }

    fun toRowModel(row: CompetitionResultRow) = row.toModel()

    private fun publishedRounds(
        rows: List<CompetitionResultRow>,
        brewerId: java.util.UUID?,
        shared: Set<JudgingCategory>,
        showNames: Boolean,
    ): List<PublishedRoundResults> {
        val grouped =
            rows
                .flatMap { row ->
                    row.reviews.mapNotNull { review ->
                        val name = review.roundName ?: return@mapNotNull null
                        val key = RoundKey(review.roundId?.toString() ?: "legacy:$name", name, review.roundStage)
                        key to (row to review)
                    }
                }.groupBy({ it.first }, { it.second })
        return grouped.entries.sortedWith(compareBy({ it.key.stage }, { it.key.name }, { it.key.id })).map { (round, pairs) ->
            val byEntry = pairs.groupBy({ it.first }, { it.second })
            val scores =
                byEntry
                    .map { (row, reviews) -> row to Score(reviews) }
                    .sortedWith(compareByDescending<Pair<CompetitionResultRow, Score>> { it.second }.thenBy { it.first.entryId })
            var rank = 0
            val results =
                scores.mapIndexed { index, (row, score) ->
                    if (index == 0 || score.compareTo(scores[index - 1].second) != 0) rank = index + 1
                    row.toModel().copy(rank = rank, averageScore = score.average(), reviewCount = score.count, judgingStage = round.stage)
                }
            val mine = mutableListOf<OwnBeerResult>()
            val sharedReviews = mutableListOf<OwnBeerResult>()
            scores.forEachIndexed { index, (row, _) ->
                val destination =
                    when {
                        row.brewerId == brewerId -> mine
                        row.category() in shared -> sharedReviews
                        else -> null
                    }
                        ?: return@forEachIndexed
                destination +=
                    OwnBeerResult(results[index], byEntry.getValue(row).mapIndexed { i, review -> review.toModel(showNames, i + 1) })
            }
            PublishedRoundResults(round.id, round.name, round.stage, results, mine, sharedReviews)
        }
    }

    private fun PublishedReview.toModel(
        showNames: Boolean,
        fallback: Int,
    ) = PublishedJudgeReview(
        score,
        feedback,
        roundName,
        sheet,
        sheet?.date ?: reviewDate,
        judgeLabel(showNames, fallback) { no.bryggerkonkurranse.configuration.backendText("backendPdfAnonymous", "number" to it) },
    )

    private fun CompetitionResultRow.category() = JudgingCategory(style.versionId, style.categoryNumber)

    private fun CompetitionResultRow.toModel() =
        RankedBeerResult(entryId, placing, entryName, style.toModel(), averageScore, reviewCount, judgingStage, breweryName)

    private data class RoundKey(
        val id: String,
        val name: String,
        val stage: JudgingStage?,
    )

    private class Score(
        reviews: List<PublishedReview>,
    ) : Comparable<Score> {
        val count = reviews.size
        private val total = reviews.sumOf { it.score.toLong() }

        override fun compareTo(other: Score) = (total * other.count).compareTo(other.total * count)

        fun average(): Double = ((total * 100 + count / 2) / count) / 100.0
    }
}
