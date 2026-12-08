-- Kjør én gang i en utviklingsdatabase etter at Liquibase har importert Norbrygg.
-- Innlogging: brygger01–10, dommer01–06 og arrangor01–04, alle med @bryggetest.example.
-- Axel Wulff (axelwulff@mac.com) har også en bryggerkonto for testing.
-- Felles testpassord: BryggeTest-2026!
-- Arrangør 01 eier konkurransen. Arrangør 02–04 er medarrangører.
-- Kjør 02-testdata-judging.sql etterpå for å fylle ut dommerskjemaene og lukke flightene.

SET NAMES utf8mb4;
START TRANSACTION;

SET @test_competition = 'e3000000-0000-4000-8000-000000000001';
SET @test_version = '4cfcad25-dac7-5be5-859d-0f33ff5d10e6';
SET @test_password_hash = '1292d609cd627c613086204f7ab6dbaa81dd9b60c3f1f17f65e2535656f55648475665798f8713b2449d60922c59ce62';

INSERT INTO app_users (id, display_name, first_name, last_name, email, brewery_name)
SELECT CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0')),
       CONCAT(person_title, ' ', person_number),
       person_title,
       person_number,
       CONCAT(email_prefix, person_number, '@bryggetest.example'),
       CASE WHEN seq <= 10 THEN CONCAT('Testbryggeri ', person_number) END
FROM (SELECT seq,
             CASE WHEN seq <= 10 THEN 'Brygger' WHEN seq <= 16 THEN 'Dommer' ELSE 'Arrangør' END       AS person_title,
             CASE WHEN seq <= 10 THEN 'brygger' WHEN seq <= 16 THEN 'dommer' ELSE 'arrangor' END       AS email_prefix,
             LPAD(CASE WHEN seq <= 10 THEN seq WHEN seq <= 16 THEN seq - 10 ELSE seq - 16 END, 2, '0') AS person_number
      FROM seq_1_to_20) AS people;

INSERT INTO app_users (id, display_name, first_name, last_name, email)
VALUES ('e1000000-0000-4000-8000-000000000021', 'Axel Wulff', 'Axel', 'Wulff', 'axelwulff@mac.com');

INSERT INTO local_accounts (password_hash, user_id)
SELECT @test_password_hash,
       CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0'))
FROM seq_1_to_21;

INSERT INTO user_roles (user_id, role)
SELECT CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0')),
       CASE WHEN seq <= 10 OR seq = 21 THEN 'BREWER' WHEN seq <= 16 THEN 'JUDGE' ELSE 'ORGANIZER' END
FROM seq_1_to_21;

INSERT INTO user_judge_qualifications (user_id, qualification)
SELECT CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0')), 'NORBRYGG'
FROM seq_11_to_16;

INSERT INTO competitions (id, organizer_id, name, event_date, registration_deadline, share_category_reviews, description, status)
VALUES (@test_competition, 'e1000000-0000-4000-8000-000000000017',
        CONCAT('Bryggetest ', YEAR(CURRENT_DATE) - 1), MAKEDATE(YEAR(CURRENT_DATE) - 1, 365),
        MAKEDATE(YEAR(CURRENT_DATE) - 1, 364), TRUE,
        'Arkivert testkonkurranse fra i fjor med 30 øl fra ti bryggere.', 'ARCHIVED');

SET @current_competition = 'e3000000-0000-4000-8000-000000000002';
INSERT INTO competitions (id, organizer_id, name, event_date, registration_deadline, share_category_reviews, description, status)
VALUES (@current_competition, 'e1000000-0000-4000-8000-000000000017',
        CONCAT('Bryggetest ', YEAR(CURRENT_DATE)), MAKEDATE(YEAR(CURRENT_DATE), 365),
        LEAST(CURRENT_DATE + INTERVAL 10 DAY, MAKEDATE(YEAR(CURRENT_DATE), 365)), TRUE,
        'Årets testkonkurranse med omtrent ti prosent av fjorårets bidrag.', 'REGISTRATION');

INSERT INTO competition_organizers (competition_id, user_id)
SELECT @test_competition, CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0'))
FROM seq_18_to_20;
INSERT INTO competition_organizers (competition_id, user_id)
SELECT @current_competition, CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0'))
FROM seq_18_to_20;

INSERT INTO competition_style_versions (competition_id, version_id)
VALUES (@test_competition, @test_version);
INSERT INTO competition_style_versions (competition_id, version_id)
VALUES (@current_competition, @test_version);

INSERT INTO competition_judging_stages (competition_id, stage, stage_position, advance_count)
VALUES (@test_competition, 'PRELIMINARY', 1, 3),
       (@test_competition, 'CATEGORY_FINAL', 2, 1),
       (@test_competition, 'OVERALL_FINAL', 3, NULL),
       (@current_competition, 'PRELIMINARY', 1, 3),
       (@current_competition, 'CATEGORY_FINAL', 2, 1),
       (@current_competition, 'OVERALL_FINAL', 3, NULL);

INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id, abv, ibu, ebc, brew_date)
SELECT CONCAT('e4000000-0000-4000-8000-', LPAD((seq - 1) * 3 + beer.number, 12, '0')),
       @test_competition,
       CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0')),
       CONCAT(beer.name, ' ', LPAD(seq, 2, '0')),
       beer.style_id,
       @test_version,
       beer.abv,
       beer.ibu,
       beer.ebc,
       CURRENT_DATE - INTERVAL (30 + seq) DAY
FROM seq_1_to_10
         CROSS JOIN (SELECT 1                                      AS number,
                            'Tsjekkisk pilsner'                    AS name,
                            '8bf879ab-54c3-5a94-a72b-fbb0ec749363' AS style_id,
                            4.8                                    AS abv,
                            35                                     AS ibu,
                            9                                      AS ebc
                     UNION ALL
                     SELECT 2, 'Amerikansk IPA', 'bc5c6e73-153a-59b3-b0b6-6762cba7760b', 6.5, 60, 15
                     UNION ALL
                     SELECT 3, 'Dry stout', 'dd4c581a-2bf8-5155-95c9-6def00b39f54', 4.3, 38, 85) AS beer;

-- Årets konkurranse har tre bidrag, omtrent ti prosent av fjorårets tretti.
INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id, abv, ibu, ebc, brew_date)
SELECT CONCAT('f4000000-0000-4000-8000-', LPAD(ROW_NUMBER() OVER (ORDER BY source.id), 12, '0')),
       @current_competition,
       source.brewer_id,
       CONCAT('Bryggetest ', YEAR(CURRENT_DATE), ' ', source.name),
       source.style_id,
       source.style_version_id,
       source.abv,
       source.ibu,
       source.ebc,
       source.brew_date
FROM (SELECT ranked.*
      FROM (SELECT e.*,
                   ROW_NUMBER() OVER (PARTITION BY c.category_number ORDER BY e.brewer_id, e.id) AS entry_in_category,
                   DENSE_RANK() OVER (ORDER BY c.category_number) AS category_position
            FROM beer_entries e
                     JOIN beer_styles b ON b.id = e.style_id
                     JOIN style_categories c ON c.id = b.category_id
            WHERE e.competition_id = @test_competition) AS ranked
      WHERE ranked.entry_in_category = ranked.category_position
      ORDER BY ranked.id) AS source;

-- Opprett dømmestedene som appen normalt oppretter ved påmelding.
INSERT INTO judging_sites (id, competition_id, version_id, category_number, name)
SELECT DISTINCT CONCAT('e5000000-0000-4000-8000-', LPAD(c.category_number, 12, '0')),
                @test_competition,
                @test_version,
                c.category_number,
                c.name
FROM beer_entries e
         JOIN beer_styles s ON s.id = e.style_id
         JOIN style_categories c ON c.id = s.category_id
WHERE e.competition_id = @test_competition;

INSERT INTO judging_sites (id, competition_id, version_id, category_number, name)
SELECT DISTINCT CONCAT('f5000000-0000-4000-8000-', LPAD(c.category_number, 12, '0')),
                @current_competition,
                @test_version,
                c.category_number,
                c.name
FROM beer_entries e
         JOIN beer_styles s ON s.id = e.style_id
         JOIN style_categories c ON c.id = s.category_id
WHERE e.competition_id = @current_competition;

-- Begrens konkurransen til hovedkategoriene testbidragene faktisk bruker.
INSERT INTO competition_style_categories (competition_id, version_id, category_number)
SELECT competition_id, version_id, category_number
FROM judging_sites
WHERE competition_id = @test_competition;
INSERT INTO competition_style_categories (competition_id, version_id, category_number)
SELECT @current_competition, version_id, category_number
FROM judging_sites
WHERE competition_id = @current_competition;

INSERT INTO judging_site_judges (site_id, judge_id)
SELECT s.id, CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0'))
FROM judging_sites s
         CROSS JOIN seq_11_to_16
WHERE s.competition_id = @test_competition;

INSERT INTO judging_site_judges (site_id, judge_id)
SELECT current_site.id, source_judges.judge_id
FROM judging_sites current_site
         JOIN judging_sites source_site ON source_site.version_id = current_site.version_id
    AND source_site.category_number = current_site.category_number
    AND source_site.competition_id = @test_competition
         JOIN judging_site_judges source_judges ON source_judges.site_id = source_site.id
WHERE current_site.competition_id = @current_competition;

-- Hvert dømmested får to paneler, slik at alle flights og finaler bruker et panel fra samme sted.
INSERT INTO judging_panels (id, competition_id, site_id, name)
SELECT CONCAT('e6000000-0000-4000-8000-', LPAD(s.category_number * 10 + panel_number.seq, 12, '0')),
       s.competition_id,
       s.id,
       CONCAT(CASE WHEN panel_number.seq = 1 THEN 'Panel Nord – ' ELSE 'Panel Sør – ' END, s.name)
