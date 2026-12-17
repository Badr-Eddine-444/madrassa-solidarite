package ma.emsi.madrassa.dons.config;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import ma.emsi.madrassa.dons.exception.AuthentificationRequiseException;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Résout {@link UtilisateurCourant} depuis les en-têtes posés par la Gateway
 * (contrat réel de Badr, vérifié dans JwtGatewayFilter) : {@code X-User-Id},
 * {@code X-User-Roles} (liste séparée par virgules), {@code X-Structure-Id}.
 * Fallbacks intégrés : les anciens noms français sont acceptés en lecture le
 * temps de la migration des environnements de test. La Gateway reste la
 * source de vérité (les en-têtes entrants sont neutralisés par le filtre
 * Gateway avant propagation).
 */
@Component
public class UtilisateurCourantArgumentResolver implements HandlerMethodArgumentResolver {

    public static final String HEADER_ID = "X-User-Id";
    public static final String HEADER_ROLES = "X-User-Roles";
    /** Claim structureId du JWT commun (guide global §5), lu depuis la Gateway. */
    public static final String HEADER_STRUCTURE = "X-Structure-Id";

    /** Anciens noms FR (Sprints 1-5), acceptés en repli pour les environnements non migrés. */
    static final String HEADER_ID_LEGACY = "X-Utilisateur-Id";
    static final String HEADER_ROLES_LEGACY = "X-Utilisateur-Roles";

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(UtilisateurCourant.class)
                && parameter.hasParameterAnnotation(UtilisateurConnecte.class);
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        String idHeader = request.getHeader(HEADER_ID);
        if (idHeader == null || idHeader.isBlank()) {
            idHeader = request.getHeader(HEADER_ID_LEGACY);
        }
        try {
            var id = java.util.UUID.fromString(idHeader);
            String rolesHeader = request.getHeader(HEADER_ROLES);
            if (rolesHeader == null) {
                rolesHeader = request.getHeader(HEADER_ROLES_LEGACY);
            }
            Set<String> roles =
                    rolesHeader == null
                            ? Set.of()
                            : Arrays.stream(rolesHeader.split(","))
                                    .map(s -> s.trim().toUpperCase())
                                    .filter(s -> !s.isEmpty())
                                    .collect(Collectors.toSet());
            String structureHeader = request.getHeader(HEADER_STRUCTURE);
            UUID structureId = null;
            if (structureHeader != null && !structureHeader.isBlank()) {
                structureId = UUID.fromString(structureHeader);
            }
            return new UtilisateurCourant(id, roles, structureId);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new AuthentificationRequiseException(
                    "Identité absente : en-tête " + HEADER_ID + " requis");
        }
    }
}
