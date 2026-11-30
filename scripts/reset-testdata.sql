-- Kalles av setup-testdata.sh --reset før de fem oppsettskriptene.
-- Identifiser Bryggetest og brukerne med de reserverte ID-ene fra 01-testdata.sql.

DELIMITER //
BEGIN
    NOT ATOMIC
    DECLARE test_competition CHAR(36) CHARACTER SET ascii DEFAULT 'e3000000-0000-4000-8000-000000000001';

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
        BEGIN
            ROLLBACK;
            RESIGNAL;
        END;

    CREATE TEMPORARY TABLE bryggetest_reset_users
    (
        id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY
    );

    INSERT INTO bryggetest_reset_users (id)
    SELECT CONCAT('e1000000-0000-4000-8000-', LPAD(seq, 12, '0'))
    FROM seq_1_to_21;

    START TRANSACTION;

    -- Avbryt før sletting hvis en testbruker er i bruk utenfor Bryggetest.
    IF EXISTS (SELECT 1
               FROM competitions c
                        JOIN bryggetest_reset_users u ON u.id = c.organizer_id
               WHERE c.id <> test_competition) OR EXISTS (SELECT 1
                                                          FROM competition_organizers o
                                                                   JOIN bryggetest_reset_users u ON u.id = o.user_id
                                                          WHERE o.competition_id <> test_competition) OR EXISTS (SELECT 1
                                                                                                                 FROM beer_entries e
                                                                                                                          JOIN bryggetest_reset_users u ON u.id = e.brewer_id
                                                                                                                 WHERE e.competition_id <> test_competition) OR EXISTS (SELECT 1
                                                                                                                                                                        FROM judging_site_judges sj
                                                                                                                                                                                 JOIN bryggetest_reset_users u ON u.id = sj.judge_id
                                                                                                                                                                                 JOIN judging_sites s ON s.id = sj.site_id
                                                                                                                                                                        WHERE s.competition_id <> test_competition) OR
       EXISTS (SELECT 1
               FROM judging_assignments a
                        JOIN bryggetest_reset_users u ON u.id = a.judge_id
                        JOIN beer_entries e ON e.id = a.entry_id
               WHERE e.competition_id <> test_competition) OR EXISTS (SELECT 1
                                                                      FROM judging_panels p
                                                                               JOIN judging_panel_members m ON m.panel_id = p.id
                                                                               JOIN bryggetest_reset_users u ON u.id = m.judge_id
                                                                      WHERE p.competition_id <> test_competition) OR EXISTS (SELECT 1
                                                                                                                             FROM judging_rounds r
                                                                                                                                      JOIN judging_sites s ON s.id = r.site_id
                                                                                                                                      JOIN judging_round_panel_members m ON m.round_id = r.id
                                                                                                                                      JOIN bryggetest_reset_users u ON u.id = m.judge_id
                                                                                                                             WHERE s.competition_id <> test_competition) OR EXISTS (SELECT 1
                                                                                                                                                                                    FROM competition_result_rows r
                                                                                                                                                                                             JOIN bryggetest_reset_users u ON u.id = r.brewer_id
                                                                                                                                                                                             JOIN competition_result_publications p ON p.id = r.publication_id
                                                                                                                                                                                    WHERE p.competition_id <> test_competition) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'En Bryggetest-bruker er i bruk i en annen konkurranse. Nullstillingen er avbrutt.';
    END IF;

    DELETE FROM beer_entries WHERE competition_id = test_competition;
    DELETE FROM competitions WHERE id = test_competition;
    DELETE a
    FROM local_accounts a
             JOIN bryggetest_reset_users u ON u.id = a.user_id;
    DELETE a
    FROM app_users a
             JOIN bryggetest_reset_users u ON u.id = a.id;
    COMMIT;
    DROP TEMPORARY TABLE bryggetest_reset_users;
END//
DELIMITER ;
