package ma.emsi.madrassa.gateway.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class JwtGatewayFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtGatewayFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLES = "X-User-Roles";
    public static final String HEADER_STRUCTURE_ID = "X-Structure-Id";

    private static final Set<String> IDENTITY_HEADERS = Set.of(
            HEADER_USER_ID,
            HEADER_USER_ROLES,
            HEADER_STRUCTURE_ID
    );

    private static final Pattern PUBLIC_BESOIN_DETAIL_PATTERN = Pattern.compile(
            "^/api/v1/besoins/([0-9]+|[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})$"
    );

    private final JwtValidationService jwtValidationService;
    private final ObjectMapper objectMapper;

    public JwtGatewayFilter(JwtValidationService jwtValidationService, ObjectMapper objectMapper) {
        this.jwtValidationService = jwtValidationService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String rawPath = request.getRequestURI();
        String normalizedPath = normalizePath(rawPath);
        String method = request.getMethod();

        if (isInternalPath(rawPath) || isInternalPath(normalizedPath)) {
            writeError(response, HttpStatus.FORBIDDEN, "Accès interdit aux endpoints internes", rawPath);
            return;
        }

        if (HttpMethod.OPTIONS.matches(method)) {
            filterChain.doFilter(request, response);
            return;
        }

        if (isPublicRoute(method, normalizedPath)) {
            HttpServletRequest sanitized = new HeaderMapRequestWrapper(request, IDENTITY_HEADERS, Map.of());
            filterChain.doFilter(sanitized, response);
            return;
        }

        if (!isProtectedApiPath(normalizedPath)) {
            HttpServletRequest sanitized = new HeaderMapRequestWrapper(request, IDENTITY_HEADERS, Map.of());
            filterChain.doFilter(sanitized, response);
            return;
        }

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            writeError(response, HttpStatus.UNAUTHORIZED, "Token JWT manquant ou invalide", rawPath);
            return;
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            writeError(response, HttpStatus.UNAUTHORIZED, "Token JWT manquant ou invalide", rawPath);
            return;
        }

        Claims claims;
        try {
            claims = jwtValidationService.validateAndParseClaims(token);
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Rejet JWT sur {} {} : {}", method, rawPath, ex.getClass().getSimpleName());
            writeError(response, HttpStatus.UNAUTHORIZED, "Token JWT invalide ou expiré", rawPath);
            return;
        }

        Map<String, String> propagatedHeaders = buildPropagatedHeaders(claims);
        HttpServletRequest wrappedRequest = new HeaderMapRequestWrapper(request, IDENTITY_HEADERS, propagatedHeaders);
        filterChain.doFilter(wrappedRequest, response);
    }

    private boolean isInternalPath(String path) {
        return "/internal".equals(path) || path.startsWith("/internal/");
    }

    private boolean isProtectedApiPath(String path) {
        return "/api/v1".equals(path) || path.startsWith("/api/v1/");
    }

    private boolean isPublicRoute(String method, String path) {
        if (HttpMethod.POST.matches(method)) {
            return "/api/v1/auth/inscription".equals(path)
                    || "/api/v1/auth/connexion".equals(path);
        }
        if (HttpMethod.GET.matches(method)) {
            if ("/actuator/health".equals(path) || "/actuator/health/".equals(path)) {
                return true;
            }
            if ("/api/v1/categories".equals(path) || path.startsWith("/api/v1/categories/")) {
                return true;
            }
            if ("/api/v1/besoins".equals(path)) {
                return true;
            }
            return PUBLIC_BESOIN_DETAIL_PATTERN.matcher(path).matches();
        }
        return false;
    }

    private String normalizePath(String rawPath) {
        try {
            String normalized = URI.create(rawPath).normalize().getPath();
            if (normalized.length() > 1 && normalized.endsWith("/")) {
                return normalized.substring(0, normalized.length() - 1);
            }
            return normalized;
        } catch (IllegalArgumentException ex) {
            return rawPath;
        }
    }

    private Map<String, String> buildPropagatedHeaders(Claims claims) {
        Map<String, String> headers = new LinkedHashMap<>();

        String subject = claims.getSubject();
        if (subject != null && !subject.isBlank()) {
            headers.put(HEADER_USER_ID, subject);
        }

        Object rawRoles = claims.get("roles");
        if (rawRoles instanceof List<?> roleList && !roleList.isEmpty()) {
            String joinedRoles = roleList.stream()
                    .map(String::valueOf)
                    .filter(r -> !r.isBlank())
                    .collect(Collectors.joining(","));
            if (!joinedRoles.isEmpty()) {
                headers.put(HEADER_USER_ROLES, joinedRoles);
            }
        }

        String structureId = claims.get("structureId", String.class);
        if (structureId != null && !structureId.isBlank()) {
            headers.put(HEADER_STRUCTURE_ID, structureId);
        }

        return headers;
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String message, String path)
            throws IOException {
        GatewayErrorResponse body = new GatewayErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                path
        );
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
