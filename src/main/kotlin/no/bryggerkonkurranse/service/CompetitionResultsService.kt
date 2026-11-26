package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.CompetitionResultPublication
import no.bryggerkonkurranse.entity.CompetitionResultRow
import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.model.CompetitionResultsPreview
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OwnBeerResult
import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.model.PublishedJudgeReview
import no.bryggerkonkurranse.model.RankedBeerResult
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.util.UUID
import java.util.Locale

@Service
@Transactional(readOnly = true)
class CompetitionResultsService(
    private val competitionService: CompetitionService,
    private val entries: BeerEntryRepository,
    private val publications: CompetitionResultRepository,
    private val users: UserRepository,
    private val judgingPlan: JudgingPlanRepository,
    private val judgeSheetPdf: JudgeSheetPdf,
) {
    fun getPublished(competitionId: UUID, actorId: UUID): PublishedCompetitionResults {
        competitionService.visibleCompetition(competitionId, actorId)
        val publication = publications.findByCompetitionId(competitionId)
        if (publication == null) {
            return PublishedCompetitionResults(null, emptyList(), 0, emptyList())
        }

        val isBrewer = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
            .roles.contains(Role.BREWER)
        return publication.toModel(actorId.takeIf { isBrewer })
    }

    fun downloadJudgeSheets(competitionId: UUID, entryId: UUID, actorId: UUID, locale: Locale): ByteArray {
        val actor = users.findById(actorId).orElseThrow { ResponseStatusException(HttpStatus.UNAUTHORIZED) }
        if (Role.BREWER !in actor.roles) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val publication = publications.findByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val row = publication.rows.firstOrNull { it.entryId == entryId && it.brewerId == actorId && !it.disqualified }
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val reviews = row.reviews.filter { it.sheet != null }
        if (reviews.isEmpty()) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return judgeSheetPdf.render(publication.competition.name, listOf(JudgeSheetGroup(entryId, row.style, reviews)), locale)
    }

    fun downloadCompetitionJudgeSheets(competitionId: UUID, actorId: UUID, locale: Locale): ByteArray {
        val competition = competitionService.manageableCompetition(competitionId, actorId, lock = false)
        val publication = publications.findByCompetitionId(competitionId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val groups = publication.rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId })).mapNotNull { row ->
            val reviews = row.reviews.filter { it.sheet != null }
            if (reviews.isEmpty()) null else JudgeSheetGroup(row.entryId, row.style, reviews)
        }
        if (groups.isEmpty()) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return judgeSheetPdf.render(competition.name, groups, locale)
    }

    fun preview(competitionId: UUID, actorId: UUID): CompetitionResultsPreview {
        competitionService.manageableCompetition(competitionId, actorId, lock = false)
        val ranking = rank(competitionId)
        return CompetitionResultsPreview(ranking.ranked.map { it.toModel() }, ranking.unscored, ranking.pending)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun publish(competitionId: UUID, actorId: UUID) {
        val competition = competitionService.manageableCompetition(competitionId, actorId)
        val ranking = rank(competitionId)
        if (ranking.ranked.isEmpty()) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendCompletedReviewRequired"))
        }

        val now = Instant.now()
        val publication = publications.findByCompetitionId(competitionId)
            ?: CompetitionResultPublication(competition, now, ranking.unscored)

        // Clear the previous edition before reusing its entry IDs within the publication.
        if (publication.id != null) {
            publication.rows.clear()
            publications.flush()
        }
        publication.publishedAt = now
        publication.unscoredEntries = ranking.unscored
        publication.rows.addAll(ranking.ranked.map { ranked ->
            val entry = ranked.scored.entry
            CompetitionResultRow(
                publication, checkNotNull(entry.id), checkNotNull(entry.brewer.id), ranked.position, entry.name,
                ranked.scored.displayAverage(), ranked.scored.rankingReviews.size, entry.style, ranked.scored.stage,
                entry.brewer.breweryDisplayName(),
            ).apply { reviews.addAll(ranked.scored.reviews) }
        })
        publications.saveAndFlush(publication)
    }

    private fun rank(competitionId: UUID): Ranking {
        val rounds = judgingPlan.rounds(competitionId).associateBy { it.id }
        val allBeers = entries.findAllForResultsByCompetitionId(competitionId)
        val beers = allBeers.filter { it.disqualificationComment == null }
        val eligibility = JudgingEligibility(allBeers, rounds.values.toList())
        val sorted = beers.mapNotNull { beer ->
            val completed = beer.judgingAssignments.filter { assignment ->
                assignment.score != null && (assignment.roundId == null || rounds[assignment.roundId]?.closed == true) &&
                        !eligibility.ineligibleForAssignment(checkNotNull(beer.id), assignment.roundId, checkNotNull(assignment.judge.id))
            }.sortedBy { it.id }
            if (completed.isEmpty()) return@mapNotNull null

            val stage = completed.mapNotNull { rounds[it.roundId]?.stage }.maxOrNull()
            val reviews = completed.map { PublishedReview(checkNotNull(it.score), it.feedback, rounds[it.roundId]?.name, it.sheet, it.reviewDate) }
            val rankingReviews = completed.zip(reviews).filter { (assignment, _) ->
                rounds[assignment.roundId]?.stage == stage
            }.map { it.second }
            ScoredBeer(beer, stage, reviews, rankingReviews)
        }.sortedWith { first, second ->
            second.compareRank(first).takeIf { it != 0 } ?: checkNotNull(first.entry.id).compareTo(second.entry.id)
        }

        var position = 0
        val ranked = sorted.mapIndexed { index, scored ->
            if (index == 0 || scored.compareRank(sorted[index - 1]) != 0) position = index + 1
            RankedBeer(position, scored)
        }
        return Ranking(ranked, beers.size - sorted.size, beers.sumOf { beer -> beer.judgingAssignments.count { it.score == null } })
    }

    private fun CompetitionResultPublication.toModel(brewerId: UUID?): PublishedCompetitionResults {
        val ordered = rows.filterNot { it.disqualified }.sortedWith(compareBy({ it.placing }, { it.entryId }))
        var placing = 0
        val results = ordered.mapIndexed { index, row ->
            if (index == 0 || ordered[index - 1].placing != row.placing) placing = index + 1
            row.toModel().copy(rank = placing)
        }
        val resultsById = results.associateBy { it.entryId }
        return PublishedCompetitionResults(
            publishedAt, results, unscoredEntries,
            if (brewerId == null) emptyList() else ordered.filter { it.brewerId == brewerId }.map { row ->
                OwnBeerResult(resultsById.getValue(row.entryId), row.reviews.map { PublishedJudgeReview(it.score, it.feedback, it.roundName, it.sheet, it.sheet?.date ?: it.reviewDate) })
            },
            hasJudgeSheets = ordered.any { row -> row.reviews.any { it.sheet != null } },
        )
    }

    private fun CompetitionResultRow.toModel() =
        RankedBeerResult(entryId, placing, entryName, style.toModel(), averageScore, reviewCount, judgingStage, breweryName)

    private data class Ranking(val ranked: List<RankedBeer>, val unscored: Int, val pending: Int)

    private data class RankedBeer(val position: Int, val scored: ScoredBeer) {
        fun toModel() = RankedBeerResult(
            checkNotNull(scored.entry.id), position, scored.entry.name, scored.entry.style.toModel(),
            scored.displayAverage(), scored.rankingReviews.size, scored.stage, scored.entry.brewer.breweryDisplayName(),
        )
    }

    private data class ScoredBeer(
        val entry: BeerEntry,
        val stage: JudgingStage?,
        val reviews: List<PublishedReview>,
        val rankingReviews: List<PublishedReview>,
    ) {
        val total: Long = rankingReviews.sumOf { it.score.toLong() }

        // Stage takes precedence, then the exact average. Round only the displayed score.
        fun compareRank(other: ScoredBeer): Int {
            val stageOrder = (stage?.ordinal ?: -1).compareTo(other.stage?.ordinal ?: -1)
            if (stageOrder != 0) return stageOrder
            return (total * other.rankingReviews.size).compareTo(other.total * rankingReviews.size)
        }

        fun displayAverage(): BigDecimal =
            BigDecimal.valueOf(total).divide(BigDecimal.valueOf(rankingReviews.size.toLong()), 2, RoundingMode.HALF_UP)
    }
}
