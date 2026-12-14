-- Sprint 1 — Référentiel des catégories de matériel (RM-11 : catégories et unités normalisées)
-- Jeu de démonstration ; à ajuster avec l'équipe si le référentiel officiel ajoute des valeurs.

CREATE TABLE categorie_materiel (
    code            VARCHAR(50)  PRIMARY KEY,
    libelle         VARCHAR(120) NOT NULL UNIQUE,
    unite_reference VARCHAR(30)  NOT NULL,
    actif           BOOLEAN      NOT NULL DEFAULT TRUE
);

INSERT INTO categorie_materiel (code, libelle, unite_reference) VALUES
    ('CAHIERS',               'Cahiers',                'piece'),
    ('STYLOS',                'Stylos',                 'piece'),
    ('LIVRES',                'Livres',                 'exemplaire'),
    ('CARTABLES',             'Cartables',              'piece'),
    ('MATERIEL_INFORMATIQUE', 'Materiel informatique',  'piece');
