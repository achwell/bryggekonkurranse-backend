--liquibase formatted sql

--changeset bryggerkonkurranse:009-norbrygg-specialty-entry-fields
UPDATE style_entry_fields f
JOIN beer_styles s ON s.id = f.style_id
JOIN style_categories c ON c.id = s.category_id
SET f.is_required = CASE WHEN f.field_type = 'BASE_STYLE' THEN TRUE ELSE FALSE END
WHERE c.version_id = '4cfcad25-dac7-5be5-859d-0f33ff5d10e6'
    AND c.category_number = 13 AND s.style_code IN ('A', 'B', 'C', 'D')
    AND ((f.label = 'Grunnleggende stil' AND f.field_type = 'BASE_STYLE')
        OR (f.label = 'Tilsetningsstoffer' AND f.field_type = 'TEXT'));

INSERT INTO style_entry_fields (style_id, field_order, field_id, label, field_type, is_required)
SELECT s.id,
    COALESCE(existing.next_order, 0) + ROW_NUMBER() OVER (PARTITION BY s.id ORDER BY f.position) - 1,
    f.field_id, f.label, f.field_type, f.is_required
FROM beer_styles s
JOIN style_categories c ON c.id = s.category_id
CROSS JOIN (
    SELECT NULL AS style_code, 0 AS position, '61c7a3db-a1f8-4cbc-8648-8f2c06c90055' AS field_id,
        'Grunnleggende stil' AS label, 'BASE_STYLE' AS field_type, TRUE AS is_required
    UNION ALL SELECT NULL, 1, '662c8ca1-2afa-470f-8976-016e849c44e6', 'Tilsetningsstoffer', 'TEXT', FALSE
    UNION ALL SELECT 'A', 2, '74df9400-8ad7-48f6-8980-f27dcabf00aa', 'Frukt og grønnsaker', 'TEXT', TRUE
    UNION ALL SELECT 'B', 2, '4139c9dc-7f9d-4162-99f6-4786bb5913a8', 'Krydder og urter', 'TEXT', TRUE
    UNION ALL SELECT 'C', 2, 'b4a9f29e-72a6-48e8-9838-a0430d1ad431', 'Lagringsform og treslag', 'TEXT', FALSE
    UNION ALL SELECT 'C', 3, '3826c6da-387a-4479-a964-d650a15e843c', 'Tidligere innhold i fatet', 'TEXT', FALSE
    UNION ALL SELECT 'D', 2, 'e34096bd-7fd1-45e2-b7c3-339eac5e6819', 'Røykmalt og røykkilde', 'TEXT', FALSE
) f
LEFT JOIN (
    SELECT style_id, MAX(field_order) + 1 AS next_order
    FROM style_entry_fields
    GROUP BY style_id
) existing ON existing.style_id = s.id
WHERE c.version_id = '4cfcad25-dac7-5be5-859d-0f33ff5d10e6'
    AND c.category_number = 13 AND s.style_code IN ('A', 'B', 'C', 'D')
    AND (f.style_code IS NULL OR f.style_code = s.style_code)
    AND NOT EXISTS (
        SELECT 1 FROM style_entry_fields saved
        WHERE saved.style_id = s.id
            AND (saved.field_id = f.field_id OR (saved.label = f.label AND saved.field_type = f.field_type))
    );
