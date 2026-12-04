--liquibase formatted sql

--changeset bryggerkonkurranse:010-style-source-representation
-- Seeded versions may use a different representation than the current file importer.
ALTER TABLE style_version_sources
    ADD COLUMN import_source_json LONGTEXT
        CHECK (import_source_json IS NULL OR JSON_VALID(import_source_json));
