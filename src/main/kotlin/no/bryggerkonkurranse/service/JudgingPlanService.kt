package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.DisqualificationWrite
import no.bryggerkonkurranse.model.JudgingRoundWrite
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingSiteWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
class JudgingPlanService(
    private val competitionService: CompetitionService,
    private val plan: JudgingPlanRepository,
    private val entries: BeerEntryRepository,
    private val assignments: JudgingAssignmentRepository,
    private val users: UserRepository,
    private val publications: CompetitionResultRepository,
) {
    fun disqualify(competitionId: UUID, actorId: UUID, entryId: UUID, body: DisqualificationWrite) {
        val competition = competitionService.manageableCompetition(competitionId, actorId)
        if (competition.judgingStarted) throw conflict("Diskvalifisering kan bare endres før første runde er opprettet.")
        val entry = entries.findByIdAndCompetitionId(entryId, competitionId) ?: throw notFound()
        val comment = body.comment.trim()
        if (comment.isEmpty()) throw invalid("Begrunn diskvalifiseringen.")
        entry.disqualificationComment = comment
        publications.findByCompetitionId(competitionId)?.rows?.firstOrNull { it.entryId == entryId }?.disqualified = true
    }

    fun reinstate(competitionId: UUID, actorId: UUID, entryId: UUID) {
        val competition = competitionService.manageableCompetition(competitionId, actorId)
        if (competition.judgingStarted) throw conflict("Diskvalifisering kan bare endres før første runde er opprettet.")
        val entry = entries.findByIdAndCompetitionId(entryId, competitionId) ?: throw notFound()
        entry.disqualificationComment = null
        publications.findByCompetitionId(competitionId)?.rows?.firstOrNull { it.entryId == entryId }?.disqualified = false
    }

    fun updateSite(competitionId: UUID, actorId: UUID, siteId: UUID, body: JudgingSiteWrite): JudgingSite {
        competitionService.manageableCompetition(competitionId, actorId)
        val site = plan.sites(competitionId, activeOnly = true).firstOrNull { it.id == siteId } ?: throw notFound()
        val judgeIds = distinctIds(body.judgeIds)
        val valid = users.findAllWithRole(Role.JUDGE).map { it.id }.toSet()
        if (!valid.containsAll(judgeIds)) throw invalid("Velg brukere med rollen JUDGE.")

        val openRounds = plan.rounds(competitionId).filter { it.siteId == siteId && !it.closed }.map { it.id }.toSet()
        val activeJudges = assignments.findAllByEntryCompetitionId(competitionId)
            .filter { it.roundId in openRounds }.map { it.judge.id }.toSet()
        if (!judgeIds.containsAll(activeJudges)) {
            throw conflict("En dommer har en tildeling i en åpen runde på dette dømmestedet.")
        }
        plan.updateSite(siteId, body.name.trim(), judgeIds)
        return site.copy(name = body.name.trim(), judgeIds = judgeIds.toList())
    }

    fun createRound(competitionId: UUID, actorId: UUID, body: JudgingRoundWrite): JudgingRound {
        val competition = competitionService.manageableCompetition(competitionId, actorId)
        plan.syncSites(competitionId)
        val site = plan.sites(competitionId, activeOnly = true).firstOrNull { it.id == body.siteId } ?: throw notFound()
        val chosen = distinctIds(body.entryIds)
        val allEntries = entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId)
        val competitionEntries = allEntries.filter { it.disqualificationComment == null }.associateBy { it.id }
        if (!competitionEntries.keys.containsAll(chosen)) throw invalid("Velg bidrag fra denne konkurransen.")
        val rounds = plan.rounds(competitionId)
        val stages = competition.stages()
        val stageIndex = stages.indexOf(body.stage)
        if (stageIndex < 0) throw invalid("Fasen er ikke valgt for konkurransen.")
        if (rounds.any { it.stage > body.stage }) throw conflict("En senere fase er allerede startet.")
        val current = rounds.filter { it.stage == body.stage }
        if (body.stage == JudgingStage.OVERALL_FINAL && current.isNotEmpty()) {
            throw conflict("Konkurransen har allerede en samlet finale.")
        }
        if (body.stage == JudgingStage.CATEGORY_FINAL && current.any { it.siteId == site.id }) {
            throw conflict("Kategorien har allerede en finale.")
        }
        val alreadyScheduled = current.flatMap { it.entryIds }.toSet()
        if (chosen.any { it in alreadyScheduled }) throw invalid("Bidraget er allerede satt opp i denne fasen.")
        if (body.stage != JudgingStage.OVERALL_FINAL && chosen.any { id ->
                val style = competitionEntries.getValue(id).style
                style.versionId != site.versionId || style.categoryNumber != site.categoryNumber
            }
        ) {
            throw invalid("Velg bidrag fra dømmestedets kategori.")
        }

        if (stageIndex == 0 && body.stage != JudgingStage.PRELIMINARY) {
            val required = competitionEntries.filterValues { entry ->
                body.stage == JudgingStage.OVERALL_FINAL ||
                    (entry.style.versionId == site.versionId && entry.style.categoryNumber == site.categoryNumber)
            }.keys
            if (chosen != required) throw invalid("Alle bidrag må delta i den første finalefasen.")
        } else if (stageIndex > 0) {
            val first = rounds.filter { it.stage == stages.first() }
            val previous = rounds.filter { it.stage == stages[stageIndex - 1] }
            if (previous.isEmpty() || rounds.any { it.stage < body.stage && !it.closed } ||
                !first.flatMap { it.entryIds }.toSet().containsAll(competitionEntries.keys)
            ) {
                throw conflict("Alle bidrag må ha fullført forrige fase før neste fase opprettes.")
            }
            if (stageIndex > 1) {
                val priorSites = rounds.filter { it.stage == stages[stageIndex - 2] }.map { it.siteId }.toSet()
                if (!previous.map { it.siteId }.toSet().containsAll(priorSites)) {
                    throw conflict("Alle kategorier må ha fullført forrige fase.")
                }
            }
            val eligible = previous.flatMap { it.entryIds }.filter { it in competitionEntries }.toSet()
            if (!eligible.containsAll(chosen)) throw invalid("Velg bidrag som har fullført forrige fase.")
            val reviews = assignments.findAllByEntryCompetitionId(competitionId)
            val eligibility = JudgingEligibility(allEntries, rounds)
            val previousIds = previous.map { it.id }.toSet()
            val scored = reviews.filter {
                it.roundId in previousIds && it.score != null &&
                    !eligibility.ineligibleForAssignment(checkNotNull(it.entry.id), it.roundId, checkNotNull(it.judge.id))
            }.map { it.entry.id }.toSet()
            if (!scored.containsAll(eligible)) throw conflict("Alle bidrag i forrige fase må ha gyldige poeng.")
        }
        competition.judgingStarted = true
        return JudgingRound(UUID.randomUUID(), site.id, body.stage, body.name.trim(), false, chosen.toList())
            .also(plan::insertRound)
    }

    fun deleteRound(competitionId: UUID, actorId: UUID, roundId: UUID) {
        competitionService.manageableCompetition(competitionId, actorId)
        val round = plan.rounds(competitionId).firstOrNull { it.id == roundId } ?: throw notFound()
        if (round.closed || assignments.findAllByEntryCompetitionId(competitionId)
                .any { it.roundId == round.id && it.score != null }
        ) {
            throw conflict("Bare åpne runder uten registrerte poeng kan slettes.")
        }
        plan.deleteRound(roundId)
        plan.syncSites(competitionId)
    }

    fun closeRound(competitionId: UUID, actorId: UUID, roundId: UUID) {
        competitionService.manageableCompetition(competitionId, actorId)
        val rounds = plan.rounds(competitionId)
        val round = rounds.firstOrNull { it.id == roundId } ?: throw notFound()
        if (round.closed) return
        val reviews = assignments.findAllByEntryCompetitionId(competitionId).filter { it.roundId == round.id }
        val activeEntryIds = round.entryIds.filter { id ->
            entries.findByIdAndCompetitionId(id, competitionId)?.disqualificationComment == null
        }
        val activeReviews = reviews.filter { it.entry.disqualificationComment == null }
        if (activeReviews.any { it.score == null } || !activeReviews.map { it.entry.id }.toSet().containsAll(activeEntryIds)) {
            throw conflict("Alle bidrag må ha poeng, og alle tildelinger må være ferdige før runden lukkes.")
        }
        val eligibility = JudgingEligibility(entries.findAllByCompetitionIdOrderByNameAscIdAsc(competitionId), rounds)
        if (activeReviews.any { eligibility.ineligibleForAssignment(checkNotNull(it.entry.id), roundId, checkNotNull(it.judge.id)) }) {
            throw conflict("Fjern tildelinger til inhabile dommere før runden lukkes.")
        }
        plan.closeRound(roundId)
    }

    private fun distinctIds(ids: List<UUID?>): Set<UUID> =
        ids.filterNotNull().toSet().also {
            if (it.size != ids.size) throw invalid("Velg hver oppføring høyst én gang.")
        }

    private fun invalid(message: String) = ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message)
    private fun conflict(message: String) = ResponseStatusException(HttpStatus.CONFLICT, message)
    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
