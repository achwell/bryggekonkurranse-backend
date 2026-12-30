package no.bryggerkonkurranse.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class CompetitionJudgeNumberRepository(
    private val jdbc: JdbcTemplate,
) {
    fun judgeNumbers(competitionId: UUID): Map<UUID, Int> =
        jdbc
            .query(
                "SELECT judge_id, judge_number FROM competition_judge_numbers WHERE competition_id = ?",
                { row, _ -> UUID.fromString(row.getString("judge_id")) to row.getInt("judge_number") },
                competitionId.toString(),
            ).toMap()

    fun judgeNumber(
        competitionId: UUID,
        judgeId: UUID,
    ): Int? = judgeNumbersFor(competitionId, setOf(judgeId))[judgeId]

    fun judgeNumbersFor(
        competitionId: UUID,
        judgeIds: Set<UUID>,
    ): Map<UUID, Int> {
        if (judgeIds.isEmpty()) return emptyMap()
        val placeholders = judgeIds.joinToString(", ") { "?" }
        return jdbc
            .query(
                "SELECT judge_id, judge_number FROM competition_judge_numbers WHERE competition_id = ? AND judge_id IN ($placeholders)",
                { row, _ -> UUID.fromString(row.getString("judge_id")) to row.getInt("judge_number") },
                *buildList {
                    add(competitionId.toString())
                    addAll(judgeIds.map(UUID::toString))
                }.toTypedArray(),
            ).toMap()
    }

    // Call with the competition locked. Keep numbers reserved even if assignments are removed.
    fun registerJudgeNumbers(
        competitionId: UUID,
        judgeIds: Collection<UUID>,
    ): Map<UUID, Int> {
        val requestedJudgeIds = judgeIds.distinct()
        if (requestedJudgeIds.isEmpty()) return judgeNumbers(competitionId)
        val placeholders = requestedJudgeIds.joinToString(", ") { "?" }
        val rows =
            jdbc
                .query(
                    """
                    SELECT judge_id, judge_number
                    FROM competition_judge_numbers
                    WHERE competition_id = ? AND judge_id IN ($placeholders)
                    UNION ALL
                    SELECT CAST(NULL AS CHAR(36)), COALESCE(MAX(judge_number), 0)
                    FROM competition_judge_numbers
                    WHERE competition_id = ?
                    """.trimIndent(),
                    { row, _ -> row.getString("judge_id")?.let(UUID::fromString) to row.getInt("judge_number") },
                    *buildList {
                        add(competitionId.toString())
                        addAll(requestedJudgeIds.map(UUID::toString))
                        add(competitionId.toString())
                    }.toTypedArray(),
                ).toList()
        val existing = rows.mapNotNull { [judgeId, number] -> judgeId?.let { it to number } }.toMap()
        val firstNumber = rows.first { it.first == null }.second + 1
        val additional = requestedJudgeIds.filterNot(existing::containsKey)
        if (additional.isNotEmpty()) {
            jdbc.batchUpdate(
                "INSERT INTO competition_judge_numbers (competition_id, judge_id, judge_number) VALUES (?, ?, ?)",
                additional.mapIndexed { index, judgeId ->
                    arrayOf<Any>(competitionId.toString(), judgeId.toString(), firstNumber + index)
                },
            )
        }
        return existing + additional.mapIndexed { index, judgeId -> judgeId to (firstNumber + index) }
    }
}
