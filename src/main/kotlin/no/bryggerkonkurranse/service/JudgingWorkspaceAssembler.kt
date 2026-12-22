package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.mapper.JudgingWorkspaceMapper
import no.bryggerkonkurranse.mapper.toModel
import no.bryggerkonkurranse.model.JudgingEntry
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingWorkspace
import java.util.UUID

internal object JudgingWorkspaceAssembler {
    fun assemble(
        competition: Competition,
        sites: List<JudgingSite>,
        rounds: List<JudgingRound>,
        entries: List<BeerEntry>,
        judges: List<User>,
        assignments: List<JudgingAssignment>,
        judgeNumbers: Map<UUID, Int>,
        panels: List<JudgingPanel>,
    ): JudgingWorkspace {
        val information = JudgingWorkspaceMapper.roundInfo(sites = sites, rounds = rounds)
        val eligibility = JudgingEligibility(entries = entries, rounds = rounds)
        val judgingJudges = judges.filter { it.judgeActive }.map { JudgingWorkspaceMapper.judge(it, number = judgeNumbers[it.id]) }
        val groupedAssignments = assignments.groupBy { it.entry.id }
        val judgingEntries =
            entries.map { entry ->
                val entryId = checkNotNull(entry.id)
                JudgingEntry(
                    id = entryId,
                    name = entry.name,
                    style = entry.style.toModel(),
                    assignments =
                        groupedAssignments[entryId]
                            .orEmpty()
                            .map { assignment ->
                                val ineligible =
                                    eligibility.ineligibleForAssignment(
                                        entryId = entryId,
                                        roundId = assignment.roundId,
                                        judgeId = checkNotNull(assignment.judge.id),
                                    )
                                JudgingWorkspaceMapper.organizerAssignment(
                                    assignment = assignment,
                                    round = information[assignment.roundId],
                                    ineligible = ineligible,
                                    judgeNumber = judgeNumbers[assignment.judge.id],
                                )
                            }.sortedBy { it.judge.name },
                    ineligibleJudgeIds =
                        judgingJudges.map { it.id }.filter { it in eligibility.ineligibleForCategory(entry.catalogStyle.category()) },
                    disqualificationComment = entry.disqualificationComment,
                )
            }
        val roundsWithEligibility =
            rounds.map { round ->
                val ineligible = eligibility.ineligibleForOverallRound(round.id)
                round.copy(ineligibleJudgeIds = judgingJudges.map { it.id }.filter { it in ineligible })
            }
        val activeCategories = entries.map { it.catalogStyle.category() }.toSet()
        val [activeSites, inactiveSites] =
            sites.partition { (val versionId, val categoryNumber) ->
                JudgingCategory(versionId = versionId, number = categoryNumber) in activeCategories
            }
        val roundSiteIds = rounds.map { it.siteId }.toSet()
        return JudgingWorkspace(
            judges = judgingJudges,
            entries = judgingEntries,
            sites = activeSites,
            rounds = roundsWithEligibility,
            historicalSites = inactiveSites.filter { it.id in roundSiteIds },
            disqualificationAllowed = !competition.judgingStarted,
            panels = panels,
        )
    }
}
