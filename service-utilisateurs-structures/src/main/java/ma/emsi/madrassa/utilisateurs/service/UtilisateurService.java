package ma.emsi.madrassa.utilisateurs.service;

import ma.emsi.madrassa.utilisateurs.dto.UpdateProfilRequest;
import ma.emsi.madrassa.utilisateurs.dto.UtilisateurResponse;
import ma.emsi.madrassa.utilisateurs.entity.Utilisateur;
import ma.emsi.madrassa.utilisateurs.exception.BadRequestException;
import ma.emsi.madrassa.utilisateurs.exception.ResourceNotFoundException;
import ma.emsi.madrassa.utilisateurs.mapper.UtilisateurMapper;
import ma.emsi.madrassa.utilisateurs.repository.UtilisateurRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final UtilisateurMapper utilisateurMapper;

    public UtilisateurService(
            UtilisateurRepository utilisateurRepository,
            PasswordEncoder passwordEncoder,
            UtilisateurMapper utilisateurMapper
    ) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.utilisateurMapper = utilisateurMapper;
    }

    @Transactional(readOnly = true)
    public UtilisateurResponse getProfil(UUID userId) {
        Utilisateur utilisateur = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));
        return utilisateurMapper.toResponse(utilisateur);
    }

    @Transactional
    public UtilisateurResponse updateProfil(UUID userId, UpdateProfilRequest request) {
        Utilisateur utilisateur = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

        utilisateur.setNom(request.nom().trim());

        if (request.nouveauMotDePasse() != null) {
            if (request.nouveauMotDePasse().isBlank() || request.nouveauMotDePasse().length() < 8) {
                throw new BadRequestException("Le nouveau mot de passe doit contenir au moins 8 caractères");
            }
            utilisateur.setMotDePasseHash(passwordEncoder.encode(request.nouveauMotDePasse()));
        }

        Utilisateur saved = utilisateurRepository.save(utilisateur);
        return utilisateurMapper.toResponse(saved);
    }
}
