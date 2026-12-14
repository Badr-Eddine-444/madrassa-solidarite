package ma.emsi.madrassa.besoins.service;

import ma.emsi.madrassa.besoins.config.UserPrincipal;
import ma.emsi.madrassa.besoins.dto.BesoinResponse;
import ma.emsi.madrassa.besoins.dto.CategorieMaterielResponse;
import ma.emsi.madrassa.besoins.dto.CreateBesoinRequest;
import ma.emsi.madrassa.besoins.dto.InternalBesoinResponse;
import ma.emsi.madrassa.besoins.dto.UpdateBesoinRequest;
import ma.emsi.madrassa.besoins.entity.Besoin;
import ma.emsi.madrassa.besoins.entity.CategorieMateriel;
import ma.emsi.madrassa.besoins.entity.PrioriteBesoin;
import ma.emsi.madrassa.besoins.entity.StatutBesoin;
import ma.emsi.madrassa.besoins.exception.BadRequestException;
import ma.emsi.madrassa.besoins.exception.ConflictException;
import ma.emsi.madrassa.besoins.exception.ForbiddenException;
import ma.emsi.madrassa.besoins.exception.ResourceNotFoundException;
import ma.emsi.madrassa.besoins.exception.UnauthorizedException;
import ma.emsi.madrassa.besoins.mapper.BesoinMapper;
import ma.emsi.madrassa.besoins.repository.BesoinRepository;
import ma.emsi.madrassa.besoins.repository.BesoinSpecifications;
import ma.emsi.madrassa.besoins.repository.CategorieMaterielRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class BesoinService {

    private final BesoinRepository besoinRepository;
    private final CategorieMaterielRepository categorieRepository;
    private final BesoinMapper besoinMapper;
    private final StructureClientService structureClientService;
    private final DonsClientService donsClientService;
    private final AuditClientService auditClientService;

    public BesoinService(
            BesoinRepository besoinRepository,
            CategorieMaterielRepository categorieRepository,
            BesoinMapper besoinMapper,
            StructureClientService structureClientService,
            DonsClientService donsClientService,
            AuditClientService auditClientService
    ) {
        this.besoinRepository = besoinRepository;
        this.categorieRepository = categorieRepository;
        this.besoinMapper = besoinMapper;
        this.structureClientService = structureClientService;
        this.donsClientService = donsClientService;
        this.auditClientService = auditClientService;
    }

    @Transactional(readOnly = true)
    public List<CategorieMaterielResponse> listCategories() {
        return categorieRepository.findAllByOrderByIdAsc().stream()
                .map(besoinMapper::toCategorieResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<BesoinResponse> listBesoinsPublies(
            Integer categorieId,
            String region,
            String ville,
            PrioriteBesoin priorite,
            Pageable pageable
    ) {
        Specification<Besoin> spec = Specification
                .where(BesoinSpecifications.hasStatut(StatutBesoin.PUBLIE))
                .and(BesoinSpecifications.hasCategorieId(categorieId))
                .and(BesoinSpecifications.hasRegion(region))
                .and(BesoinSpecifications.hasVille(ville))
                .and(BesoinSpecifications.hasPriorite(priorite));

        Page<Besoin> page = besoinRepository.findAll(spec, pageable);
        List<UUID> ids = page.getContent().stream().map(Besoin::getId).toList();
        Map<UUID, Integer> couvertures = donsClientService.getCouvertures(ids);

        return page.map(besoin -> besoinMapper.toResponse(besoin, couvertures.getOrDefault(besoin.getId(), 0)));
    }

    @Transactional(readOnly = true)
    public BesoinResponse getBesoinById(UUID id, UserPrincipal principal) {
        Besoin besoin = findBesoin(id);

        if (besoin.getStatut() != StatutBesoin.PUBLIE) {
            if (principal == null) {
                throw new UnauthorizedException("Authentification requise pour consulter ce besoin");
            }
            boolean isAdmin = principal.roles().contains("ADMIN");
            boolean isOwner = principal.structureId() != null
                    && principal.structureId().equals(besoin.getStructureId());
            if (!isAdmin && !isOwner) {
                throw new ForbiddenException("Accès refusé à ce besoin non publié");
            }
        }

        Map<UUID, Integer> couvertures = donsClientService.getCouvertures(List.of(id));
        return besoinMapper.toResponse(besoin, couvertures.getOrDefault(id, 0));
    }

    @Transactional
    public BesoinResponse creerBesoin(CreateBesoinRequest request, UserPrincipal principal) {
        UUID structureId = requireStructureId(principal);
        if (request.quantiteDemandee() == null || request.quantiteDemandee() <= 0) {
            throw new BadRequestException("La quantité demandée doit être strictement positive");
        }

        CategorieMateriel categorie = findCategorie(request.categorieId());
        String unite = resolveUnite(request.unite(), categorie);

        Besoin besoin = new Besoin();
        besoin.setId(UUID.randomUUID());
        besoin.setStructureId(structureId);
        besoin.setCategorie(categorie);
        besoin.setTitre(request.titre().trim());
        besoin.setDescription(trimOrNull(request.description()));
        besoin.setQuantiteDemandee(request.quantiteDemandee());
        besoin.setUnite(unite);
        besoin.setPriorite(request.priorite());
        besoin.setRegion(request.region().trim());
        besoin.setVille(request.ville().trim());
        besoin.setEcheance(request.echeance());
        besoin.setStatut(StatutBesoin.BROUILLON);
        besoin.setDateCreation(LocalDateTime.now());

        Besoin saved = besoinRepository.save(besoin);
        return besoinMapper.toResponse(saved, 0);
    }

    @Transactional
    public BesoinResponse modifierBesoin(UUID id, UpdateBesoinRequest request, UserPrincipal principal) {
        Besoin besoin = findOwnedBesoin(id, principal);

        if (besoin.getStatut() == StatutBesoin.ANNULE || besoin.getStatut() == StatutBesoin.CLOTURE) {
            throw new ConflictException("Impossible de modifier un besoin clôturé ou annulé");
        }
        if (request.quantiteDemandee() == null || request.quantiteDemandee() <= 0) {
            throw new BadRequestException("La quantité demandée doit être strictement positive");
        }

        CategorieMateriel categorie = findCategorie(request.categorieId());
        besoin.setCategorie(categorie);
        besoin.setTitre(request.titre().trim());
        besoin.setDescription(trimOrNull(request.description()));
        besoin.setQuantiteDemandee(request.quantiteDemandee());
        besoin.setUnite(resolveUnite(request.unite(), categorie));
        besoin.setPriorite(request.priorite());
        besoin.setRegion(request.region().trim());
        besoin.setVille(request.ville().trim());
        besoin.setEcheance(request.echeance());

        Besoin saved = besoinRepository.save(besoin);
        Map<UUID, Integer> couvertures = donsClientService.getCouvertures(List.of(id));
        return besoinMapper.toResponse(saved, couvertures.getOrDefault(id, 0));
    }

    @Transactional
    public BesoinResponse publierBesoin(UUID id, UserPrincipal principal) {
        Besoin besoin = findOwnedBesoin(id, principal);

        if (besoin.getStatut() != StatutBesoin.BROUILLON) {
            throw new ConflictException("Seul un besoin en statut BROUILLON peut être publié");
        }

        // RM-01 : structure bénéficiaire obligatoirement validée
        if (!structureClientService.estStructureValidee(besoin.getStructureId())) {
            throw new ForbiddenException("La structure bénéficiaire n'est pas validée ou est introuvable");
        }

        // RM-02 : champs obligatoires avant publication
        validatePublicationFields(besoin);

        besoin.setStatut(StatutBesoin.PUBLIE);
        Besoin saved = besoinRepository.save(besoin);

        auditClientService.envoyerEvenement(
                principal.id(),
                "BESOIN_PUBLIE",
                saved.getId(),
                "Besoin publié : " + saved.getTitre()
        );
        Map<UUID, Integer> couvertures = donsClientService.getCouvertures(List.of(id));
        return besoinMapper.toResponse(saved, couvertures.getOrDefault(id, 0));
    }

    @Transactional
    public BesoinResponse cloturerBesoin(UUID id, UserPrincipal principal) {
        Besoin besoin = findOwnedBesoin(id, principal);

        if (besoin.getStatut() != StatutBesoin.PUBLIE) {
            throw new ConflictException("Seul un besoin au statut PUBLIE peut être clôturé");
        }

        besoin.setStatut(StatutBesoin.CLOTURE);
        Besoin saved = besoinRepository.save(besoin);

        auditClientService.envoyerEvenement(
                principal.id(),
                "BESOIN_CLOTURE",
                saved.getId(),
                "Besoin clôturé : " + saved.getTitre()
        );
        Map<UUID, Integer> couvertures = donsClientService.getCouvertures(List.of(id));
        return besoinMapper.toResponse(saved, couvertures.getOrDefault(id, 0));
    }

    @Transactional
    public BesoinResponse annulerBesoin(UUID id, UserPrincipal principal) {
        Besoin besoin = findOwnedBesoin(id, principal);

        if (besoin.getStatut() == StatutBesoin.CLOTURE || besoin.getStatut() == StatutBesoin.ANNULE) {
            throw new ConflictException("Impossible d'annuler un besoin déjà clôturé ou annulé");
        }

        besoin.setStatut(StatutBesoin.ANNULE);
        Besoin saved = besoinRepository.save(besoin);

        auditClientService.envoyerEvenement(
                principal.id(),
                "BESOIN_ANNULE",
                saved.getId(),
                "Besoin annulé : " + saved.getTitre()
        );
        Map<UUID, Integer> couvertures = donsClientService.getCouvertures(List.of(id));
        return besoinMapper.toResponse(saved, couvertures.getOrDefault(id, 0));
    }

    @Transactional(readOnly = true)
    public List<BesoinResponse> listMesBesoins(UserPrincipal principal) {
        UUID structureId = requireStructureId(principal);
        List<Besoin> besoins = besoinRepository.findByStructureIdOrderByDateCreationDesc(structureId);
        List<UUID> ids = besoins.stream().map(Besoin::getId).toList();
        Map<UUID, Integer> couvertures = donsClientService.getCouvertures(ids);

        return besoins.stream()
                .map(besoin -> besoinMapper.toResponse(besoin, couvertures.getOrDefault(besoin.getId(), 0)))
                .toList();
    }

    @Transactional(readOnly = true)
    public InternalBesoinResponse getInternalBesoin(UUID id) {
        return besoinMapper.toInternalResponse(findBesoin(id));
    }

    private Besoin findOwnedBesoin(UUID id, UserPrincipal principal) {
        UUID structureId = requireStructureId(principal);
        Besoin besoin = findBesoin(id);
        if (!structureId.equals(besoin.getStructureId())) {
            throw new ForbiddenException("Vous ne pouvez pas agir sur le besoin d'une autre structure");
        }
        return besoin;
    }

    private UUID requireStructureId(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentification requise");
        }
        if (principal.structureId() == null) {
            throw new ForbiddenException("Aucune structure rattachée au jeton JWT");
        }
        return principal.structureId();
    }

    private Besoin findBesoin(UUID id) {
        return besoinRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Besoin introuvable"));
    }

    private CategorieMateriel findCategorie(Integer categorieId) {
        return categorieRepository.findById(categorieId)
                .orElseThrow(() -> new BadRequestException("Catégorie de matériel invalide"));
    }

    private void validatePublicationFields(Besoin besoin) {
        if (besoin.getCategorie() == null || besoin.getCategorie().getId() == null) {
            throw new BadRequestException("La catégorie est obligatoire pour publier un besoin");
        }
        if (besoin.getUnite() == null || besoin.getUnite().isBlank()) {
            throw new BadRequestException("L'unité est obligatoire pour publier un besoin");
        }
        if (besoin.getQuantiteDemandee() == null || besoin.getQuantiteDemandee() <= 0) {
            throw new BadRequestException("La quantité demandée doit être strictement positive");
        }
        if (besoin.getPriorite() == null) {
            throw new BadRequestException("La priorité est obligatoire pour publier un besoin");
        }
        if (besoin.getRegion() == null || besoin.getRegion().isBlank()) {
            throw new BadRequestException("La région est obligatoire pour publier un besoin");
        }
        if (besoin.getVille() == null || besoin.getVille().isBlank()) {
            throw new BadRequestException("La ville est obligatoire pour publier un besoin");
        }
    }

    private String resolveUnite(String unite, CategorieMateriel categorie) {
        if (unite != null && !unite.isBlank()) {
            return unite.trim();
        }
        return categorie.getUniteParDefaut();
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
