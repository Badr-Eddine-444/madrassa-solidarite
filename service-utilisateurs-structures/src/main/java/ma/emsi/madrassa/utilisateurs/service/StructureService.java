package ma.emsi.madrassa.utilisateurs.service;

import ma.emsi.madrassa.utilisateurs.config.UserPrincipal;
import ma.emsi.madrassa.utilisateurs.dto.CreateStructureRequest;
import ma.emsi.madrassa.utilisateurs.dto.InternalStructureResponse;
import ma.emsi.madrassa.utilisateurs.dto.StructureResponse;
import ma.emsi.madrassa.utilisateurs.entity.Role;
import ma.emsi.madrassa.utilisateurs.entity.RoleCode;
import ma.emsi.madrassa.utilisateurs.entity.StatutStructure;
import ma.emsi.madrassa.utilisateurs.entity.StructureBeneficiaire;
import ma.emsi.madrassa.utilisateurs.entity.Utilisateur;
import ma.emsi.madrassa.utilisateurs.exception.ConflictException;
import ma.emsi.madrassa.utilisateurs.exception.ForbiddenException;
import ma.emsi.madrassa.utilisateurs.exception.ResourceNotFoundException;
import ma.emsi.madrassa.utilisateurs.mapper.StructureMapper;
import ma.emsi.madrassa.utilisateurs.repository.RoleRepository;
import ma.emsi.madrassa.utilisateurs.repository.StructureBeneficiaireRepository;
import ma.emsi.madrassa.utilisateurs.repository.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class StructureService {

    private final StructureBeneficiaireRepository structureRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final RoleRepository roleRepository;
    private final StructureMapper structureMapper;

    public StructureService(
            StructureBeneficiaireRepository structureRepository,
            UtilisateurRepository utilisateurRepository,
            RoleRepository roleRepository,
            StructureMapper structureMapper
    ) {
        this.structureRepository = structureRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.roleRepository = roleRepository;
        this.structureMapper = structureMapper;
    }

    @Transactional
    public StructureResponse creerStructure(UUID userId, CreateStructureRequest request) {
        Utilisateur utilisateur = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

        if (utilisateur.getStructure() != null) {
            throw new ConflictException("L'utilisateur est déjà rattaché à une structure");
        }

        StructureBeneficiaire structure = new StructureBeneficiaire();
        structure.setId(UUID.randomUUID());
        structure.setNom(request.nom().trim());
        structure.setType(request.type());
        structure.setRegion(request.region().trim());
        structure.setVille(request.ville().trim());
        structure.setContact(request.contact().trim());
        structure.setStatut(StatutStructure.EN_ATTENTE);
        structure.setMotif(null);
        structure.setDateValidation(null);

        StructureBeneficiaire savedStructure = structureRepository.save(structure);

        Role representantRole = roleRepository.findByCode(RoleCode.REPRESENTANT.name())
                .orElseThrow(() -> new IllegalStateException("Rôle REPRESENTANT introuvable"));

        utilisateur.setStructure(savedStructure);
        utilisateur.getRoles().add(representantRole);
        utilisateurRepository.save(utilisateur);

        return structureMapper.toResponse(savedStructure);
    }

    @Transactional(readOnly = true)
    public StructureResponse getStructure(UUID structureId, UserPrincipal principal) {
        StructureBeneficiaire structure = structureRepository.findById(structureId)
                .orElseThrow(() -> new ResourceNotFoundException("Structure introuvable"));

        boolean isAdmin = principal.roles().contains(RoleCode.ADMIN.name());
        boolean isRepresentantRattache = utilisateurRepository.findById(principal.id())
                .map(u -> u.getStructure() != null && structureId.equals(u.getStructure().getId()))
                .orElse(false);

        if (!isAdmin && !isRepresentantRattache) {
            throw new ForbiddenException("Accès réservé au représentant de cette structure ou à un administrateur");
        }

        return structureMapper.toResponse(structure);
    }

    @Transactional(readOnly = true)
    public InternalStructureResponse getInternalStructure(UUID structureId) {
        StructureBeneficiaire structure = structureRepository.findById(structureId)
                .orElseThrow(() -> new ResourceNotFoundException("Structure introuvable"));
        return structureMapper.toInternalResponse(structure);
    }
}
