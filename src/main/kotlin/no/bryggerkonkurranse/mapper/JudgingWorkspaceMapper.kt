package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.entity.JudgingAssignment
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.JudgeReview
import no.bryggerkonkurranse.model.JudgingJudge
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingRoundInfo
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.OrganizerAssignment
import java.util.UUID

internal object JudgingWorkspaceMapper {
    fun judge(
        user: User,
        number: Int?,
    ) = JudgingJudge(id = checkNotNull(user.id), name = user.displayName, judgeNumber = number)

    fun organizerAssignment(
        assignment: JudgingAssignment,
        round: JudgingRoundInfo?,
        ineligible: Boolean,
        judgeNumber: Int?,
    ) = OrganizerAssignment(
        id = checkNotNull(assignment.id),
        judge = judge(assignment.judge, judgeNumber),
        ineligible = ineligible,
        review =
            assignment.score?.let {
                JudgeReview(
                    score = it,
                    feedback = assignment.feedback,
                    sheet = assignment.sheet,
                    date = assignment.sheet?.date ?: assignment.reviewDate,
                )
            },
        round = round,
    )

    fun roundInfo(
        sites: List<JudgingSite>,
        rounds: List<JudgingRound>,
    ): Map<UUID, JudgingRoundInfo> {
        val sitesById = sites.associateBy { it.id }
        return rounds.associate { (val id, val siteId, val stage, val name, val closed) ->
            id to JudgingRoundInfo(id = id, name = name, siteName = sitesById.getValue(siteId).name, stage = stage, closed = closed)
        }
    }
}
