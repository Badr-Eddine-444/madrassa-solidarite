package ma.emsi.madrassa.utilisateurs;

import io.jsonwebtoken.Claims;
import ma.emsi.madrassa.utilisateurs.dto.ConnexionRequest;
import ma.emsi.madrassa.utilisateurs.dto.CreateStructureRequest;
import ma.emsi.madrassa.utilisateurs.dto.InscriptionRequest;
import ma.emsi.madrassa.utilisateurs.dto.MotifRequest;
import ma.emsi.madrassa.utilisateurs.dto.SuspendreStructureRequest;
import ma.emsi.madrassa.utilisateurs.dto.SuspendreUtilisateurRequest;
import ma.emsi.madrassa.utilisateurs.dto.UpdateProfilRequest;
import ma.emsi.madrassa.utilisateurs.dto.UpdateRolesRequest;
import ma.emsi.madrassa.utilisateurs.entity.Role;
import ma.emsi.madrassa.utilisateurs.entity.RoleCode;
import ma.emsi.madrassa.utilisateurs.entity.StatutUtilisateur;
import ma.emsi.madrassa.utilisateurs.entity.TypeStructure;
import ma.emsi.madrassa.utilisateurs.entity.Utilisateur;
import ma.emsi.madrassa.utilisateurs.repository.RoleRepository;
import ma.emsi.madrassa.utilisateurs.repository.StructureBeneficiaireRepository;
import ma.emsi.madrassa.utilisateurs.repository.UtilisateurRepository;
import ma.emsi.madrassa.utilisateurs.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UtilisateursStructuresIntegrationTest {

    private static final String PASSWORD = "Password123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Autowired
    private StructureBeneficiaireRepository structureRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void cleanDatabase() {
        utilisateurRepository.deleteAll();
        structureRepository.deleteAll();
    }

    @Test
    void inscriptionEtConnexionReussiesAvecJwtValide() throws Exception {
        InscriptionRequest inscription = new InscriptionRequest(
                "Amina Benali",
                "amina@madrassa.ma",
                PASSWORD,
                null
        );

        MvcResult inscriptionResult = mockMvc.perform(post("/api/v1/auth/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inscription)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.utilisateur.email").value("amina@madrassa.ma"))
                .andExpect(jsonPath("$.utilisateur.statut").value("ACTIF"))
                .andExpect(jsonPath("$.utilisateur.roles[0]").value("DONATEUR"))
                .andReturn();

        JsonNode inscriptionJson = objectMapper.readTree(inscriptionResult.getResponse().getContentAsString());
        String userId = inscriptionJson.get("utilisateur").get("id").asString();
        String token = inscriptionJson.get("token").asString();

        Claims claims = jwtService.parseClaims(token);
        assertThat(claims.getSubject()).isEqualTo(userId);
        assertThat(claims.get("email", String.class)).isEqualTo("amina@madrassa.ma");
        assertThat(claims.get("roles", List.class)).containsExactly("DONATEUR");
        assertThat(claims.getIssuedAt()).isNotNull();
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());

        ConnexionRequest connexion = new ConnexionRequest("amina@madrassa.ma", PASSWORD);
        MvcResult connexionResult = mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(connexion)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.utilisateur.id").value(userId))
                .andReturn();

        String loginToken = objectMapper.readTree(connexionResult.getResponse().getContentAsString())
                .get("token").asString();

        mockMvc.perform(get("/api/v1/utilisateurs/moi")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("amina@madrassa.ma"))
                .andExpect(jsonPath("$.nom").value("Amina Benali"));

        UpdateProfilRequest update = new UpdateProfilRequest("Amina Updated", null);
        mockMvc.perform(put("/api/v1/utilisateurs/moi")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Amina Updated"));
    }

    @Test
    void inscriptionAvecRoleAdminInterdite() throws Exception {
        InscriptionRequest inscription = new InscriptionRequest(
                "Fake Admin",
                "fakeadmin@madrassa.ma",
                PASSWORD,
                Set.of("ADMIN")
        );

        mockMvc.perform(post("/api/v1/auth/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inscription)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/inscription"));
    }

    @Test
    void inscriptionAvecRoleCoordinateurInterdite() throws Exception {
        InscriptionRequest inscription = new InscriptionRequest(
                "Fake Coordinateur",
                "fakecoord@madrassa.ma",
                PASSWORD,
                Set.of("COORDINATEUR")
        );

        mockMvc.perform(post("/api/v1/auth/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inscription)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/inscription"));
    }

    @Test
    void connexionCompteSuspenduRefusee403() throws Exception {
        Utilisateur suspended = createUser("Karim Suspendu", "karim@madrassa.ma", PASSWORD,
                StatutUtilisateur.SUSPENDU, RoleCode.DONATEUR);
        assertThat(suspended.getStatut()).isEqualTo(StatutUtilisateur.SUSPENDU);

        ConnexionRequest connexion = new ConnexionRequest("karim@madrassa.ma", PASSWORD);
        mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(connexion)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/connexion"));
    }

    @Test
    void rejet401SansJwtOuAvecJwtInvalideSurProfil() throws Exception {
        mockMvc.perform(get("/api/v1/utilisateurs/moi"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value("/api/v1/utilisateurs/moi"));

        mockMvc.perform(get("/api/v1/utilisateurs/moi")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void nonAdminRefuse403SurValidationStructure() throws Exception {
        Utilisateur user = createUser("Youssef Rep", "youssef@madrassa.ma", PASSWORD,
                StatutUtilisateur.ACTIF, RoleCode.DONATEUR);
        String userToken = jwtService.generateToken(user);

        String structureId = createStructure(userToken, "École Al Amal", TypeStructure.ECOLE);

        mockMvc.perform(put("/api/v1/admin/structures/{id}/valider", structureId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.path").value("/api/v1/admin/structures/" + structureId + "/valider"));
    }

    @Test
    void validationAdminReussieEtReponseInterneValideeTrue() throws Exception {
        Utilisateur rep = createUser("Salma Rep", "salma@madrassa.ma", PASSWORD,
                StatutUtilisateur.ACTIF, RoleCode.DONATEUR);
        Utilisateur autre = createUser("Autre User", "autre@madrassa.ma", PASSWORD,
                StatutUtilisateur.ACTIF, RoleCode.DONATEUR);
        Utilisateur admin = createUser("Admin Madrassa", "admin@madrassa.ma", PASSWORD,
                StatutUtilisateur.ACTIF, RoleCode.ADMIN);

        String repToken = jwtService.generateToken(rep);
        String autreToken = jwtService.generateToken(autre);
        String adminToken = jwtService.generateToken(admin);

        String structureId = createStructure(repToken, "Association Nour", TypeStructure.ASSOCIATION);

        // Deuxième création refusée (409)
        CreateStructureRequest secondRequest = new CreateStructureRequest(
                "École Bis", TypeStructure.ECOLE, "Rabat-Salé-Kénitra", "Rabat", "0600000001"
        );
        mockMvc.perform(post("/api/v1/structures")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + repToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(secondRequest)))
                .andExpect(status().isConflict());

        // Représentant rattaché et admin autorisés ; autre utilisateur refusé (403)
        mockMvc.perform(get("/api/v1/structures/{id}", structureId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + repToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"));

        mockMvc.perform(get("/api/v1/structures/{id}", structureId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + autreToken))
                .andExpect(status().isForbidden());

        // Consultation admin des structures (avec filtre statut) et des utilisateurs
        mockMvc.perform(get("/api/v1/admin/structures")
                        .param("statut", "EN_ATTENTE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(structureId));

        mockMvc.perform(get("/api/v1/admin/structures")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + repToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/utilisateurs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        // Endpoint interne avant validation : validee = false
        mockMvc.perform(get("/internal/structures/{id}", structureId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(structureId))
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.validee").value(false));

        // Refus sans motif : 400
        mockMvc.perform(put("/api/v1/admin/structures/{id}/refuser", structureId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MotifRequest("   "))))
                .andExpect(status().isBadRequest());

        // Refus avec motif valide
        mockMvc.perform(put("/api/v1/admin/structures/{id}/refuser", structureId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MotifRequest("Dossier incomplet"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REFUSEE"))
                .andExpect(jsonPath("$.motif").value("Dossier incomplet"));

        // Validation ADMIN (audit non bloquant même si service audit absent sur port 19999)
        mockMvc.perform(put("/api/v1/admin/structures/{id}/valider", structureId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("VALIDEE"))
                .andExpect(jsonPath("$.dateValidation").isNotEmpty())
                .andExpect(jsonPath("$.motif").value(nullValue()));

        // Endpoint interne après validation : validee = true
        mockMvc.perform(get("/internal/structures/{id}", structureId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(structureId))
                .andExpect(jsonPath("$.nom").value("Association Nour"))
                .andExpect(jsonPath("$.type").value("ASSOCIATION"))
                .andExpect(jsonPath("$.statut").value("VALIDEE"))
                .andExpect(jsonPath("$.validee").value(true));

        // Suspension structure
        mockMvc.perform(put("/api/v1/admin/structures/{id}/suspendre", structureId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SuspendreStructureRequest("Contrôle"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("SUSPENDUE"))
                .andExpect(jsonPath("$.motif").value("Contrôle"));

        mockMvc.perform(get("/internal/structures/{id}", structureId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validee").value(false));

        // Mise à jour des rôles et suspension/réactivation utilisateur
        mockMvc.perform(put("/api/v1/admin/utilisateurs/{id}/roles", autre.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateRolesRequest(Set.of("COORDINATEUR")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("COORDINATEUR"));

        mockMvc.perform(put("/api/v1/admin/utilisateurs/{id}/suspendre", autre.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SuspendreUtilisateurRequest(StatutUtilisateur.SUSPENDU))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("SUSPENDU"));
    }

    private String createStructure(String token, String nom, TypeStructure type) throws Exception {
        CreateStructureRequest request = new CreateStructureRequest(
                nom,
                type,
                "Rabat-Salé-Kénitra",
                "Rabat",
                "0600000000"
        );
        MvcResult result = mockMvc.perform(post("/api/v1/structures")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asString();
    }

    private Utilisateur createUser(
            String nom,
            String email,
            String rawPassword,
            StatutUtilisateur statut,
            RoleCode roleCode
    ) {
        Role role = roleRepository.findByCode(roleCode.name())
                .orElseThrow(() -> new IllegalStateException("Rôle introuvable : " + roleCode));

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setId(UUID.randomUUID());
        utilisateur.setNom(nom);
        utilisateur.setEmail(email);
        utilisateur.setMotDePasseHash(passwordEncoder.encode(rawPassword));
        utilisateur.setStatut(statut);
        utilisateur.setDateCreation(LocalDateTime.now());
        utilisateur.setRoles(new HashSet<>(Set.of(role)));
        return utilisateurRepository.save(utilisateur);
    }
}
