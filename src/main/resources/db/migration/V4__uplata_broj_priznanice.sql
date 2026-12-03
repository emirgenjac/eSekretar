-- =====================================================================
-- eSekretar - V4 broj priznanice uz uplatu
-- N-04 / FR-12, mockup D06-06 (polje "Br. priznanice")
-- =====================================================================

ALTER TABLE uplata
    ADD COLUMN broj_priznanice VARCHAR(50) NULL COMMENT 'broj priznanice blagajne, npr. PR-2026-0412'
        AFTER datum_uplate;
