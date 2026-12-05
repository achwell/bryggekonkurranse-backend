CREATE TRIGGER trg_judging_round_entry_competition
    BEFORE INSERT
    ON judging_round_entries
    FOR EACH ROW
BEGIN
    IF NEW.competition_id IS NULL THEN
        SET NEW.competition_id = (SELECT r.competition_id
                                  FROM judging_rounds r
                                  WHERE r.id = NEW.round_id);
    END IF;
END;

