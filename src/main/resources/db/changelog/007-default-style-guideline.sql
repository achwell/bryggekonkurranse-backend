--liquibase formatted sql

--changeset bryggerkonkurranse:007-default-style-guideline
INSERT INTO style_guideline_settings (id, default_guideline_id)
VALUES ('00000000-0000-0000-0000-000000000001',
    (SELECT id FROM style_guidelines WHERE id = '129e9e59-3e19-5934-806b-3c608799805c'));
