package ma.emsi.madrassa.utilisateurs.service;

import ma.emsi.madrassa.utilisateurs.dto.AuthResponse;
import ma.emsi.madrassa.utilisateurs.dto.ConnexionRequest;
import ma.emsi.madrassa.utilisateurs.dto.InscriptionRequest;
import ma.emsi.madrassa.utilisateurs.entity.Role;
import ma.emsi.madrassa.utilisateurs.entity.RoleCode;
import ma.emsi.madrassa.utilisateurs.entity.StatutUtilisateur;
import ma.emsi.madrassa.utilisateurs.entity.Utilisateur;
import ma.emsi.madrassa.utilisateurs.exception.BadRequestException;
import ma.emsi.madrassa.utilisateurs.exception.ConflictException;
import ma.emsi.madrassa.utilisateurs.exception.ForbiddenException;
import ma.emsi.madrassa.utilisateurs.exception.UnauthorizedException;
import ma.emsi.madrassa.utilisateurs.mapper.UtilisateurMapper;
import ma.emsi.madrassa.utilisateurs.repository.RoleRepository;
import ma.emsi.madrassa.utilisateurs.repository.UtilisateurRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {

    private final UtilisateurRepository utilisateurRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UtilisateurMapper utilisateurMapper;

    public AuthService(
            UtilisateurRepository utilisateurRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            UtilisateurMapper utilisateurMapper
    ) {
        this.utilisateurRepository = utilisateurRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.utilisateurMapper = utilisateurMapper;
    }

    @Transactional
    public AuthResponse inscription(InscriptionRequest request) {
        String email = normalizeEmail(request.email());
        if (utilisateurRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Un compte existe déjà avec cet email");
        }

        Set<Role> roles = resolveInscriptionRoles(request.roles());

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setId(UUID.randomUUID());
        utilisateur.setNom(request.nom().trim());
        utilisateur.setEmail(email);
        utilisateur.setMotDePasseHash(passwordEncoder.encode(request.motDePasse()));
        utilisateur.setStatut(StatutUtilisateur.ACTIF);
        utilisateur.setDateCreation(LocalDateTime.now());
        utilisateur.setRoles(roles);

        Utilisateur saved = utilisateurRepository.save(utilisateur);
        String token = jwtService.generateToken(saved);
        return new AuthResponse(token, utilisateurMapper.toResponse(saved));
    }

    @Transactional(readOnly = true)
    public AuthResponse connexion(ConnexionRequest request) {
        String email = normalizeEmail(request.email());
        Utilisateur utilisateur = utilisateurRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UnauthorizedException("Identifiants invalides"));

        if (!passwordEncoder.matches(request.motDePasse(), utilisateur.getMotDePasseHash())) {
            throw new UnauthorizedException("Identifiants invalides");
        }

        if (utilisateur.getStatut() == StatutUtilisateur.SUSPENDU) {
            throw new ForbiddenException("Votre compte est suspendu");
        }

        String token = jwtService.generateToken(utilisateur);
        return new AuthResponse(token, utilisateurMapper.toResponse(utilisateur));
    }

    private Set<Role> resolveInscriptionRoles(Set<String> requestedRoles) {
        if (requestedRoles == null || requestedRoles.isEmpty()) {
            Role donateur = roleRepository.findByCode(RoleCode.DONATEUR.name())
                    .orElseThrow(() -> new IllegalStateException("Rôle DONATEUR introuvable"));
            return new HashSet<>(Set.of(donateur));
        }

        Set<String> normalized = new HashSet<>();
        for (String role : requestedRoles) {
            if (role == null || role.isBlank()) {
                throw new BadRequestException("Code de rôle invalide");
            }
            String code = role.trim().toUpperCase(Locale.ROOT);
            if (RoleCode.ADMIN.name().equals(code) || RoleCode.COORDINATEUR.name().equals(code)) {
                throw new ForbiddenException("Impossible de s'auto-attribuer le rôle " + code + " à l'inscription");
            }
            normalized.add(code);
        }

        List<Role> foundRoles = roleRepository.findByCodeIn(normalized);
        if (foundRoles.size() != normalized.size()) {
            throw new BadRequestException("Un ou plusieurs rôles demandés sont invalides");
        }
        return new HashSet<>(foundRoles);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
