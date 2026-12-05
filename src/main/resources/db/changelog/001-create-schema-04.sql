CREATE TRIGGER trg_judging_round_panel_owner_update
    BEFORE UPDATE
    ON judging_rounds
    FOR EACH ROW
BEGIN
    IF NEW.panel_id IS NOT NULL AND NOT EXISTS (SELECT 1
                                                FROM judging_panels p
                                                WHERE p.id = NEW.panel_id
                                                  AND p.competition_id = NEW.competition_id) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Judging panel must belong to the round competition';
    END IF;
END;
