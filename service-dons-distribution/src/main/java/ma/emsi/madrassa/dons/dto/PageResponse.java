package ma.emsi.madrassa.dons.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/** Réponse paginée commune (guide global §8 : pagination page/size). */
public record PageResponse<T>(
        List<T> contenu, int page, int taille, long totalElements, int totalPages) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
