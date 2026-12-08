-- Kjør etter 03-testdata-category-finals.sql. Oppretter, bedømmer og lukker Samlet finale.
-- Ved likt poengsnitt går bidraget med lavest ID videre i testdataene.

SET NAMES utf8mb4;
START TRANSACTION;

SET @test_competition = 'e3000000-0000-4000-8000-000000000001';

-- Krev at alle flightene i forrige fase er lukket.
SET @test_final_ready = (SELECT COUNT(*) = 3 AND COUNT(*) = SUM(r.closed)
                         FROM judging_rounds r
                                  JOIN judging_sites s ON s.id = r.site_id
                         WHERE s.competition_id = @test_competition
                           AND r.stage = 'CATEGORY_FINAL');

INSERT INTO judging_rounds (id, competition_id, site_id, stage, name, panel_id, panel_managed)
SELECT 'e9000000-0000-4000-8000-000000000001',
       s.competition_id,
       s.id,
       'OVERALL_FINAL',
       'Samlet finale',
       p.id,
       TRUE
FROM judging_sites s
         JOIN judging_panels p ON p.id = CONCAT('e6000000-0000-4000-8000-', LPAD(s.category_number * 10 + 1, 12, '0'))
WHERE s.competition_id = @test_competition
  AND @test_final_ready
  AND s.category_number = (SELECT MIN(category_number)
                           FROM judging_sites
                           WHERE competition_id = @test_competition);

INSERT INTO judging_round_panel_members (round_id, judge_id, member_position)
SELECT r.id, m.judge_id, m.member_position
FROM judging_rounds r
         JOIN judging_sites s ON s.id = r.site_id
         JOIN judging_panel_members m ON m.panel_id = r.panel_id
WHERE s.competition_id = @test_competition
  AND @test_final_ready
  AND r.stage = 'OVERALL_FINAL';

-- Bruk vinneren fra hver kategorifinale.
INSERT INTO judging_round_entries (competition_id, round_id, entry_id)
SELECT @test_competition, finals.id, ranked.entry_id
FROM (SELECT r.site_id,
             a.entry_id,
             ROW_NUMBER() OVER (
                 PARTITION BY r.site_id ORDER BY AVG(a.score) DESC, a.entry_id
                 ) AS position_in_category
      FROM judging_assignments a
               JOIN judging_rounds r ON r.id = a.round_id
               JOIN beer_entries e ON e.id = a.entry_id
      WHERE e.competition_id = @test_competition
        AND r.stage = 'CATEGORY_FINAL'
        AND r.closed
        AND a.score IS NOT NULL
        AND e.disqualification_comment IS NULL
      GROUP BY r.site_id, a.entry_id) AS ranked
         JOIN judging_rounds finals ON finals.stage = 'OVERALL_FINAL'
         JOIN competition_judging_stages configuration ON configuration.competition_id = @test_competition
    AND configuration.stage = 'CATEGORY_FINAL'
WHERE @test_final_ready
  AND finals.stage = 'OVERALL_FINAL'
  AND finals.id LIKE 'e9000000-0000-4000-8000-%'
  AND ranked.position_in_category <= configuration.advance_count;

-- Bruk prøvens skjema fra forrige fase som mal og gi nye, varierte smakspoeng.
INSERT INTO judging_assignments (id, round_id, entry_id, judge_id, score, feedback, sheet, review_date)
SELECT UUID(),
       final_round.id,
       re.entry_id,
       sj.judge_id,
       prior.score - JSON_VALUE(prior.sheet, '$.assessment.flavor.score')
           + 19 + MOD(RIGHT(re.entry_id, 2) + RIGHT(sj.judge_id, 2), 6),
       'Testbedømming i samlet finale. God balanse og tydelig stilpreg.',
       JSON_SET(prior.sheet,
                '$.date', DATE_FORMAT(CURRENT_DATE, '%Y-%m-%d'),
                '$.assessment.flavor.score', 19 + MOD(RIGHT(re.entry_id, 2) + RIGHT(sj.judge_id, 2), 6),
                '$.assessment.flavor.description', 'God balanse og tydelig stilpreg ved ny bedømming.',
                '$.assessment.flavor.deduction', 'Smaksbildet kunne vært mer nyansert.'
       ),
       CURRENT_DATE
FROM judging_rounds final_round
         JOIN judging_round_entries re ON re.round_id = final_round.id
         JOIN judging_round_panel_members sj ON sj.round_id = final_round.id
         JOIN (SELECT a.entry_id,
                      a.score,
                      a.sheet,
                      ROW_NUMBER() OVER (
                          PARTITION BY a.entry_id ORDER BY a.judge_id
                          ) AS template_number
               FROM judging_assignments a
                        JOIN judging_rounds r ON r.id = a.round_id
                        JOIN beer_entries e ON e.id = a.entry_id
               WHERE e.competition_id = @test_competition
                 AND r.stage = 'CATEGORY_FINAL'
                 AND r.closed
                 AND a.score IS NOT NULL
                 AND a.sheet IS NOT NULL) AS prior ON prior.entry_id = re.entry_id AND prior.template_number = 1
WHERE @test_final_ready
  AND final_round.stage = 'OVERALL_FINAL'
  AND final_round.id LIKE 'e9000000-0000-4000-8000-%';

UPDATE judging_rounds r
SET r.closed = TRUE
WHERE @test_final_ready
  AND r.stage = 'OVERALL_FINAL'
  AND r.id LIKE 'e9000000-0000-4000-8000-%'
  AND EXISTS (SELECT 1 FROM judging_round_entries re WHERE re.round_id = r.id)
  AND NOT EXISTS (SELECT 1
                  FROM judging_round_entries re
                  WHERE re.round_id = r.id
                    AND 3 <> (SELECT COUNT(*)
                              FROM judging_assignments a
                                       JOIN judging_round_panel_members m ON m.round_id = a.round_id AND m.judge_id = a.judge_id
                              WHERE a.round_id = r.id
                                AND a.entry_id = re.entry_id
                                AND a.score IS NOT NULL
                                AND a.sheet IS NOT NULL));

COMMIT;
