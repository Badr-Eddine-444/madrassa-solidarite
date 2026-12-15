-- Sprint 5 — Indicateurs agrégés publics (F9, référentiel §7.3)
-- Table de statistiques alimentaires des vues publiques :
-- AUCUNE donnée personnelle, aucune structure sensible.
-- Unicité sur (cle, categorie_code, region, structure_id) : en PostgreSQL,
-- les deux lignes avec ventilation NULL seraient sinon considérées distinctes ;
-- NULLS NOT DISTINCT (PostgreSQL 15+) les rend égales pour l'unicité.
-- La valeur est recalculée par le service (jamais stockée depuis le client).

CREATE TABLE indicateur_agregat (
    id               UUID        PRIMARY KEY,
    cle              VARCHAR(80) NOT NULL,
    categorie_code   VARCHAR(40),
    region           VARCHAR(100),
    structure_id     UUID,
    valeur           BIGINT      NOT NULL,
    date_modification TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_indicateur_agregat_valeur_positive CHECK (valeur >= 0),
    CONSTRAINT uq_indicateur_agregat_cle_categorie_region_structure
        UNIQUE NULLS NOT DISTINCT (cle, categorie_code, region, structure_id)
);

CREATE INDEX idx_indicateur_agregat_cle ON indicateur_agregat (cle);
