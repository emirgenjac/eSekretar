-- =====================================================================
-- eSekretar - V3 broj odluke UO uz cijenu smještaja
-- N-01 / FR-04, mockup D06-08 (polje "Odluka UO broj")
-- =====================================================================

ALTER TABLE cijena_smjestaja
    ADD COLUMN broj_odluke VARCHAR(50) NULL COMMENT 'broj odluke UO, npr. 01-02-115/27'
        AFTER iznos;
