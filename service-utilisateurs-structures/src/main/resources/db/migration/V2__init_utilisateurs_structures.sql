CREATE TABLE structure_beneficiaire (
    id UUID PRIMARY KEY,
    nom VARCHAR(150) NOT NULL,
    type VARCHAR(30) NOT NULL CHECK (type IN ('ECOLE', 'ASSOCIATION')),
    region VARCHAR(100) NOT NULL,
    ville VARCHAR(100) NOT NULL,
    contact VARCHAR(150) NOT NULL,
    statut VARCHAR(30) NOT NULL DEFAULT 'EN_ATTENTE' CHECK (statut IN ('EN_ATTENTE', 'VALIDEE', 'REFUSEE', 'SUSPENDUE')),
    motif TEXT,
    date_validation TIMESTAMP
);

CREATE TABLE utilisateur (
    id UUID PRIMARY KEY,
    nom VARCHAR(120) NOT NULL,
    email VARCHAR(180) NOT NULL UNIQUE,
    mot_de_passe_hash VARCHAR(255) NOT NULL,
    statut VARCHAR(30) NOT NULL DEFAULT 'ACTIF' CHECK (statut IN ('ACTIF', 'SUSPENDU')),
    structure_id UUID NULL REFERENCES structure_beneficiaire(id),
    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE role (
    id SERIAL PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE
);

CREATE TABLE utilisateur_role (
    utilisateur_id UUID NOT NULL REFERENCES utilisateur(id) ON DELETE CASCADE,
    role_id INT NOT NULL REFERENCES role(id) ON DELETE CASCADE,
    PRIMARY KEY (utilisateur_id, role_id)
);

INSERT INTO role (code) VALUES
    ('DONATEUR'),
    ('REPRESENTANT'),
    ('COORDINATEUR'),
    ('ADMIN');
