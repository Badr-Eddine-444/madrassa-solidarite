-- Harmonisation RM-11 : aligne les 6 catégories et accents avec service-besoins
INSERT INTO categorie_materiel (code, libelle, unite_reference, actif) VALUES
    ('FOURNITURES_SCOLAIRES', 'Fournitures scolaires', 'unités', TRUE);

UPDATE categorie_materiel
SET libelle = 'Matériel informatique'
WHERE code = 'MATERIEL_INFORMATIQUE';
