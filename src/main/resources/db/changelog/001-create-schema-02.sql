CREATE TRIGGER trg_judging_round_panel_owner_insert
    BEFORE INSERT
    ON judging_rounds
    FOR EACH ROW
BEGIN
    IF NEW.competition_id IS NULL THEN
        SET NEW.competition_id = (SELECT s.competition_id FROM judging_sites s WHERE s.id = NEW.site_id);
    END IF;
    IF NEW.panel_id IS NOT NULL AND NOT EXISTS (SELECT 1
                                                FROM judging_panels p
                                                WHERE p.id = NEW.panel_id
                                                  AND p.competition_id = NEW.competition_id) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Judging panel must belong to the round competition';
    END IF;
END;

