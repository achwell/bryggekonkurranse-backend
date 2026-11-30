-- Kjør etter 04-testdata-overall-final.sql.
-- Publiserer Bryggetest når Samlet finale og alle tidligere flights er lukket.
-- En eventuell eksisterende publisering for konkurransen beholdes.

SET NAMES utf8mb4;
START TRANSACTION;

SET @test_competition = 'e3000000-0000-4000-8000-000000000001';
SET @test_publication = UUID();

-- I Bryggetest har dommerne ingen egne bidrag i konkurransen.
CREATE TEMPORARY TABLE bryggetest_completed_reviews AS
SELECT a.id                                                                             AS assignment_id,
       a.entry_id,
       a.score,
       a.feedback,
       a.sheet,
       a.review_date,
       r.id                                                                             AS round_id,
       r.name                                                                           AS round_name,
       r.stage,
       u.display_name                                                                   AS judge_name,
       numbers.judge_number,
       CASE r.stage WHEN 'OVERALL_FINAL' THEN 3 WHEN 'CATEGORY_FINAL' THEN 2 ELSE 1 END AS stage_priority
FROM judging_assignments a
         JOIN judging_rounds r ON r.id = a.round_id
         JOIN app_users u ON u.id = a.judge_id
         JOIN beer_entries e ON e.id = a.entry_id
         JOIN competition_judge_numbers numbers ON numbers.competition_id = e.competition_id AND numbers.judge_id = a.judge_id
WHERE e.competition_id = @test_competition
  AND e.disqualification_comment IS NULL
  AND r.closed
  AND a.score IS NOT NULL;

INSERT INTO competition_result_publications (id, competition_id, published_at, unscored_entries)
SELECT @test_publication,
       c.id,
       UTC_TIMESTAMP(6),
       (SELECT COUNT(*)
        FROM beer_entries e
        WHERE e.competition_id = c.id
          AND e.disqualification_comment IS NULL
          AND NOT EXISTS (SELECT 1 FROM bryggetest_completed_reviews a WHERE a.entry_id = e.id))
FROM competitions c
WHERE c.id = @test_competition
  AND EXISTS (SELECT 1 FROM bryggetest_completed_reviews a WHERE a.stage = 'OVERALL_FINAL')
  AND NOT EXISTS (SELECT 1
                  FROM judging_rounds r
                           JOIN judging_sites s ON s.id = r.site_id
                  WHERE s.competition_id = c.id
                    AND NOT r.closed)
  AND NOT EXISTS (SELECT 1 FROM competition_result_publications p WHERE p.competition_id = c.id);

SET @test_published = ROW_COUNT();

-- Ranger først etter høyeste bedømte fase, så etter snittet i den fasen.
-- RANK gir delt plassering ved lik poengsum. Avrunding skjer etter rangeringen.
INSERT INTO competition_result_rows (id, publication_id, entry_id, brewer_id, placing, entry_name, brewery_name,
                                     average_score, review_count, style_id, style_version_id, guideline_name,
                                     version_label, category_number, category_name, style_code, style_name, judging_stage)
SELECT UUID(),
       @test_publication,
       e.id,
       e.brewer_id,
       RANK() OVER (ORDER BY ranking.stage_priority DESC, ranking.average_score DESC),
       e.name,
       COALESCE(NULLIF(TRIM(u.brewery_name), ''), u.display_name),
       ROUND(ranking.average_score, 2),
       ranking.review_count,
       bs.id,
       v.id,
       g.name,
       v.label,
       c.category_number,
       c.name,
       bs.style_code,
       bs.name,
       ranking.stage
FROM (SELECT review.entry_id,
             review.stage,
             review.stage_priority,
             AVG(review.score) AS average_score,
             COUNT(*)          AS review_count
      FROM (SELECT a.*, MAX(a.stage_priority) OVER (PARTITION BY a.entry_id) AS highest_stage
            FROM bryggetest_completed_reviews a) AS review
      WHERE review.stage_priority = review.highest_stage
      GROUP BY review.entry_id, review.stage, review.stage_priority) AS ranking
         JOIN beer_entries e ON e.id = ranking.entry_id
         JOIN app_users u ON u.id = e.brewer_id
         JOIN beer_styles bs ON bs.id = e.style_id
         JOIN style_categories c ON c.id = bs.category_id
         JOIN style_guideline_versions v ON v.id = bs.version_id
         JOIN style_guidelines g ON g.id = v.guideline_id
WHERE @test_published = 1;

-- Kopier bedømmingene fra alle faser, slik at bryggeren kan laste ned alle sine skjemaer.
INSERT INTO competition_result_reviews (result_id, review_order, score, feedback, round_name, sheet, review_date, round_id, round_stage, judge_name, judge_number)
SELECT result.id,
       ROW_NUMBER() OVER (PARTITION BY result.id ORDER BY a.assignment_id) - 1,
       a.score,
       a.feedback,
       a.round_name,
       a.sheet,
       a.review_date,
       a.round_id,
       a.stage,
       a.judge_name,
       a.judge_number
FROM competition_result_rows result
         JOIN bryggetest_completed_reviews a ON a.entry_id = result.entry_id
WHERE result.publication_id = @test_publication
  AND @test_published = 1;

DROP TEMPORARY TABLE bryggetest_completed_reviews;
COMMIT;
