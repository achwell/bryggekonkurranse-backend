package no.bryggerkonkurranse.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.queryForObject
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class JudgeConflictOfInterestRepository(
    private val jdbc: JdbcTemplate,
) {
    fun judgeHasConflictOfInterest(
        competitionId: UUID,
        roundId: UUID,
        entryId: UUID,
        judgeId: UUID,
    ): Boolean =
        jdbc.queryForObject<Boolean>(
            """
            SELECT EXISTS (
                SELECT 1
                FROM beer_entries brewer_entry
                JOIN beer_styles brewer_style ON brewer_style.id = brewer_entry.style_id
                JOIN style_categories brewer_category ON brewer_category.id = brewer_style.category_id
                WHERE brewer_entry.competition_id = ? AND brewer_entry.brewer_id = ?
                    AND (
                        EXISTS (
                            SELECT 1
                            FROM judging_rounds r
                            JOIN beer_entries target_entry ON target_entry.id = ?
                            JOIN beer_styles target_style ON target_style.id = target_entry.style_id
                            JOIN style_categories target_category ON target_category.id = target_style.category_id
                            WHERE r.id = ? AND r.stage <> 'OVERALL_FINAL'
                                AND target_category.version_id = brewer_category.version_id
                                AND target_category.category_number = brewer_category.category_number
                        )
                        OR EXISTS (
                            SELECT 1
                            FROM judging_rounds r
                            JOIN judging_round_entries re ON re.round_id = r.id
                            JOIN beer_entries overall_entry ON overall_entry.id = re.entry_id
                            JOIN beer_styles overall_style ON overall_style.id = overall_entry.style_id
                            JOIN style_categories overall_category ON overall_category.id = overall_style.category_id
                            WHERE r.id = ? AND r.stage = 'OVERALL_FINAL'
                                AND overall_category.version_id = brewer_category.version_id
                                AND overall_category.category_number = brewer_category.category_number
                        )
                    )
            )
            """.trimIndent(),
            competitionId.toString(),
            judgeId.toString(),
            entryId.toString(),
            roundId.toString(),
            roundId.toString(),
        ) == true

}
