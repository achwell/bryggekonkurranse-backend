--liquibase formatted sql

--changeset bryggerkonkurranse:009-original-style-source
-- Existing source rows have no provenance. Protect their contents from replacement.
ALTER TABLE style_version_sources
    ADD COLUMN original_file BOOLEAN NOT NULL DEFAULT TRUE;
