package ma.emsi.madrassa.utilisateurs.service;

import ma.emsi.madrassa.utilisateurs.dto.MotifRequest;
import ma.emsi.madrassa.utilisateurs.dto.StructureResponse;
import ma.emsi.madrassa.utilisateurs.dto.SuspendreStructureRequest;
import ma.emsi.madrassa.utilisateurs.dto.SuspendreUtilisateurRequest;
import ma.emsi.madrassa.utilisateurs.dto.UpdateRolesRequest;
import ma.emsi.madrassa.utilisateurs.dto.UtilisateurResponse;
import ma.emsi.madrassa.utilisateurs.entity.Role;
import ma.emsi.madrassa.utilisateurs.entity.StatutStructure;
import ma.emsi.madrassa.utilisateurs.entity.StatutUtilisateur;
import ma.emsi.madrassa.utilisateurs.entity.StructureBeneficiaire;
import ma.emsi.madrassa.utilisateurs.entity.Utilisateur;
import ma.emsi.madrassa.utilisateurs.exception.BadRequestException;
import ma.emsi.madrassa.utilisateurs.exception.ResourceNotFoundException;
import ma.emsi.madrassa.utilisateurs.mapper.StructureMapper;
import ma.emsi.madrassa.utilisateurs.mapper.UtilisateurMapper;
import ma.emsi.madrassa.utilisateurs.repository.RoleRepository;
import ma.emsi.madrassa.utilisateurs.repository.StructureBeneficiaireRepository;
import ma.emsi.madrassa.utilisateurs.repository.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class AdminService {

    private final StructureBeneficiaireRepository structureRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final RoleRepository roleRepository;
    private final StructureMapper structureMapper;
    private final UtilisateurMapper utilisateurMapper;
    private final AuditClientService auditClientService;

    public AdminService(
            StructureBeneficiaireRepository structureRepository,
            UtilisateurRepository utilisateurRepository,
            RoleRepository roleRepository,
            StructureMapper structureMapper,
            UtilisateurMapper utilisateurMapper,
            AuditClientService auditClientService
    ) {
        this.structureRepository = structureRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.roleRepository = roleRepository;
        this.structureMapper = structureMapper;
        this.utilisateurMapper = utilisateurMapper;
        this.auditClientService = auditClientService;
    }

    @Transactional(readOnly = true)
    public List<StructureResponse> listStructures(StatutStructure statut) {
        List<StructureBeneficiaire> structures = statut != null
                ? structureRepository.findByStatutOrderByNomAsc(statut)
                : structureRepository.findAllByOrderByNomAsc();
        return structures.stream()
                .map(structureMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UtilisateurResponse> listUtilisateurs() {
        return utilisateurRepository.findAllByOrderByDateCreationDesc().stream()
                .map(utilisateurMapper::toResponse)
                .toList();
    }

    @Transactional
    public StructureResponse validerStructure(UUID structureId, UUID adminId) {
        StructureBeneficiaire structure = findStructure(structureId);
        structure.setStatut(StatutStructure.VALIDEE);
        structure.setDateValidation(LocalDateTime.now());
        structure.setMotif(null);

        StructureBeneficiaire saved = structureRepository.save(structure);
        auditClientService.envoyerEvenement(
                adminId,
                "STRUCTURE_VALIDEE",
                "STRUCTURE_BENEFICIAIRE",
                saved.getId(),
                "Structure validée : " + saved.getNom()
        );
        return structureMapper.toResponse(saved);
    }

    @Transactional
    public StructureResponse refuserStructure(UUID structureId, MotifRequest request, UUID adminId) {
        if (request == null || request.motif() == null || request.motif().isBlank()) {
            throw new BadRequestException("Le motif de refus est obligatoire");
        }
        StructureBeneficiaire structure = findStructure(structureId);
        String motif = request.motif().trim();
        structure.setStatut(StatutStructure.REFUSEE);
        structure.setMotif(motif);
        structure.setDateValidation(null);

        StructureBeneficiaire saved = structureRepository.save(structure);
        auditClientService.envoyerEvenement(
                adminId,
                "STRUCTURE_REFUSEE",
                "STRUCTURE_BENEFICIAIRE",
                saved.getId(),
                "Structure refusée : " + motif
        );
        return structureMapper.toResponse(saved);
    }

    @Transactional
    public StructureResponse suspendreStructure(UUID structureId, SuspendreStructureRequest request, UUID adminId) {
        StructureBeneficiaire structure = findStructure(structureId);
        String motif = (request != null && request.motif() != null && !request.motif().isBlank())
                ? request.motif().trim()
                : null;
        structure.setStatut(StatutStructure.SUSPENDUE);
        structure.setMotif(motif);

        StructureBeneficiaire saved = structureRepository.save(structure);
        auditClientService.envoyerEvenement(
                adminId,
                "STRUCTURE_SUSPENDUE",
                "STRUCTURE_BENEFICIAIRE",
                saved.getId(),
                motif != null ? "Structure suspendue : " + motif : "Structure suspendue"
        );
        return structureMapper.toResponse(saved);
    }

    @Transactional
    public UtilisateurResponse updateRoles(UUID targetUserId, UpdateRolesRequest request, UUID adminId) {
        Utilisateur utilisateur = utilisateurRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

        Set<String> normalized = new HashSet<>();
        for (String role : request.roles()) {
            if (role == null || role.isBlank()) {
                throw new BadRequestException("Code de rôle invalide");
            }
            normalized.add(role.trim().toUpperCase(Locale.ROOT));
        }

        List<Role> foundRoles = roleRepository.findByCodeIn(normalized);
        if (foundRoles.size() != normalized.size()) {
            throw new BadRequestException("Un ou plusieurs rôles sont invalides");
        }

        utilisateur.setRoles(new HashSet<>(foundRoles));
        Utilisateur saved = utilisateurRepository.save(utilisateur);
        auditClientService.envoyerEvenement(
                adminId,
                "UTILISATEUR_ROLES_MODIFIES",
                "UTILISATEUR",
                saved.getId(),
                "Nouveaux rôles : " + normalized.stream().sorted().toList()
        );
        return utilisateurMapper.toResponse(saved);
    }

    @Transactional
    public UtilisateurResponse suspendreUtilisateur(UUID targetUserId, SuspendreUtilisateurRequest request, UUID adminId) {
        Utilisateur utilisateur = utilisateurRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

        StatutUtilisateur nouveauStatut = (request != null && request.statut() != null)
                ? request.statut()
                : StatutUtilisateur.SUSPENDU;
        utilisateur.setStatut(nouveauStatut);

        Utilisateur saved = utilisateurRepository.save(utilisateur);
        String action = nouveauStatut == StatutUtilisateur.SUSPENDU
                ? "UTILISATEUR_SUSPENDU"
                : "UTILISATEUR_REACTIVE";
        auditClientService.envoyerEvenement(
                adminId,
                action,
                "UTILISATEUR",
                saved.getId(),
                "Statut utilisateur mis à jour : " + nouveauStatut
        );
        return utilisateurMapper.toResponse(saved);
    }

    private StructureBeneficiaire findStructure(UUID structureId) {
        return structureRepository.findById(structureId)
                .orElseThrow(() -> new ResourceNotFoundException("Structure introuvable"));
    }
}
