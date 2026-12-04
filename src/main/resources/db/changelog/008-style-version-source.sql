--liquibase formatted sql

--changeset bryggerkonkurranse:008-style-version-source
CREATE TABLE style_version_sources
(
    version_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
    source_json LONGTEXT                                       NOT NULL CHECK (JSON_VALID(source_json)),
    CONSTRAINT fk_style_version_source FOREIGN KEY (version_id)
        REFERENCES style_guideline_versions (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_uca1400_ai_ci;
