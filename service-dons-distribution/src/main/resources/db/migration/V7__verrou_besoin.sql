-- Sprint 4 — Ligne de contrôle par besoin (RM-06, référentiel §6.5) :
-- sérialise les créations d'affectations concurrentes sur le même besoin.
-- La ligne est créée par le seed et verrouillée (SELECT … FOR UPDATE) par
-- le service ; aucune donnée métier, uniquement l'id du besoin.

CREATE TABLE verrou_besoin (
    besoin_id UUID PRIMARY KEY,
    date_creation TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Une ligne par besoin existant est créée à la demande par le service
-- (INSERT … ON CONFLICT DO NOTHING) si le besoin n'a jamais été verrouillé.
