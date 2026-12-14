-- Sprint 2 — Entité Affectation, pivot Don <-> Besoin (RM-04, RM-05, RM-06 ; référentiel §6.3)
-- besoin_id / structure_id : références logiques inter-services (UUID), aucune FK SQL externe.
-- operation_id : FK interne, utilisée à partir du Sprint 3 (opérations de distribution).

CREATE TABLE affectation (
    id               UUID         PRIMARY KEY,
    don_id           UUID         NOT NULL REFERENCES don(id),
    besoin_id        UUID         NOT NULL,
    structure_id     UUID         NOT NULL,
    operation_id     UUID,
    quantite_affectee INTEGER     NOT NULL CHECK (quantite_affectee > 0),
    quantite_acceptee INTEGER     CHECK (quantite_acceptee >= 0),
    decision         VARCHAR(30)  NOT NULL DEFAULT 'EN_ATTENTE',
    motif_decision   VARCHAR(500),
    date_decision    TIMESTAMPTZ,
    decide_par       UUID,
    statut           VARCHAR(30)  NOT NULL DEFAULT 'PROPOSEE',
    version          BIGINT       NOT NULL DEFAULT 0,
    date_creation    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    date_modification TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_affectation_quantites CHECK (
        quantite_acceptee IS NULL OR quantite_acceptee <= quantite_affectee
    ),
    CONSTRAINT ck_affectation_decision_coherence CHECK (
        NOT (decision = 'REFUSEE' AND quantite_acceptee IS NOT NULL AND quantite_acceptee <> 0)
    )
);

CREATE INDEX idx_affectation_don       ON affectation (don_id);
CREATE INDEX idx_affectation_besoin    ON affectation (besoin_id);
CREATE INDEX idx_affectation_structure ON affectation (structure_id);
CREATE INDEX idx_affectation_decision  ON affectation (decision);
CREATE INDEX idx_affectation_statut    ON affectation (statut);
