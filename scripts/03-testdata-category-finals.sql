-- Kjør etter 02-testdata-judging.sql. Oppretter, bedømmer og lukker kategorifinalene.
-- Ved likt poengsnitt går bidraget med lavest ID videre i testdataene.

SET NAMES utf8mb4;
START TRANSACTION;

SET @test_competition = 'e3000000-0000-4000-8000-000000000001';

-- Krev at alle flightene i forrige fase er lukket.
SET @test_final_ready = (SELECT COUNT(*) = 6 AND COUNT(*) = SUM(r.closed)
                         FROM judging_rounds r
                                  JOIN judging_sites s ON s.id = r.site_id
                         WHERE s.competition_id = @test_competition
                           AND r.stage = 'PRELIMINARY');

INSERT INTO judging_rounds (id, site_id, stage, name, panel_id, panel_judge_ids)
SELECT CONCAT('e8000000-0000-4000-8000-', LPAD(s.category_number, 12, '0')),
       s.id,
       'CATEGORY_FINAL',
       CONCAT('Kategorifinale – ', s.name),
       p.id,
       p.judge_ids
FROM judging_sites s
         JOIN judging_panels p ON p.id = CASE WHEN MOD(s.category_number, 2) = 1 THEN 'e6000000-0000-4000-8000-000000000001' ELSE 'e6000000-0000-4000-8000-000000000002' END
WHERE s.competition_id = @test_competition
  AND @test_final_ready;

-- Bruk de beste poengsnittene i hver kategori på tvers av de innledende flightene.
INSERT INTO judging_round_entries (round_id, entry_id)
SELECT finals.id, ranked.entry_id
FROM (SELECT r.site_id,
             a.entry_id,
             ROW_NUMBER() OVER (
                 PARTITION BY r.site_id ORDER BY AVG(a.score) DESC, a.entry_id
                 ) AS position_in_category
      FROM judging_assignments a
               JOIN judging_rounds r ON r.id = a.round_id
               JOIN beer_entries e ON e.id = a.entry_id
      WHERE e.competition_id = @test_competition
        AND r.stage = 'PRELIMINARY'
        AND r.closed
        AND a.score IS NOT NULL
        AND e.disqualification_comment IS NULL
      GROUP BY r.site_id, a.entry_id) AS ranked
         JOIN judging_rounds finals ON finals.site_id = ranked.site_id
         JOIN competition_judging_stages configuration ON configuration.competition_id = @test_competition
    AND configuration.stage = 'PRELIMINARY'
WHERE @test_final_ready
  AND finals.stage = 'CATEGORY_FINAL'
  AND finals.id LIKE 'e8000000-0000-4000-8000-%'
  AND ranked.position_in_category <= configuration.advance_count;

-- Bruk prøvens skjema fra forrige fase som mal og gi nye, varierte smakspoeng.
INSERT INTO judging_assignments (id, round_id, entry_id, judge_id, score, feedback, sheet, review_date)
SELECT UUID(),
       final_round.id,
       re.entry_id,
       sj.judge_id,
       prior.score - JSON_VALUE(prior.sheet, '$.assessment.flavor.score')
           + 17 + MOD(RIGHT(re.entry_id, 2) + RIGHT(sj.judge_id, 2), 8),
       'Testbedømming i kategorifinalen. God balanse og tydelig stilpreg.',
       JSON_SET(prior.sheet,
                '$.date', DATE_FORMAT(CURRENT_DATE, '%Y-%m-%d'),
                '$.assessment.flavor.score', 17 + MOD(RIGHT(re.entry_id, 2) + RIGHT(sj.judge_id, 2), 8),
                '$.assessment.flavor.description', 'God balanse og tydelig stilpreg ved ny bedømming.',
                '$.assessment.flavor.deduction', 'Smaksbildet kunne vært mer nyansert.'
       ),
       CURRENT_DATE
FROM judging_rounds final_round
         JOIN judging_round_entries re ON re.round_id = final_round.id
         JOIN judging_site_judges sj ON sj.site_id = final_round.site_id
    AND FIND_IN_SET(sj.judge_id, final_round.panel_judge_ids) > 0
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
                 AND r.stage = 'PRELIMINARY'
                 AND r.closed
                 AND a.score IS NOT NULL
                 AND a.sheet IS NOT NULL) AS prior ON prior.entry_id = re.entry_id AND prior.template_number = 1
WHERE @test_final_ready
  AND final_round.stage = 'CATEGORY_FINAL'
  AND final_round.id LIKE 'e8000000-0000-4000-8000-%';

UPDATE judging_rounds r
SET r.closed = TRUE
WHERE @test_final_ready
  AND r.stage = 'CATEGORY_FINAL'
  AND r.id LIKE 'e8000000-0000-4000-8000-%'
  AND EXISTS (SELECT 1 FROM judging_round_entries re WHERE re.round_id = r.id)
  AND NOT EXISTS (SELECT 1
                  FROM judging_round_entries re
                  WHERE re.round_id = r.id
                    AND 3 <> (SELECT COUNT(*)
                              FROM judging_assignments a
                              WHERE a.round_id = r.id
                                AND a.entry_id = re.entry_id
                                AND a.score IS NOT NULL
                                AND a.sheet IS NOT NULL
                                AND FIND_IN_SET(a.judge_id, r.panel_judge_ids) > 0));

COMMIT;
