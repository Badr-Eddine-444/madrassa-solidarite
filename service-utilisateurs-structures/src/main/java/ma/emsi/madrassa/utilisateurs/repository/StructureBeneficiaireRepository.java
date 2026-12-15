package ma.emsi.madrassa.utilisateurs.repository;

import ma.emsi.madrassa.utilisateurs.entity.StatutStructure;
import ma.emsi.madrassa.utilisateurs.entity.StructureBeneficiaire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StructureBeneficiaireRepository extends JpaRepository<StructureBeneficiaire, UUID> {
    List<StructureBeneficiaire> findByStatutOrderByNomAsc(StatutStructure statut);

    List<StructureBeneficiaire> findAllByOrderByNomAsc();
}
