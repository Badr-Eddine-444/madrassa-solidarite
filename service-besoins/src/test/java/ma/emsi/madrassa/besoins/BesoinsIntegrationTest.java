package ma.emsi.madrassa.besoins;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import ma.emsi.madrassa.besoins.dto.CreateBesoinRequest;
import ma.emsi.madrassa.besoins.dto.UpdateBesoinRequest;
import ma.emsi.madrassa.besoins.entity.PrioriteBesoin;
import ma.emsi.madrassa.besoins.repository.BesoinRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BesoinsIntegrationTest {

    private static HttpServer stubUtilisateurs;
    private static HttpServer stubDons;
    private static final Map<UUID, Boolean> STRUCTURE_VALIDATION = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> COUVERTURES = new ConcurrentHashMap<>();
    private static final AtomicBoolean DONS_AVAILABLE = new AtomicBoolean(true);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BesoinRepository besoinRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @DynamicPropertySource
    static void registerStubUrls(DynamicPropertyRegistry registry) throws IOException {
        if (stubUtilisateurs == null) {
            stubUtilisateurs = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubUtilisateurs.createContext("/internal/structures/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                String idStr = path.substring(path.lastIndexOf('/') + 1);
                Boolean validee = null;
                try {
                    validee = STRUCTURE_VALIDATION.get(UUID.fromString(idStr));
                } catch (IllegalArgumentException ignored) {
                }
                if (validee == null) {
                    exchange.sendResponseHeaders(404, -1);
                    exchange.close();
                    return;
                }
                String statut = validee ? "VALIDEE" : "EN_ATTENTE";
                String json = "{\"id\":\"" + idStr + "\",\"nom\":\"Structure Test\",\"type\":\"ECOLE\",\"statut\":\""
                        + statut + "\",\"validee\":" + validee + "}";
                writeJson(exchange, 200, json);
            });
            stubUtilisateurs.start();
        }
        if (stubDons == null) {
            stubDons = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubDons.createContext("/internal/couvertures", exchange -> {
                if (!DONS_AVAILABLE.get()) {
                    exchange.sendResponseHeaders(503, -1);
                    exchange.close();
                    return;
                }
                String query = exchange.getRequestURI().getQuery();
                StringBuilder sb = new StringBuilder("{");
                boolean first = true;
                if (query != null && query.startsWith("besoinIds=")) {
                    String idsPart = query.substring("besoinIds=".length());
                    for (String rawId : idsPart.split(",")) {
                        try {
                            UUID id = UUID.fromString(rawId);
                            int qty = COUVERTURES.getOrDefault(id, 0);
                            if (!first) {
                                sb.append(',');
                            }
                            sb.append('"').append(id).append("\":").append(qty);
                            first = false;
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                }
                sb.append('}');
                writeJson(exchange, 200, sb.toString());
            });
            stubDons.start();
        }
        registry.add("services.utilisateurs.url", () -> "http://127.0.0.1:" + stubUtilisateurs.getAddress().getPort());
        registry.add("services.dons.url", () -> "http://127.0.0.1:" + stubDons.getAddress().getPort());
    }

    @AfterAll
    static void stopStubs() {
        if (stubUtilisateurs != null) {
            stubUtilisateurs.stop(0);
            stubUtilisateurs = null;
        }
        if (stubDons != null) {
            stubDons.stop(0);
            stubDons = null;
        }
    }

    @BeforeEach
    void resetState() {
        besoinRepository.deleteAll();
        STRUCTURE_VALIDATION.clear();
        COUVERTURES.clear();
        DONS_AVAILABLE.set(true);
    }

    @Test
    void categoriesNormaliseesDisponiblesPubliquement() throws Exception {
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].libelle").value("Cahiers"))
                .andExpect(jsonPath("$[1].libelle").value("Livres"))
                .andExpect(jsonPath("$[2].libelle").value("Fournitures scolaires"))
                .andExpect(jsonPath("$[3].libelle").value("Matériel informatique"))
                .andExpect(jsonPath("$[4].libelle").value("Cartables"))
                .andExpect(jsonPath("$[5].libelle").value("Stylos"));
    }

    @Test
    void creationLitStructureIdDepuisJwtEtRejetteAbsenceOuQuantiteInvalide() throws Exception {
        UUID structureJwt = UUID.randomUUID();
        UUID spoofedStructure = UUID.randomUUID();
        String repToken = generateToken(UUID.randomUUID(), List.of("REPRESENTANT"), structureJwt);
        String noStructureToken = generateToken(UUID.randomUUID(), List.of("DONATEUR"), null);

        // JSON malicieux contenant un structureId différent : ignoré, remplacé par le JWT
        String bodyWithSpoofedStructure = """
                {
                  "structureId": "%s",
                  "categorieId": 1,
                  "titre": "Cahiers 96 pages",
                  "description": "Pour élèves du primaire",
                  "quantiteDemandee": 100,
                  "priorite": "HAUTE",
                  "region": "Rabat-Salé-Kénitra",
                  "ville": "Rabat",
                  "echeance": "2027-01-15"
                }
                """.formatted(spoofedStructure);

        mockMvc.perform(post("/api/v1/besoins")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + repToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithSpoofedStructure))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.structureId").value(structureJwt.toString()))
                .andExpect(jsonPath("$.statut").value("BROUILLON"))
                .andExpect(jsonPath("$.unite").value("cahiers"))
                .andExpect(jsonPath("$.quantiteCouverte").value(0))
                .andExpect(jsonPath("$.etatCouverture").value("NON_COUVERT"));

        // Rejet 403 si structureId absent du JWT
        CreateBesoinRequest validReq = new CreateBesoinRequest(
                1, "Cahiers", null, 20, null, PrioriteBesoin.NORMALE, "Rabat-Salé-Kénitra", "Rabat", null
        );
        mockMvc.perform(post("/api/v1/besoins")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + noStructureToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // Rejet 400 si quantiteDemandee <= 0
        CreateBesoinRequest invalidQtyReq = new CreateBesoinRequest(
                1, "Cahiers", null, 0, null, PrioriteBesoin.NORMALE, "Rabat-Salé-Kénitra", "Rabat", null
        );
        mockMvc.perform(post("/api/v1/besoins")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + repToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidQtyReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void refus403SiAutreStructureModifieOuPublie() throws Exception {
        UUID structureA = UUID.randomUUID();
        UUID structureB = UUID.randomUUID();
        String tokenA = generateToken(UUID.randomUUID(), List.of("REPRESENTANT"), structureA);
        String tokenB = generateToken(UUID.randomUUID(), List.of("REPRESENTANT"), structureB);

        String besoinBId = createBesoin(tokenB, 1, "Besoin B", 50, PrioriteBesoin.HAUTE, "Fès-Meknès", "Fès");

        UpdateBesoinRequest updateReq = new UpdateBesoinRequest(
                1, "Tentative A", null, 10, "cahiers", PrioriteBesoin.BASSE, "Fès-Meknès", "Fès", null
        );
        mockMvc.perform(put("/api/v1/besoins/{id}", besoinBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/besoins/{id}/publier", besoinBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isForbidden());

        // Détail d'un brouillon non autorisé à une autre structure ni sans JWT
        mockMvc.perform(get("/api/v1/besoins/{id}", besoinBId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/besoins/{id}", besoinBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/besoins/{id}", besoinBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk());
    }

    @Test
    void publicationRm01EtTransitionsRm09() throws Exception {
        UUID structureId = UUID.randomUUID();
        String token = generateToken(UUID.randomUUID(), List.of("REPRESENTANT"), structureId);
        STRUCTURE_VALIDATION.put(structureId, false);

        String besoinId = createBesoin(token, 2, "Livres scolaires", 40, PrioriteBesoin.URGENTE,
                "Casablanca-Settat", "Casablanca");

        // RM-01 : structure non validée -> 403
        mockMvc.perform(post("/api/v1/besoins/{id}/publier", besoinId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        // RM-01 : structure validée -> publication réussie (audit non bloquant)
        STRUCTURE_VALIDATION.put(structureId, true);
        mockMvc.perform(post("/api/v1/besoins/{id}/publier", besoinId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("PUBLIE"));

        // Contrat interne /internal/besoins/{id}
        mockMvc.perform(get("/internal/besoins/{id}", besoinId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(besoinId))
                .andExpect(jsonPath("$.structureId").value(structureId.toString()))
                .andExpect(jsonPath("$.categorieId").value(2))
                .andExpect(jsonPath("$.categorieLibelle").value("Livres"))
                .andExpect(jsonPath("$.titre").value("Livres scolaires"))
                .andExpect(jsonPath("$.quantiteDemandee").value(40))
                .andExpect(jsonPath("$.unite").value("livres"))
                .andExpect(jsonPath("$.statut").value("PUBLIE"));

        // Clôture puis rejet 409 sur modification/publication (RM-09)
        mockMvc.perform(post("/api/v1/besoins/{id}/cloturer", besoinId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("CLOTURE"));

        UpdateBesoinRequest updateReq = new UpdateBesoinRequest(
                2, "Modif après clôture", null, 30, "livres", PrioriteBesoin.NORMALE,
                "Casablanca-Settat", "Casablanca", null
        );
        mockMvc.perform(put("/api/v1/besoins/{id}", besoinId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/besoins/{id}/publier", besoinId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict());

        // Annulation d'un deuxième besoin puis rejet 409 sur modification/publication (RM-09)
        String besoin2Id = createBesoin(token, 1, "Cahiers à annuler", 15, PrioriteBesoin.BASSE,
                "Casablanca-Settat", "Casablanca");
        mockMvc.perform(post("/api/v1/besoins/{id}/annuler", besoin2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULE"));

        mockMvc.perform(post("/api/v1/besoins/{id}/publier", besoin2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/v1/besoins/{id}", besoin2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isConflict());
    }

    @Test
    void consultationPubliqueFiltreePagineeEtCouvertureAvecFallback() throws Exception {
        UUID structureId = UUID.randomUUID();
        STRUCTURE_VALIDATION.put(structureId, true);
        String token = generateToken(UUID.randomUUID(), List.of("REPRESENTANT"), structureId);

        String id1 = createBesoin(token, 1, "Cahiers Rabat", 50, PrioriteBesoin.URGENTE, "Rabat-Salé-Kénitra", "Rabat");
        String id2 = createBesoin(token, 4, "PC Portable", 10, PrioriteBesoin.HAUTE, "Rabat-Salé-Kénitra", "Salé");
        createBesoin(token, 1, "Brouillon invisible", 20, PrioriteBesoin.URGENTE, "Rabat-Salé-Kénitra", "Rabat");

        mockMvc.perform(post("/api/v1/besoins/{id}/publier", id1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/besoins/{id}/publier", id2)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        COUVERTURES.put(UUID.fromString(id1), 25);
        COUVERTURES.put(UUID.fromString(id2), 10);

        // Filtres + pagination : retourne uniquement le besoin 1 publié et partiellement couvert
        mockMvc.perform(get("/api/v1/besoins")
                        .param("categorieId", "1")
                        .param("region", "Rabat-Salé-Kénitra")
                        .param("ville", "Rabat")
                        .param("priorite", "URGENTE")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id1))
                .andExpect(jsonPath("$.content[0].quantiteCouverte").value(25))
                .andExpect(jsonPath("$.content[0].etatCouverture").value("PARTIELLEMENT_COUVERT"));

        // Fallback couverture à 0 si service dons indisponible
        DONS_AVAILABLE.set(false);
        mockMvc.perform(get("/api/v1/besoins")
                        .param("ville", "Salé"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id2))
                .andExpect(jsonPath("$.content[0].quantiteCouverte").value(0))
                .andExpect(jsonPath("$.content[0].etatCouverture").value("NON_COUVERT"));

        // /mes-besoins : 401 sans JWT, 200 avec JWT (inclut brouillon + publiés)
        mockMvc.perform(get("/api/v1/besoins/mes-besoins"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/besoins/mes-besoins")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    private String createBesoin(
            String token,
            int categorieId,
            String titre,
            int qty,
            PrioriteBesoin priorite,
            String region,
            String ville
    ) throws Exception {
        CreateBesoinRequest request = new CreateBesoinRequest(
                categorieId,
                titre,
                "Description test",
                qty,
                null,
                priorite,
                region,
                ville,
                LocalDate.now().plusMonths(1)
        );
        MvcResult result = mockMvc.perform(post("/api/v1/besoins")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asString();
    }

    private String generateToken(UUID userId, List<String> roles, UUID structureId) {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", "test@madrassa.ma")
                .claim("roles", roles)
                .claim("structureId", structureId != null ? structureId.toString() : null)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(3600)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    private static void writeJson(com.sun.net.httpserver.HttpExchange exchange, int status, String json)
            throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
