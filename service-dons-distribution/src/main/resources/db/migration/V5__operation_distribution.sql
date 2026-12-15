-- Sprint 3 — Opérations de distribution (RM-07 : aucune colonne structure_id,
-- les structures se retrouvent à travers les besoins des affectations regroupées)

CREATE TABLE operation_distribution (
    id               UUID         PRIMARY KEY,
    reference        VARCHAR(40)  NOT NULL UNIQUE,
    coordinateur_id  UUID         NOT NULL,
    statut           VARCHAR(30)  NOT NULL DEFAULT 'PLANIFIEE',
    date_prevue      DATE,
    date_cloture     TIMESTAMPTZ,
    notes            TEXT,
    version          BIGINT       NOT NULL DEFAULT 0,
    date_creation    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    date_modification TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_operation_statut CHECK (statut IN ('PLANIFIEE', 'EN_COURS', 'CLOTUREE'))
);

CREATE INDEX idx_operation_statut ON operation_distribution (statut);

-- Regroupement : une affectation appartient à au plus une opération.
ALTER TABLE affectation
    ADD CONSTRAINT fk_affectation_operation
    FOREIGN KEY (operation_id) REFERENCES operation_distribution(id);
