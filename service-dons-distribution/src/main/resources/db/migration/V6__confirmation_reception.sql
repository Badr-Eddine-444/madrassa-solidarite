-- Sprint 3 — Confirmations de réception, append-only (RM-08, RM-09) :
-- jamais d'UPDATE ni de DELETE ; une erreur se corrige par une nouvelle ligne.
-- Le cumul <= quantite_acceptee est contrôlé dans la transaction applicative.

CREATE TABLE confirmation_reception (
    id                UUID         PRIMARY KEY,
    affectation_id    UUID         NOT NULL REFERENCES affectation(id),
    quantite_recue    INTEGER      NOT NULL CHECK (quantite_recue > 0),
    date_reception    DATE         NOT NULL,
    conforme          BOOLEAN      NOT NULL DEFAULT TRUE,
    commentaire_ecart TEXT,
    confirme_par      UUID         NOT NULL,
    date_creation     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_confirmation_ecart CHECK (
        conforme OR commentaire_ecart IS NOT NULL
    )
);

CREATE INDEX idx_confirmation_affectation ON confirmation_reception (affectation_id);
