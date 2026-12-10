package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.ClosedRoundResults
import no.bryggerkonkurranse.model.CompetitionResultsPreview
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OwnBeerResult
import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.model.PublishedJudgeReview
import no.bryggerkonkurranse.model.PublishedRoundResults
import no.bryggerkonkurranse.model.RankedBeerResult
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.model.RoundResultsPreview
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.Locale
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CompetitionResultsService(
    private val competitionService: CompetitionService,
    private val entries: BeerEntryRepository,
    private val publications: CompetitionResultRepository,
    private val users: UserRepository,
    private val judgingPlan: JudgingPlanRepository,
    private val judgeSheetPdf: JudgeSheetPdf,
    private val reportPdf: CompetitionReportPdf,
    private val reportCsv: CompetitionReportCsv,
) {
    fun competitionReport(competitionId: UUID, actorId: UUID): CompetitionReportData {
        val competition = competitionService.manageableCompetition(competitionId, actorId, lock = false)
        val publication = publications.findByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val visibleRows = publication.rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId }))
        val result = publication.toModel(null, emptySet())
        val reviews = visibleRows.associate { row ->
            row.entryId.toString() to row.reviews.mapIndexed { index, (val score, val feedback, val roundName) ->
                CompetitionReportReview(roundName ?: backendText("backendReportReviewFallback", "number" to "${index + 1}"), score, feedback.orEmpty())
            }
        }
        return CompetitionReportData(competition.name, result, reviews)
    }

    fun downloadCompetitionReport(competitionId: UUID, actorId: UUID, locale: Locale): ByteArray {
        (val name, val results, val reviews) = competitionReport(competitionId, actorId)
        return reportPdf.render(name, results, reviews, locale)
    }

    fun competitionReportCsv(competitionId: UUID, actorId: UUID): ByteArray {
        return reportCsv.render(competitionReport(competitionId, actorId))
    }
    fun getPublished(
        competitionId: UUID,
        actorId: UUID,
    ): PublishedCompetitionResults {
        val competition = competitionService.visibleCompetition(competitionId, actorId)
        val publication = publications.findByCompetitionId(competitionId)
        val isBrewer =
            users
                .findById(actorId)
                .orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
                .roles
                .contains(Role.BREWER)
        val brewerId = actorId.takeIf { isBrewer }
        val categories = brewerId?.let { entrantCategories(competitionId, it) }.orEmpty()
        val sharedCategories = categories.takeIf { competition.shareCategoryReviews }.orEmpty()
        val published =
            publication?.toModel(brewerId, sharedCategories)
                ?: PublishedCompetitionResults(null, emptyList(), 0)
        return if (brewerId == null || categories.isEmpty()) {
            published
        } else {
            published.copy(
                closedRounds =
                    closedRoundResults(
                        competitionId,
                        brewerId,
                        categories,
                        competition.shareCategoryReviews,
                        competition.showJudgeNames,
                        published.publishedRounds.map { it.id }.toSet(),
                    ),
            )
        }
    }

    private fun entrantCategories(
        competitionId: UUID,
        brewerId: UUID,
    ): Set<JudgingCategory> =
        entries
            .findAllByCompetitionIdAndBrewerIdOrderByNameAscIdAsc(competitionId, brewerId)
            .map { it.catalogStyle.category() }
            .toSet()

    private fun closedRoundResults(
        competitionId: UUID,
        brewerId: UUID,
        categories: Set<JudgingCategory>,
        shareCategoryReviews: Boolean,
        showJudgeNames: Boolean,
        publishedRoundIds: Set<String>,
    ): List<ClosedRoundResults> {
        val rounds = judgingPlan.rounds(competitionId)
        val unpublishedClosedRounds = rounds.filter { (val id, val closed) -> closed && id.toString() !in publishedRoundIds }
        if (unpublishedClosedRounds.isEmpty()) return emptyList()
        val beers = entries.findAllForResultsByCompetitionId(competitionId)
        val eligibility = JudgingEligibility(beers, rounds)
        val activeBeers = beers.filter { it.disqualificationComment == null }
        val visibleBeers = activeBeers.filter { it.catalogStyle.category() in categories }
        val judgeNumbers = judgingPlan.judgeNumbers(competitionId)

        return unpublishedClosedRounds.mapNotNull { round ->
            val eligibleBeers = if (round.stage == JudgingStage.OVERALL_FINAL) activeBeers else visibleBeers
            val ranked = rankedBeers(scoreRound(round, eligibleBeers, eligibility, judgeNumbers))
            if (ranked.isEmpty()) return@mapNotNull null
            val [own, other] = ranked.partition { it.scored.entry.brewer.id == brewerId }
            ClosedRoundResults(
                round.id,
                round.name,
                round.stage,
                ranked.map { it.toModel() },
                own.map { it.withReviews(showJudgeNames) },
                if (shareCategoryReviews) {
                    other
                        .filter {
                            it.scored.entry.catalogStyle
                                .category() in categories
                        }.map { it.withReviews(showJudgeNames) }
                } else {
                    emptyList()
                },
            )
        }
    }

    fun downloadClosedRoundJudgeSheets(
        competitionId: UUID,
        roundId: UUID,
        entryId: UUID,
        actorId: UUID,
        locale: Locale,
    ): ByteArray {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        val notFound = ResponseStatusException(HttpStatus.NOT_FOUND)
        if (Role.BREWER !in actor.roles) throw notFound
        val entry =
            entries
                .findByIdAndCompetitionId(entryId, competitionId)
                ?.takeIf { it.disqualificationComment == null } ?: throw notFound
        if (entry.brewer.id != actorId && (
                !entry.competition.shareCategoryReviews ||
                    entry.catalogStyle.category() !in entrantCategories(competitionId, actorId)
            )
        ) {
            throw notFound
        }
        val rounds = judgingPlan.rounds(competitionId)
        val round = rounds.firstOrNull { (val id, val closed) -> id == roundId && closed } ?: throw notFound
        val eligibility = JudgingEligibility(entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds)
        val judgeNumbers = judgingPlan.judgeNumbers(competitionId)
        val reviews =
            entry.judgingAssignments
                .filter {
                    it.roundId == roundId && it.score != null && it.sheet != null &&
                        !eligibility.ineligibleForAssignment(entryId, roundId, checkNotNull(it.judge.id))
                }.sortedBy { it.id }
                .map { it.toPublishedReview(round, judgeNumbers) }
        if (reviews.isEmpty()) throw notFound
        return judgeSheetPdf.render(
            entry.competition.name,
            listOf(JudgeSheetGroup(entryId, entry.style, reviews, entry.competition.showJudgeNames)),
            locale,
        )
    }

    fun downloadJudgeSheets(
        competitionId: UUID,
        entryId: UUID,
        actorId: UUID,
        locale: Locale,
        roundId: String? = null,
    ): ByteArray {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        if (Role.BREWER !in actor.roles) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val publication = publications.findByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val row =
            publication.rows.firstOrNull { it.entryId == entryId && !it.disqualified }
                ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (row.brewerId != actorId && (
                !publication.competition.shareCategoryReviews ||
                    row.category() !in entrantCategories(competitionId, actorId)
            )
        ) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND)
        }
        val reviews = row.reviews.filter { it.sheet != null && (roundId == null || it.publishedRoundId() == roundId) }
        if (reviews.isEmpty()) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return judgeSheetPdf.render(
            publication.competition.name,
            listOf(JudgeSheetGroup(entryId, row.style, reviews, publication.competition.showJudgeNames)),
            locale,
        )
    }

    fun downloadCompetitionJudgeSheets(
        competitionId: UUID,
        actorId: UUID,
        locale: Locale,
    ): ByteArray {
        val competition = competitionService.manageableCompetition(competitionId, actorId, lock = false)
        val publication = publications.findByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val groups =
            publication.rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId })).mapNotNull { row ->
                val reviews = row.reviews.filter { it.sheet != null }
                if (reviews.isEmpty()) null else JudgeSheetGroup(row.entryId, row.style, reviews, competition.showJudgeNames)
            }
        if (groups.isEmpty()) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return judgeSheetPdf.render(competition.name, groups, locale)
    }

    fun preview(
        competitionId: UUID,
        actorId: UUID,
    ): CompetitionResultsPreview {
        competitionService.manageableCompetition(competitionId, actorId, lock = false)
        val rounds = judgingPlan.rounds(competitionId)
        val beers = entries.findAllForResultsByCompetitionId(competitionId)
        val eligibility = JudgingEligibility(beers, rounds)
        (val ranked, val unscored, val pending) = rank(rounds, beers, eligibility, emptyMap())
        val activeBeers = beers.filter { it.disqualificationComment == null }
        return CompetitionResultsPreview(
            ranked.map { it.toModel() },
            unscored,
            pending,
            rounds.map { round ->
                RoundResultsPreview(
                    round.id,
                    round.name,
                    round.stage,
                    round.closed,
                    rankedBeers(scoreRound(round, activeBeers, eligibility, emptyMap())).map { it.toModel() },
                )
            },
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun publish(
        competitionId: UUID,
        actorId: UUID,
    ) {
        val competition = competitionService.manageableCompetition(competitionId, actorId)
        competitionService.requireStatus(competitionId, CompetitionStatus.JUDGING)
        val rounds = judgingPlan.rounds(competitionId)
        val beers = entries.findAllForResultsByCompetitionId(competitionId)
        (val ranked, val unscored) = rank(rounds, beers, JudgingEligibility(beers, rounds), judgingPlan.judgeNumbers(competitionId))
        if (ranked.isEmpty()) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompletedReviewRequired"))
        }

        val now = Instant.now()
        val publication =
            publications.findByCompetitionId(competitionId)
                ?: CompetitionResultPublication(competition, now, unscored)

        // Clear the previous edition before reusing its entry IDs within the publication.
        if (publication.id != null) {
            publication.rows.clear()
            publications.flush()
        }
        publication.publishedAt = now
        publication.unscoredEntries = unscored
        publication.rows.addAll(
            ranked.map { (val position, val scored) ->
                val entry = scored.entry
                CompetitionResultRow(
                    publication,
                    checkNotNull(entry.id),
                    checkNotNull(entry.brewer.id),
                    position,
                    entry.name,
                    scored.displayAverage(),
                    scored.rankingReviews.size,
                    entry.style,
                    scored.stage,
                    entry.brewer.breweryDisplayName(),
                ).apply { reviews.addAll(scored.reviews) }
            },
        )
        publications.saveAndFlush(publication)
    }

    private fun scoreRound(
        round: JudgingRound,
        beers: List<BeerEntry>,
        eligibility: JudgingEligibility,
        judgeNumbers: Map<UUID, Int>,
    ): List<ScoredBeer> {
        val assignmentsByEntry = assignmentsByEntry(beers)
        return beers.mapNotNull { beer ->
            val reviews =
                assignmentsByEntry[checkNotNull(beer.id)]
                    .orEmpty()
                    .filter {
                        it.roundId == round.id && it.score != null &&
                            !eligibility.ineligibleForAssignment(checkNotNull(beer.id), round.id, checkNotNull(it.judge.id))
                    }.map { it.toPublishedReview(round, judgeNumbers) }
            if (reviews.isEmpty()) null else ScoredBeer(beer, round.stage, reviews, reviews)
        }
    }

    private fun rank(
        judgingRounds: List<JudgingRound>,
        allBeers: List<BeerEntry>,
        eligibility: JudgingEligibility,
        judgeNumbers: Map<UUID, Int>,
    ): Ranking {
        val rounds = judgingRounds.associateBy { it.id }
        val assignmentsByEntry = assignmentsByEntry(allBeers)
        val beers = allBeers.filter { it.disqualificationComment == null }
        val scoredBeers =
            beers.mapNotNull { beer ->
                val assignments = assignmentsByEntry[checkNotNull(beer.id)].orEmpty()
                val completed =
                    assignments.filter { assignment ->
                        assignment.score != null && rounds[assignment.roundId]?.closed == true &&
                            !eligibility.ineligibleForAssignment(
                                checkNotNull(beer.id),
                                assignment.roundId,
                                checkNotNull(assignment.judge.id),
                            )
                    }
                if (completed.isEmpty()) return@mapNotNull null

                val stage = completed.mapNotNull { rounds[it.roundId]?.stage }.maxOrNull()
                val reviews = completed.map { it.toPublishedReview(rounds.getValue(it.roundId), judgeNumbers) }
                val rankingReviews =
                    completed
                        .zip(reviews)
                        .filter { [assignment, _] ->
                            rounds[assignment.roundId]?.stage == stage
                        }.map { it.second }
                ScoredBeer(beer, stage, reviews, rankingReviews)
            }
        return Ranking(
            rankedBeers(scoredBeers),
            beers.size - scoredBeers.size,
            beers.sumOf { beer -> assignmentsByEntry[checkNotNull(beer.id)].orEmpty().count { it.score == null } },
        )
    }

    private fun assignmentsByEntry(beers: List<BeerEntry>) =
        beers.associate { beer ->
            checkNotNull(beer.id) to beer.judgingAssignments.sortedBy { it.id }
        }

    private fun rankedBeers(beers: List<ScoredBeer>): List<RankedBeer> {
        val sorted =
            beers.sortedWith { first, second ->
                second.compareRank(first).takeIf { it != 0 } ?: checkNotNull(first.entry.id).compareTo(second.entry.id)
            }
        var position = 0
        return sorted.mapIndexed { index, scored ->
            if (index == 0 || scored.compareRank(sorted[index - 1]) != 0) position = index + 1
            RankedBeer(position, scored)
        }
    }

    private fun RankedBeer.withReviews(showJudgeNames: Boolean) =
        OwnBeerResult(toModel(), scored.reviews.mapIndexed { index, review -> review.toModel(showJudgeNames, index + 1) })

    private fun JudgingAssignment.toPublishedReview(
        round: JudgingRound,
        judgeNumbers: Map<UUID, Int>,
    ) = PublishedReview(
        checkNotNull(score),
        feedback,
        round.name,
        sheet,
        reviewDate,
        round.id,
        round.stage,
        judge.displayName,
        judgeNumbers[judge.id],
    )

    private fun PublishedReview.toModel(
        showJudgeNames: Boolean,
        fallbackNumber: Int,
    ) = PublishedJudgeReview(
        score,
        feedback,
        roundName,
        sheet,
        sheet?.date ?: reviewDate,
        judgeLabel(showJudgeNames, fallbackNumber) { backendText("backendPdfAnonymous", "number" to it) },
    )

    private fun CompetitionResultPublication.toModel(
        brewerId: UUID?,
        sharedCategories: Set<JudgingCategory>,
    ): PublishedCompetitionResults {
        val ordered = rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId }))
        var placing = 0
        val results =
            ordered.mapIndexed { index, row ->
                if (index == 0 || ordered[index - 1].placing != row.placing) placing = index + 1
                row.toModel().copy(rank = placing)
            }
        return PublishedCompetitionResults(
            publishedAt,
            results,
            unscoredEntries,
            ownEntryIds = ordered.filter { it.brewerId == brewerId }.map { it.entryId },
            hasJudgeSheets = ordered.any { row -> row.reviews.any { it.sheet != null } },
            publishedRounds = publishedRoundResults(ordered, brewerId, sharedCategories, competition.showJudgeNames),
        )
    }

    private fun publishedRoundResults(
        rows: List<CompetitionResultRow>,
        brewerId: UUID?,
        sharedCategories: Set<JudgingCategory>,
        showJudgeNames: Boolean,
    ): List<PublishedRoundResults> {
        val reviewsByRound =
            rows
                .flatMap { row ->
                    row.reviews.mapNotNull { review ->
                        val name = review.roundName ?: return@mapNotNull null
                        val key = PublishedRoundKey(checkNotNull(review.publishedRoundId()), name, review.roundStage)
                        key to (row to review)
                    }
                }.groupBy({ it.first }, { it.second })
        return reviewsByRound.entries.sortedWith(compareBy({ it.key.stage }, { it.key.name }, { it.key.id })).map { [round, reviews] ->
            val reviewsByEntry = reviews.groupBy({ it.first }, { it.second })
            val scores =
                reviewsByEntry
                    .map { [row, entryReviews] -> row to ReviewScore(entryReviews) }
                    .sortedWith(compareByDescending<Pair<CompetitionResultRow, ReviewScore>> { it.second }.thenBy { it.first.entryId })
            var position = 0
            val results =
                scores.mapIndexed { index, [row, score] ->
                    if (index == 0 || score.compareTo(scores[index - 1].second) != 0) position = index + 1
                    row.toModel().copy(
                        rank = position,
                        averageScore = score.displayAverage(),
                        reviewCount = score.count,
                        judgingStage = round.stage,
                    )
                }
            val myResults = mutableListOf<OwnBeerResult>()
            val categoryReviews = mutableListOf<OwnBeerResult>()
            for ([index, rowAndScore] in scores.withIndex()) {
                val row = rowAndScore.first
                val destination =
                    when {
                        row.brewerId == brewerId -> myResults
                        row.category() in sharedCategories -> categoryReviews
                        else -> continue
                    }
                destination +=
                    OwnBeerResult(
                        results[index],
                        reviewsByEntry.getValue(row).mapIndexed { reviewIndex, review ->
                            review.toModel(showJudgeNames, reviewIndex + 1)
                        },
                    )
            }
            PublishedRoundResults(round.id, round.name, round.stage, results, myResults, categoryReviews)
        }
    }

    private fun PublishedReview.publishedRoundId() = roundId?.toString() ?: roundName?.let { "legacy:$it" }

    private data class PublishedRoundKey(
        val id: String,
        val name: String,
        val stage: JudgingStage?,
    )

    private fun CompetitionResultRow.category() = JudgingCategory(style.versionId, style.categoryNumber)

    private fun CompetitionResultRow.toModel() =
        RankedBeerResult(entryId, placing, entryName, style.toModel(), averageScore, reviewCount, judgingStage, breweryName)

    private data class Ranking(
        val ranked: List<RankedBeer>,
        val unscored: Int,
        val pending: Int,
    )

    private data class RankedBeer(
        val position: Int,
        val scored: ScoredBeer,
    ) {
        fun toModel() =
            RankedBeerResult(
                checkNotNull(scored.entry.id),
                position,
                scored.entry.name,
                scored.entry.style.toModel(),
                scored.displayAverage(),
                scored.rankingReviews.size,
                scored.stage,
                scored.entry.brewer.breweryDisplayName(),
            )
    }

    private data class ScoredBeer(
        val entry: BeerEntry,
        val stage: JudgingStage?,
        val reviews: List<PublishedReview>,
        val rankingReviews: List<PublishedReview>,
    ) {
        private val score = ReviewScore(rankingReviews)

        fun compareRank(other: ScoredBeer): Int {
            val stageOrder = (stage?.ordinal ?: -1).compareTo(other.stage?.ordinal ?: -1)
            return if (stageOrder != 0) stageOrder else score.compareTo(other.score)
        }

        fun displayAverage(): Double = score.displayAverage()
    }

    private class ReviewScore(
        reviews: List<PublishedReview>,
    ) : Comparable<ReviewScore> {
        val count: Int = reviews.size
        private val total = reviews.sumOf { it.score.toLong() }

        override fun compareTo(other: ReviewScore): Int = (total * other.count).compareTo(other.total * count)

        fun displayAverage(): Double {
            val hundredths = (total * 100 + count / 2) / count
            return hundredths / 100.0
        }
    }
}
