package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OwnBeerResult
import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.model.PublishedJudgeReview
import no.bryggerkonkurranse.model.PublishedRoundResults
import no.bryggerkonkurranse.model.RankedBeerResult
import no.bryggerkonkurranse.service.JudgingCategory
import no.bryggerkonkurranse.service.judgeLabel
import no.bryggerkonkurranse.service.toModel
import org.springframework.stereotype.Component

@Component
class PublishedResultsMapper {
    fun toModel(
        publication: CompetitionResultPublication,
        brewerId: java.util.UUID?,
        sharedCategories: Set<JudgingCategory>,
        includeResults: Boolean = true,
    ): PublishedCompetitionResults {
        val rows = publication.rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId }))
        val results =
            if (includeResults) {
                var placing = 0
                rows.mapIndexed { index, row ->
                    if (index == 0 || rows[index - 1].placing != row.placing) placing = index + 1
                    row.toModel().copy(rank = placing)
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
                publishedRounds(
                    rows = rows,
                    brewerId = brewerId,
                    shared = sharedCategories,
                    showNames = publication.competition.showJudgeNames,
                    includeResults = includeResults,
                ),
        )
    }

    private fun publishedRounds(
        rows: List<CompetitionResultRow>,
        brewerId: java.util.UUID?,
        shared: Set<JudgingCategory>,
        showNames: Boolean,
        includeResults: Boolean,
    ): List<PublishedRoundResults> {
        val grouped =
            rows
                .flatMap { row ->
                    row.reviews.mapNotNull { review ->
                        val name = review.roundName ?: return@mapNotNull null
                        val key = RoundKey(id = review.roundId?.toString() ?: "legacy:$name", name = name, stage = review.roundStage)
                        key to (row to review)
                    }
                }.groupBy({ it.first }, { it.second })
        return grouped.entries.sortedWith(compareBy({ it.key.stage }, { it.key.name }, { it.key.id })).map { [round, pairs] ->
            val byEntry = pairs.groupBy({ it.first }, { it.second })
            val scores =
                byEntry
                    .map { [row, reviews] -> row to Score(reviews) }
                    .sortedWith(compareByDescending<Pair<CompetitionResultRow, Score>> { it.second }.thenBy { it.first.entryId })
            var rank = 0
            val includeRoundResults = includeResults || round.id.startsWith("legacy:")
            val rankedResults = ArrayList<RankedBeerResult>(if (includeRoundResults) scores.size else 0)
            val mine = mutableListOf<OwnBeerResult>()
            val sharedReviews = mutableListOf<OwnBeerResult>()
            scores.forEachIndexed { index, [row, score] ->
                if (index == 0 || score.compareTo(scores[index - 1].second) != 0) rank = index + 1
                val destination =
                    when {
                        row.brewerId == brewerId -> mine
                        row.category() in shared -> sharedReviews
                        else -> null
                    }
                val rankedResult =
                    if (includeRoundResults || destination != null) {
                        row.toModel().copy(
                            rank = rank,
                            averageScore = score.average(),
                            reviewCount = score.count,
                            judgingStage = round.stage,
                        )
                    } else {
                        null
                    }
                if (includeRoundResults) rankedResults += checkNotNull(rankedResult)
                if (destination == null) return@forEachIndexed
                destination +=
                    OwnBeerResult(
                        result = checkNotNull(rankedResult),
                        reviews = byEntry.getValue(row).mapIndexed { i, review -> review.toModel(showNames = showNames, fallback = i + 1) },
                    )
            }
            PublishedRoundResults(
                id = round.id,
                name = round.name,
                stage = round.stage,
                results = if (includeRoundResults) rankedResults else emptyList(),
                myResults = mine,
                categoryReviews = sharedReviews,
                resultCount = scores.size,
            )
        }
    }

    private fun PublishedReview.toModel(
        showNames: Boolean,
        fallback: Int,
    ) = PublishedJudgeReview(
        score = score,
        feedback = feedback,
        roundName = roundName,
        sheet = sheet,
        date = sheet?.date ?: reviewDate,
        judgeLabel =
            judgeLabel(showJudgeNames = showNames, fallbackNumber = fallback) {
                no.bryggerkonkurranse.configuration.backendText("backendPdfAnonymous", "number" to it)
            },
    )

    private fun CompetitionResultRow.category() = JudgingCategory(versionId = style.versionId, number = style.categoryNumber)

    private fun CompetitionResultRow.toModel() =
        RankedBeerResult(
            entryId = entryId,
            rank = placing,
            name = entryName,
            style = style.toModel(),
            averageScore = averageScore,
            reviewCount = reviewCount,
            judgingStage = judgingStage,
            breweryName = breweryName,
        )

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
