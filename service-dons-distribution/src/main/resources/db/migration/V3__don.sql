-- Sprint 1 — Entité Don (RM-03, RM-06, RM-09, §10.2 du cahier des charges v1.3)
-- Aucune clé étrangère vers les autres bases : besoin_cible_id est une référence logique UUID.

CREATE TABLE don (
    id                 UUID          PRIMARY KEY,
    donateur_id        UUID          NOT NULL,
    besoin_cible_id    UUID,
    categorie_code     VARCHAR(50)   NOT NULL REFERENCES categorie_materiel(code),
    quantite_proposee  INTEGER       NOT NULL CHECK (quantite_proposee > 0),
    quantite_acceptee  INTEGER       NOT NULL DEFAULT 0 CHECK (quantite_acceptee >= 0),
    quantite_affectee  INTEGER       NOT NULL DEFAULT 0 CHECK (quantite_affectee >= 0),
    quantite_recue     INTEGER       NOT NULL DEFAULT 0 CHECK (quantite_recue >= 0),
    unite              VARCHAR(30)   NOT NULL,
    etat_descriptif    VARCHAR(500),
    statut             VARCHAR(30)   NOT NULL DEFAULT 'PROPOSE',
    motif_annulation   VARCHAR(500),
    version            BIGINT        NOT NULL DEFAULT 0,
    date_creation      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    date_annulation    TIMESTAMPTZ,
    CONSTRAINT chk_don_quantites CHECK (
        quantite_affectee <= quantite_proposee
        AND quantite_recue <= quantite_affectee
    )
);

CREATE INDEX idx_don_donateur      ON don (donateur_id);
CREATE INDEX idx_don_statut        ON don (statut);
CREATE INDEX idx_don_besoin_cible  ON don (besoin_cible_id) WHERE besoin_cible_id IS NOT NULL;
