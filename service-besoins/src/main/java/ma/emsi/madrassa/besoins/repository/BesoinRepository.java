package ma.emsi.madrassa.besoins.repository;

import ma.emsi.madrassa.besoins.entity.Besoin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface BesoinRepository extends JpaRepository<Besoin, UUID>, JpaSpecificationExecutor<Besoin> {
    List<Besoin> findByStructureIdOrderByDateCreationDesc(UUID structureId);
}
