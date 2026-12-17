package ma.emsi.madrassa.dons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Sprint 6 — charge + concurrence (jeu ~1000 dons, référentiel du guide
 * personnel). Vérifie sur PostgreSQL réel :
 * <ol>
 *   <li>insertion de 1000 dons + 1000 affectations (JDBC batch) ;</li>
 *   <li>courses concurrentes : 16 threads × créations d'affectations sur des
 *       dons différents mais le MÊME besoin → la somme affectée ne dépasse
 *       jamais le besoin résiduel (RM-06, verrou par besoin Sprint 4) ;</li>
 *   <li>réceptions concurrentes sur la même affectation → cumul ≤ accepté
 *       (RM-08, verrou pessimiste).</li>
 * </ol>
 * Le faux service-besoins expose un besoin de 500 unités : 16 threads de 40
 * unités visent 640 > 500 → exactement 12 créations réussissent (480) et 4
 * reçoivent 409. Les réceptions utilisent un plafond de 30 pour 20+10+5 = 35
 * attendus (2 créées, 1 refusée).
 */
@SpringBootTest(
        properties = {
            "app.audit.base-url=http://localhost:18084",
            "app.besoins.base-url=http://localhost:18082"
        })
@AutoConfigureMockMvc
@Testcontainers
class ChargeConcurrenceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    static final UUID STRUCTURE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    static final UUID BESOIN_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    static final int NOMBRE_DONS = 1000;

    static HttpServer fauxBesoins;

    @TestConfiguration
    static class ConfigBesoins {

        @Bean
        @Primary
        ma.emsi.madrassa.dons.client.BesoinsClient besoinsClient() {
            return new ma.emsi.madrassa.dons.client.BesoinsClient(
                    "http://localhost:" + fauxBesoins.getAddress().getPort());
        }

        @Bean
        @Primary
        ma.emsi.madrassa.dons.client.StructuresClient structuresClient() {
            return new ma.emsi.madrassa.dons.client.StructuresClient(
                    "http://localhost:" + fauxBesoins.getAddress().getPort());
        }
    }

    @BeforeAll
    static void demarrerFauxBesoins() throws Exception {
        fauxBesoins = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fauxBesoins.createContext(
                "/internal/besoins/",
                exchange -> {
                    String path = exchange.getRequestURI().getPath();
                    String id = path.substring(path.lastIndexOf('/') + 1);
                    String body;
                    int code;
                    if (BESOIN_ID.toString().equals(id)) {
                        code = 200;
                        body = """
                                {"id":"%s","structureId":"%s","categorieId":1,
                                 "categorieLibelle":"Cahiers","titre":"Cahiers pour l'école",
                                 "unite":"piece","quantiteDemandee":500,"statut":"PUBLIE"}
                                """
                                .formatted(BESOIN_ID, STRUCTURE_ID);
                    } else {
                        code = 404;
                        body = "{}";
                    }
                    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(code, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                });
        // RM-01 : faux 8081 — la structure du besoin est validée.
        fauxBesoins.createContext(
                "/internal/structures/",
                exchange -> {
                    String path = exchange.getRequestURI().getPath();
                    String id = path.substring(path.lastIndexOf('/') + 1);
                    String body;
                    int code;
                    if (STRUCTURE_ID.toString().equals(id)) {
                        code = 200;
                        body = """
                                {"id":"%s","nom":"Ecole test","type":"ECOLE",
                                 "statut":"VALIDEE","validee":true}
                                """
                                .formatted(STRUCTURE_ID);
                    } else {
                        code = 404;
                        body = "{}";
                    }
                    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(code, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                });
        fauxBesoins.start();
    }

    @AfterAll
    static void arreterFauxBesoins() {
        if (fauxBesoins != null) {
            fauxBesoins.stop(0);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private javax.sql.DataSource dataSource;

    @BeforeEach
    void nettoyer() {
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.update("delete from confirmation_reception");
        jdbc.update("update affectation set operation_id = null");
        jdbc.update("delete from affectation");
        jdbc.update("delete from operation_distribution");
        jdbc.update("delete from verrou_besoin");
        jdbc.update("delete from don");
    }

    /**
     * Insère N dons seuls (aucune affectation — le besoin testé part donc à
     * résiduel plein), en batch JDBC. Retourne les ids de dons semés.
     */
    private List<UUID> semerDons(int n) {
        var jdbc = new JdbcTemplate(dataSource);
        Instant maintenant = Instant.now();
        List<UUID> donIds = new ArrayList<>(n);
        List<Object[]> dons = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            UUID donId = UUID.randomUUID();
            donIds.add(donId);
            dons.add(new Object[] {
                donId, UUID.randomUUID() /* donateur */, "CAHIERS", 40, 0, 0, 0, "piece", "PROPOSE",
                Timestamp.from(maintenant)
            });
        }
        jdbc.batchUpdate(
                """
                insert into don (id, donateur_id, categorie_code, quantite_proposee,
                                 quantite_acceptee, quantite_affectee, quantite_recue,
                                 unite, statut, date_creation)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                dons);
        return donIds;
    }

    /** Un don + une affectation acceptée de 30 (statut EN_COLLECTE), pour les réceptions concurrentes. */
    private UUID semerAffectationAcceptee() {
        var jdbc = new JdbcTemplate(dataSource);
        Instant maintenant = Instant.now();
        UUID donId = UUID.randomUUID();
        UUID affectationId = UUID.randomUUID();
        jdbc.update(
                """
                insert into don (id, donateur_id, categorie_code, quantite_proposee,
                                 quantite_acceptee, quantite_affectee, quantite_recue,
                                 unite, statut, date_creation)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                donId, UUID.randomUUID(), "CAHIERS", 40, 30, 30, 0, "piece", "AFFECTE",
                Timestamp.from(maintenant));
        jdbc.update(
                """
                insert into affectation (id, don_id, besoin_id, structure_id, quantite_affectee,
                                         quantite_acceptee, decision, statut, date_creation, date_modification)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                affectationId, donId, BESOIN_ID, STRUCTURE_ID, 30, 30, "ACCEPTEE", "EN_COLLECTE",
                Timestamp.from(maintenant), Timestamp.from(maintenant));
        return affectationId;
    }

    @Test
    void charge1000Dons_coursesConcurrentes_invariantsRespectes() throws Exception {
        // Charge de semage : 1000 dons seuls (aucune affectation → résiduel plein).
        semerDons(NOMBRE_DONS);

        Integer donsEnBase =
                new JdbcTemplate(dataSource).queryForObject("select count(*) from don", Integer.class);
        assertThat(donsEnBase).isEqualTo(NOMBRE_DONS);

        // ---- Course 1 : affectations concurrentes sur le même besoin (RM-06) ----
        // 16 threads × 40 unités = 640 visés sur un besoin de 500. Chaque thread
        // utilise un don semé frais (40 unités disponibles chacune) : exactement
        // 12 créations doivent réussir (480) et 4 recevoir 409.
        int threads = 16;
        int quantiteParThread = 40;
        List<UUID> donsDeCourse = semerDons(threads);
        var coordonne = new CountDownLatch(1);
        var termine = new CountDownLatch(threads);
        var creees = new AtomicInteger();
        var conflits = new AtomicInteger();
        var erreurs = new CopyOnWriteArrayList<String>();

        var pool = Executors.newFixedThreadPool(threads);
        try {
            for (int i = 0; i < threads; i++) {
                UUID donId = donsDeCourse.get(i);
                pool.submit(() -> {
                    try {
                        coordonne.await();
                        var reponse = mockMvc
                                .perform(post("/api/v1/affectations")
                                        .header("X-User-Id", UUID.randomUUID())
                                        .header("X-User-Roles", "COORDINATEUR")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"donId\":\"" + donId
                                                + "\",\"besoinId\":\"" + BESOIN_ID
                                                + "\",\"quantite\":" + quantiteParThread + "}"))
                                .andReturn();
                        int statut = reponse.getResponse().getStatus();
                        if (statut == 201) {
                            creees.incrementAndGet();
                        } else if (statut == 409) {
                            conflits.incrementAndGet();
                        } else {
                            erreurs.add("statut inattendu " + statut + " : "
                                    + reponse.getResponse().getContentAsString());
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        erreurs.add("interrompu");
                    } catch (Exception e) {
                        erreurs.add("échec : " + e);
                    } finally {
                        termine.countDown();
                    }
                });
            }
            coordonne.countDown();
            assertThat(termine.await(120, TimeUnit.SECONDS))
                    .as("toutes les courses doivent finir dans le délai")
                    .isTrue();
        } finally {
            pool.shutdownNow();
        }

        assertThat(erreurs).as("aucune erreur inattendue").isEmpty();
        assertThat(creees.get()).isEqualTo(12);
        assertThat(conflits.get()).isEqualTo(4);

        // ---- Invariant RM-06 : la somme réservée sur le besoin ne dépasse jamais 500 ----
        Integer sommeReservee = new JdbcTemplate(dataSource)
                .queryForObject(
                        """
                        select coalesce(sum(quantite_affectee), 0) from affectation
                        where besoin_id = ? and decision <> 'REFUSEE' and statut <> 'ANNULEE'
                        """,
                        Integer.class,
                        BESOIN_ID);
        assertThat(sommeReservee).isLessThanOrEqualTo(500);
        assertThat(sommeReservee).isEqualTo(creees.get() * quantiteParThread);
    }

    @Test
    void receptionsConcurrentes_cumulJamaisDepasse() throws Exception {
        // Une affectation acceptée de 30 ; 3 réceptions concurrentes de 20/10/5
        // (35 au total) : 2 réussissent (30), 1 reçoit 409 (RM-08).
        UUID affectationId = semerAffectationAcceptee();

        int threads = 3;
        int[] quantites = {20, 10, 5};
        var coordonne = new CountDownLatch(1);
        var termine = new CountDownLatch(threads);
        var creees = new AtomicInteger();
        var conflits = new AtomicInteger();
        var erreurs = new CopyOnWriteArrayList<String>();
        var representantId = UUID.randomUUID();

        var pool = Executors.newFixedThreadPool(threads);
        try {
            for (int i = 0; i < threads; i++) {
                int quantite = quantites[i];
                pool.submit(() -> {
                    try {
                        coordonne.await();
                        var reponse = mockMvc
                                .perform(post("/api/v1/affectations/" + affectationId + "/receptions")
                                        .header("X-User-Id", representantId)
                                        .header("X-User-Roles", "REPRESENTANT")
                                        .header("X-Structure-Id", STRUCTURE_ID)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"quantiteRecue\":" + quantite
                                                + ",\"dateReception\":\"2026-12-20\"}"))
                                .andReturn();
                        int statut = reponse.getResponse().getStatus();
                        if (statut == 201) {
                            creees.incrementAndGet();
                        } else if (statut == 409) {
                            conflits.incrementAndGet();
                        } else {
                            erreurs.add("statut inattendu " + statut + " : "
                                    + reponse.getResponse().getContentAsString());
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        erreurs.add("interrompu");
                    } catch (Exception e) {
                        erreurs.add("échec : " + e);
                    } finally {
                        termine.countDown();
                    }
                });
            }
            coordonne.countDown();
            assertThat(termine.await(60, TimeUnit.SECONDS)).isTrue();
        } finally {
            pool.shutdownNow();
        }

        assertThat(erreurs).as("aucune erreur inattendue").isEmpty();
        assertThat(creees.get()).isEqualTo(2);
        assertThat(conflits.get()).isEqualTo(1);

        Long cumul = new JdbcTemplate(dataSource)
                .queryForObject(
                        "select coalesce(sum(quantite_recue), 0) from confirmation_reception where affectation_id = ?",
                        Long.class,
                        affectationId);
        assertThat(cumul).isLessThanOrEqualTo(30);
    }
}
