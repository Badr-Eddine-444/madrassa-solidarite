package ma.emsi.madrassa.gateway;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "jwt.secret=TestJwtSecretKeyForGatewayTests2026Madrassa!"
)
class GatewaySecurityIntegrationTest {

    private static HttpServer stubBackend;
    private static final AtomicInteger BACKEND_CALLS = new AtomicInteger();
    private static final AtomicReference<String> LAST_PATH = new AtomicReference<>();
    private static final AtomicReference<Map<String, String>> LAST_HEADERS = new AtomicReference<>(Map.of());

    @LocalServerPort
    private int port;

    @Value("${jwt.secret}")
    private String jwtSecret;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @DynamicPropertySource
    static void registerBackendUrls(DynamicPropertyRegistry registry) throws IOException {
        if (stubBackend == null) {
            stubBackend = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubBackend.createContext("/", exchange -> {
                BACKEND_CALLS.incrementAndGet();
                LAST_PATH.set(exchange.getRequestURI().getPath());
                Map<String, String> capturedHeaders = new HashMap<>();
                exchange.getRequestHeaders().forEach((k, v) -> {
                    if (!v.isEmpty()) {
                        capturedHeaders.put(k.toLowerCase(), v.get(0));
                    }
                });
                LAST_HEADERS.set(capturedHeaders);

                byte[] body = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                }
            });
            stubBackend.start();
        }
        String baseUrl = "http://127.0.0.1:" + stubBackend.getAddress().getPort();
        registry.add("services.utilisateurs-url", () -> baseUrl);
        registry.add("services.besoins-url", () -> baseUrl);
        registry.add("services.dons-url", () -> baseUrl);
        registry.add("services.audit-url", () -> baseUrl);
    }

    @AfterAll
    static void stopBackend() {
        if (stubBackend != null) {
            stubBackend.stop(0);
            stubBackend = null;
        }
    }

    @BeforeEach
    void resetStub() {
        BACKEND_CALLS.set(0);
        LAST_PATH.set(null);
        LAST_HEADERS.set(Map.of());
    }

    @Test
    void requeteInterneBloquee403() throws Exception {
        HttpResponse<String> response = sendGet("/internal/structures/123", null);

        assertThat(response.statusCode()).isEqualTo(403);
        JsonNode json = objectMapper.readTree(response.body());
        assertThat(json.get("status").asInt()).isEqualTo(403);
        assertThat(json.get("error").asString()).isEqualTo("Forbidden");
        assertThat(json.get("message").asString()).isNotBlank();
        assertThat(json.get("path").asString()).isEqualTo("/internal/structures/123");
        assertThat(BACKEND_CALLS.get()).isZero();
    }

    @Test
    void routesProtegeesSansTokenRejetees401() throws Exception {
        HttpResponse<String> profilResp = sendGet("/api/v1/utilisateurs/moi", null);
        assertThat(profilResp.statusCode()).isEqualTo(401);
        assertUnauthorizedBody(profilResp.body(), "/api/v1/utilisateurs/moi");

        HttpResponse<String> mesBesoinsResp = sendGet("/api/v1/besoins/mes-besoins", null);
        assertThat(mesBesoinsResp.statusCode()).isEqualTo(401);
        assertUnauthorizedBody(mesBesoinsResp.body(), "/api/v1/besoins/mes-besoins");

        HttpRequest postBesoin = HttpRequest.newBuilder()
                .uri(URI.create(url("/api/v1/besoins")))
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build();
        HttpResponse<String> postResp = httpClient.send(postBesoin, HttpResponse.BodyHandlers.ofString());
        assertThat(postResp.statusCode()).isEqualTo(401);
        assertUnauthorizedBody(postResp.body(), "/api/v1/besoins");
        assertThat(BACKEND_CALLS.get()).isZero();
    }

    @Test
    void tokenExpireOuMauvaiseSignatureRejete401() throws Exception {
        String expiredToken = createToken(
                jwtSecret,
                UUID.randomUUID().toString(),
                List.of("DONATEUR"),
                null,
                Instant.now().minusSeconds(60)
        );
        HttpResponse<String> expiredResp = sendGet("/api/v1/utilisateurs/moi", expiredToken);
        assertThat(expiredResp.statusCode()).isEqualTo(401);
        assertUnauthorizedBody(expiredResp.body(), "/api/v1/utilisateurs/moi");

        String wrongKeyToken = createToken(
                "AnotherCompletelyWrongSecretKeyForTesting12345!",
                UUID.randomUUID().toString(),
                List.of("ADMIN"),
                null,
                Instant.now().plusSeconds(3600)
        );
        HttpResponse<String> wrongKeyResp = sendGet("/api/v1/utilisateurs/moi", wrongKeyToken);
        assertThat(wrongKeyResp.statusCode()).isEqualTo(401);
        assertUnauthorizedBody(wrongKeyResp.body(), "/api/v1/utilisateurs/moi");
        assertThat(BACKEND_CALLS.get()).isZero();
    }

    @Test
    void tokenValideRouteEtPropageHeadersUtilisateur() throws Exception {
        String userId = UUID.randomUUID().toString();
        String structureId = UUID.randomUUID().toString();
        String validToken = createToken(
                jwtSecret,
                userId,
                List.of("DONATEUR", "REPRESENTANT"),
                structureId,
                Instant.now().plusSeconds(3600)
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url("/api/v1/utilisateurs/moi")))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken)
                .header("X-User-Id", "spoofed-user")
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(BACKEND_CALLS.get()).isEqualTo(1);
        assertThat(LAST_PATH.get()).isEqualTo("/api/v1/utilisateurs/moi");
        Map<String, String> headers = LAST_HEADERS.get();
        assertThat(headers.get("authorization")).isEqualTo("Bearer " + validToken);
        assertThat(headers.get("x-user-id")).isEqualTo(userId);
        assertThat(headers.get("x-user-roles")).isEqualTo("DONATEUR,REPRESENTANT");
        assertThat(headers.get("x-structure-id")).isEqualTo(structureId);
    }

    @Test
    void routesPubliquesEtCorsPreflightAutorisesSansToken() throws Exception {
        HttpResponse<String> categoriesResp = sendGet("/api/v1/categories", null);
        assertThat(categoriesResp.statusCode()).isEqualTo(200);
        assertThat(LAST_PATH.get()).isEqualTo("/api/v1/categories");

        HttpResponse<String> besoinsListResp = sendGet("/api/v1/besoins", null);
        assertThat(besoinsListResp.statusCode()).isEqualTo(200);

        String besoinId = UUID.randomUUID().toString();
        HttpResponse<String> besoinDetailResp = sendGet("/api/v1/besoins/" + besoinId, null);
        assertThat(besoinDetailResp.statusCode()).isEqualTo(200);

        HttpRequest loginReq = HttpRequest.newBuilder()
                .uri(URI.create(url("/api/v1/auth/connexion")))
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build();
        HttpResponse<String> loginResp = httpClient.send(loginReq, HttpResponse.BodyHandlers.ofString());
        assertThat(loginResp.statusCode()).isEqualTo(200);
        assertThat(LAST_PATH.get()).isEqualTo("/api/v1/auth/connexion");

        HttpResponse<String> healthResp = sendGet("/actuator/health", null);
        assertThat(healthResp.statusCode()).isEqualTo(200);

        HttpRequest preflight = HttpRequest.newBuilder()
                .uri(URI.create(url("/api/v1/utilisateurs/moi")))
                .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> preflightResp = httpClient.send(preflight, HttpResponse.BodyHandlers.ofString());
        assertThat(preflightResp.statusCode()).isEqualTo(200);
        assertThat(preflightResp.headers().firstValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .contains("http://localhost:4200");
    }

    private void assertUnauthorizedBody(String body, String expectedPath) {
        JsonNode json = objectMapper.readTree(body);
        assertThat(json.get("status").asInt()).isEqualTo(401);
        assertThat(json.get("error").asString()).isEqualTo("Unauthorized");
        assertThat(json.get("message").asString()).isNotBlank();
        assertThat(json.get("path").asString()).isEqualTo(expectedPath);
    }

    private HttpResponse<String> sendGet(String path, String bearerToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url(path)))
                .GET();
        if (bearerToken != null) {
            builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String url(String path) {
        return "http://127.0.0.1:" + port + path;
    }

    private String createToken(String secret, String sub, List<String> roles, String structureId, Instant exp) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(sub)
                .claim("roles", roles)
                .claim("structureId", structureId)
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(exp))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }
}
