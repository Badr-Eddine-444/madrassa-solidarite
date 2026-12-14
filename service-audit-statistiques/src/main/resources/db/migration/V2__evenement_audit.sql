-- Sprint 1 — Journal d'audit (RM-12, append-only : jamais d'UPDATE ni de DELETE)
-- id est fourni par l'émetteur et sert de clé d'idempotence.

CREATE TABLE evenement_audit (
    id             UUID         PRIMARY KEY,
    source_service VARCHAR(60)  NOT NULL,
    acteur_id      UUID,
    action         VARCHAR(80)  NOT NULL,
    cible_type     VARCHAR(60)  NOT NULL,
    cible_id       VARCHAR(100) NOT NULL,
    details        TEXT,
    horodatage     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_action     ON evenement_audit (action);
CREATE INDEX idx_audit_cible      ON evenement_audit (cible_type, cible_id);
CREATE INDEX idx_audit_horodatage ON evenement_audit (horodatage);
CREATE INDEX idx_audit_acteur     ON evenement_audit (acteur_id);
