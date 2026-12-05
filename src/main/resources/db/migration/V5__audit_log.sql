-- =====================================================================
-- eSekretar - V5 audit log (historija promjena)
-- Z-03 / FR-22, UC-23 (Could). ER-model: audit_log nije u V1, dodaje se novom migracijom.
-- Redovi se samo dodaju; aplikacija ih ne mijenja i ne briše.
-- IF NOT EXISTS: restore starijeg backupa vrati flyway_schema_history na V4, a ova tabela ostaje,
-- pa ponovna migracija ne smije pasti.
-- =====================================================================

CREATE TABLE IF NOT EXISTS audit_log (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    vrijeme      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    korisnik_id  BIGINT        NULL COMMENT 'ko je napravio promjenu; NULL = sistem ili nepoznat',
    akcija       VARCHAR(30)   NOT NULL COMMENT 'AkcijaAudita: DODAVANJE, IZMJENA, BRISANJE, PRIJAVA_U_SISTEM...',
    podrucje     VARCHAR(30)   NOT NULL COMMENT 'PodrucjeAudita: STUDENT, PRIJAVA, SMJESTAJ, UPLATA, SOBA...',
    entitet_id   BIGINT        NULL COMMENT 'id reda na koji se odnosi (npr. uplata.id)',
    opis         VARCHAR(1000) NOT NULL,
    PRIMARY KEY (id),
    KEY ix_audit_log_vrijeme (vrijeme),
    KEY ix_audit_log_podrucje (podrucje, entitet_id),
    CONSTRAINT fk_audit_log_korisnik FOREIGN KEY (korisnik_id)
        REFERENCES korisnik (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_hr_0900_ai_ci;
