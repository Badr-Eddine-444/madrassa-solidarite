package ma.emsi.madrassa.dons.repository;

import java.util.List;
import java.util.UUID;
import ma.emsi.madrassa.dons.entity.OperationDistribution;
import ma.emsi.madrassa.dons.entity.StatutOperation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OperationDistributionRepository extends JpaRepository<OperationDistribution, UUID> {

    Page<OperationDistribution> findByStatut(StatutOperation statut, Pageable pageable);

    List<OperationDistribution> findByStatutOrderByDateCreationDesc(StatutOperation statut);
}
