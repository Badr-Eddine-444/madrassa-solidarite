package ma.emsi.madrassa.dons.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.emsi.madrassa.dons.entity.CategorieMateriel;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategorieMaterielRepository extends JpaRepository<CategorieMateriel, String> {

    Optional<CategorieMateriel> findByCodeAndActifTrue(String code);

    /** Référentiel actif ordonné par libellé (alimente le formulaire de don). */
    List<CategorieMateriel> findByActifTrueOrderByLibelleAsc();
}
