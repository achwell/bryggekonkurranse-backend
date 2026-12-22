package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OwnBeerResult
import no.bryggerkonkurranse.model.PublishedJudgeReview
import no.bryggerkonkurranse.model.PublishedRoundResults
import no.bryggerkonkurranse.model.RankedBeerResult
import no.bryggerkonkurranse.service.JudgingCategory
import no.bryggerkonkurranse.service.ReviewScore
import no.bryggerkonkurranse.service.judgeLabel
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PublishedRoundResultsMapper {
    fun toModels(
        rows: List<CompetitionResultRow>,
        brewerId: UUID?,
        sharedCategories: Set<JudgingCategory>,
        showJudgeNames: Boolean,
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
                    .map { [row, reviews] -> row to ReviewScore(reviews.map { it.score }) }
                    .sortedWith(compareByDescending<Pair<CompetitionResultRow, ReviewScore>> { it.second }.thenBy { it.first.entryId })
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
                        row.category() in sharedCategories -> sharedReviews
                        else -> null
                    }
                val rankedResult =
                    if (includeRoundResults || destination != null) {
                        row.toRankedResult().copy(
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
                        reviews = byEntry.getValue(row).mapIndexed { index1, review -> review.toModel(showJudgeNames, index1 + 1) },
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

    private fun PublishedReview.toModel(showNames: Boolean, fallback: Int) =
        PublishedJudgeReview(
            score = score,
            feedback = feedback,
            roundName = roundName,
            sheet = sheet,
            date = sheet?.date ?: reviewDate,
            judgeLabel = judgeLabel(showJudgeNames = showNames, fallbackNumber = fallback) {
                backendText("backendPdfAnonymous", "number" to it)
            },
        )

    private fun CompetitionResultRow.category() = JudgingCategory(versionId = style.versionId, number = style.categoryNumber)

    private data class RoundKey(
        val id: String,
        val name: String,
        val stage: JudgingStage?,
    )

}