FROM judging_sites s
         CROSS JOIN seq_1_to_2 panel_number
WHERE s.competition_id = @test_competition;

INSERT INTO judging_panels (id, competition_id, site_id, name)
SELECT CONCAT('f6000000-0000-4000-8000-', LPAD(s.category_number * 10 + panel_number.seq, 12, '0')),
       s.competition_id,
       s.id,
       source_panel.name
FROM judging_sites s
         CROSS JOIN seq_1_to_2 panel_number
         JOIN judging_sites source_site ON source_site.competition_id = @test_competition
    AND source_site.version_id = s.version_id AND source_site.category_number = s.category_number
         JOIN judging_panels source_panel ON source_panel.site_id = source_site.id
    AND source_panel.name LIKE CASE WHEN panel_number.seq = 1 THEN 'Panel Nord%' ELSE 'Panel Sør%' END
WHERE s.competition_id = @current_competition;

INSERT INTO judging_panel_members (panel_id, judge_id, member_position)
SELECT CONCAT('e6000000-0000-4000-8000-', LPAD(s.category_number * 10 + panel_number.seq, 12, '0')),
       CONCAT('e1000000-0000-4000-8000-', LPAD(judge.seq, 12, '0')),
       1 + MOD(judge.seq - 11, 3)
FROM judging_sites s
         CROSS JOIN seq_1_to_2 panel_number
         CROSS JOIN seq_11_to_16 judge
WHERE s.competition_id = @test_competition
  AND panel_number.seq = 1 + (judge.seq - 11) DIV 3;

INSERT INTO judging_panel_members (panel_id, judge_id, member_position)
SELECT target_panel.id, source_member.judge_id, source_member.member_position
FROM judging_panels target_panel
         JOIN judging_sites target_site ON target_site.id = target_panel.site_id
         JOIN judging_sites source_site ON source_site.competition_id = @test_competition
    AND source_site.version_id = target_site.version_id AND source_site.category_number = target_site.category_number
         JOIN judging_panels source_panel ON source_panel.site_id = source_site.id
    AND source_panel.name = target_panel.name
         JOIN judging_panel_members source_member ON source_member.panel_id = source_panel.id
WHERE target_panel.competition_id = @current_competition;

INSERT INTO judging_rounds (id, competition_id, site_id, stage, name, panel_id, panel_managed)
SELECT CONCAT('e7000000-0000-4000-8000-', LPAD(s.category_number * 10 + seq, 12, '0')),
       s.competition_id,
       s.id,
       'PRELIMINARY',
       CONCAT(s.name, ' – flight ', seq),
       p.id,
       TRUE
FROM judging_sites s
         CROSS JOIN seq_1_to_2
         JOIN judging_panels p ON p.id = CONCAT('e6000000-0000-4000-8000-', LPAD(s.category_number * 10 + seq, 12, '0'))
WHERE s.competition_id = @test_competition;

INSERT INTO judging_round_panel_members (round_id, judge_id, member_position)
SELECT r.id, m.judge_id, m.member_position
FROM judging_rounds r
         JOIN judging_sites s ON s.id = r.site_id
         JOIN judging_panel_members m ON m.panel_id = r.panel_id
WHERE s.competition_id = @test_competition
  AND r.stage = 'PRELIMINARY';

INSERT INTO judging_round_entries (competition_id, round_id, entry_id)
SELECT @test_competition,
       CONCAT('e7000000-0000-4000-8000-',
              LPAD(category_number * 10 + CEILING(entry_number / 5), 12, '0')),
       entry_id
FROM (SELECT e.id                                                             AS entry_id,
             c.category_number,
             ROW_NUMBER() OVER (PARTITION BY c.category_number ORDER BY e.id) AS entry_number
      FROM beer_entries e
               JOIN beer_styles s ON s.id = e.style_id
               JOIN style_categories c ON c.id = s.category_id
      WHERE e.competition_id = @test_competition) AS numbered_entries;

INSERT INTO competition_judge_numbers (competition_id, judge_id, judge_number)
SELECT @test_competition, CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0')), seq - 10
FROM seq_11_to_16;
INSERT INTO competition_judge_numbers (competition_id, judge_id, judge_number)
SELECT @current_competition, CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0')), seq - 10
FROM seq_11_to_16;

INSERT INTO judging_assignments (id, round_id, entry_id, judge_id)
SELECT UUID(), r.id, re.entry_id, sj.judge_id
FROM judging_rounds r
         JOIN judging_round_entries re ON re.round_id = r.id
         JOIN judging_sites s ON s.id = r.site_id
         JOIN judging_round_panel_members sj ON sj.round_id = r.id
WHERE s.competition_id = @test_competition;

UPDATE competitions
SET judging_started = TRUE
WHERE id = @test_competition;

COMMIT;
