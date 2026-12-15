package ma.emsi.madrassa.besoins.repository;

import ma.emsi.madrassa.besoins.entity.CategorieMateriel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategorieMaterielRepository extends JpaRepository<CategorieMateriel, Integer> {
    List<CategorieMateriel> findAllByOrderByIdAsc();
}
