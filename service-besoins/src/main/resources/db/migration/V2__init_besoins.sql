CREATE TABLE categorie_materiel (
    id SERIAL PRIMARY KEY,
    libelle VARCHAR(100) NOT NULL UNIQUE,
    unite_par_defaut VARCHAR(50) NOT NULL
);

INSERT INTO categorie_materiel (libelle, unite_par_defaut) VALUES
    ('Cahiers', 'cahiers'),
    ('Livres', 'livres'),
    ('Fournitures scolaires', 'unités'),
    ('Matériel informatique', 'équipements');

CREATE TABLE besoin (
    id UUID PRIMARY KEY,
    structure_id UUID NOT NULL,
    categorie_id INT NOT NULL REFERENCES categorie_materiel(id),
    titre VARCHAR(150) NOT NULL,
    description TEXT,
    quantite_demandee INT NOT NULL CHECK (quantite_demandee > 0),
    unite VARCHAR(50) NOT NULL,
    priorite VARCHAR(20) NOT NULL CHECK (priorite IN ('BASSE', 'NORMALE', 'HAUTE', 'URGENTE')),
    region VARCHAR(100) NOT NULL,
    ville VARCHAR(100) NOT NULL,
    echeance DATE NULL,
    statut VARCHAR(30) NOT NULL DEFAULT 'BROUILLON' CHECK (statut IN ('BROUILLON', 'PUBLIE', 'CLOTURE', 'ANNULE')),
    version BIGINT NOT NULL DEFAULT 0,
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_besoin_categorie_id ON besoin(categorie_id);
CREATE INDEX idx_besoin_region ON besoin(region);
CREATE INDEX idx_besoin_ville ON besoin(ville);
CREATE INDEX idx_besoin_priorite ON besoin(priorite);
CREATE INDEX idx_besoin_statut ON besoin(statut);
CREATE INDEX idx_besoin_structure_id ON besoin(structure_id);
