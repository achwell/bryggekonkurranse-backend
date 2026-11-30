-- Kjør etter 01-testdata.sql. Fyller dommerskjemaer for kvalifiseringen,
-- diskvalifiserer tre prøver og lukker ferdig bedømte flights.
-- Resultatene kan deretter forhåndsvises og publiseres av arrangøren i appen.

SET NAMES utf8mb4;
START TRANSACTION;

SET @test_competition = 'e3000000-0000-4000-8000-000000000001';

UPDATE beer_entries e
    JOIN judging_round_entries re ON re.entry_id = e.id
    JOIN judging_rounds r ON r.id = re.round_id
SET e.disqualification_comment = CASE RIGHT(e.id, 2)
                                     WHEN '01' THEN 'Prøven var lekk ved mottak.'
                                     WHEN '17' THEN 'Prøven hadde feil etikett.'
                                     WHEN '30' THEN 'Det manglet tilstrekkelig prøvevolum.'
    END
WHERE e.competition_id = @test_competition
  AND r.stage = 'PRELIMINARY'
  AND NOT r.closed
  AND e.disqualification_comment IS NULL
  AND e.id IN (
               'e4000000-0000-4000-8000-000000000001',
               'e4000000-0000-4000-8000-000000000017',
               'e4000000-0000-4000-8000-000000000030'
    );

UPDATE judging_assignments a
    JOIN beer_entries e ON e.id = a.entry_id
    JOIN judging_rounds r ON r.id = a.round_id
    JOIN judging_sites s ON s.id = r.site_id
-- Deterministisk variasjon mellom både bidrag og dommere.
    JOIN (SELECT entry.seq                               AS entry_number,
                 judge.seq                               AS judge_number,
                 9 + MOD(entry.seq + judge.seq, 7)       AS aroma_score,
                 3 + MOD(entry.seq + judge.seq, 3)       AS appearance_score,
                 16 + MOD(entry.seq * 3 + judge.seq, 10) AS flavor_score,
                 3 + MOD(entry.seq * 2 + judge.seq, 3)   AS mouthfeel_score
          FROM seq_1_to_30 entry
                   CROSS JOIN seq_11_to_16 judge) scores ON e.id = CONCAT('e4000000-0000-4000-8000-', LPAD(scores.entry_number, 12, '0'))
        AND a.judge_id = CONCAT('e1000000-0000-4000-8000-', LPAD(scores.judge_number, 12, '0'))
SET a.score       = scores.aroma_score + scores.appearance_score + scores.flavor_score + scores.mouthfeel_score,
    a.review_date = CURRENT_DATE,
    a.feedback    = 'Testbedømming. Prøven har tydelig stilpreg og jevn balanse.',
    a.sheet       = JSON_OBJECT(
            'date', DATE_FORMAT(CURRENT_DATE, '%Y-%m-%d'),
            'assessment', JSON_OBJECT(
                    'qualification', 'NORBRYGG',
                    'container', 'GLASS_BOTTLE',
                    'fill', 'NORMAL',
                    'aroma', JSON_OBJECT(
                            'score', scores.aroma_score, 'description', 'Ren aroma med tydelig stilpreg.',
                            'deduction', IF(scores.aroma_score < 15, 'Aromaen kunne vært mer uttrykksfull.', NULL)
                             ),
                    'appearance', JSON_OBJECT('score', scores.appearance_score, 'description', 'Jevnt og stabilt skum.'),
                    'color', CASE s.category_number WHEN 8 THEN 'BROWN_BLACK' WHEN 6 THEN 'AMBER' ELSE 'GOLD' END,
                    'clarity', IF(s.category_number = 8, 'OPAQUE', 'CLEAR'),
                    'flavor', JSON_OBJECT(
                            'score', scores.flavor_score, 'description', 'Balansert smak med en ren avslutning.',
                            'deduction', IF(scores.flavor_score < 25, 'Noe kort ettersmak.', NULL)
                              ),
                    'mouthfeel', JSON_OBJECT('score', scores.mouthfeel_score, 'description', 'Behagelig fylde og kullsyre.'),
                    'body', 'MEDIUM',
                    'carbonation', 'MEDIUM'
                          )
                    )
WHERE e.competition_id = @test_competition
  AND r.stage = 'PRELIMINARY'
  AND NOT r.closed
  AND e.disqualification_comment IS NULL
  AND a.score IS NULL;

UPDATE judging_rounds r
    JOIN judging_sites s ON s.id = r.site_id
SET r.closed = TRUE
WHERE s.competition_id = @test_competition
  AND r.stage = 'PRELIMINARY'
  AND NOT r.closed
  AND r.id LIKE 'e7000000-0000-4000-8000-%'
  AND NOT EXISTS (SELECT 1
                  FROM judging_round_entries re
                           JOIN beer_entries e ON e.id = re.entry_id
                  WHERE re.round_id = r.id
                    AND e.disqualification_comment IS NULL
                    AND 3 <> (SELECT COUNT(*)
                              FROM judging_assignments a
                                       JOIN judging_round_panel_members m ON m.round_id = a.round_id AND m.judge_id = a.judge_id
                              WHERE a.round_id = r.id
                                AND a.entry_id = e.id
                                AND a.score IS NOT NULL));

COMMIT;
