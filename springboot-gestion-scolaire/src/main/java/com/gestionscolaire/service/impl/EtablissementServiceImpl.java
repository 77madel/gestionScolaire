package com.gestionscolaire.service.impl;

import com.gestionscolaire.dto.PremierAdminDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EtablissementService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EtablissementServiceImpl implements EtablissementService {

    private static final Set<String> TYPES_IMAGE_AUTORISES = Set.of("image/jpeg", "image/png");
    private static final long TAILLE_MAX_LOGO = 3 * 1024 * 1024; // 3 Mo
    private static final long TAILLE_MAX_MAQUETTE = 5 * 1024 * 1024; // 5 Mo

    private final EtablissementRepository etablissementRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final StorageService storageService;

    @Override
    public Etablissement create(Etablissement etablissement) {
        return etablissementRepository.save(etablissement);
    }

    @Override
    public Etablissement creerAvecPremierAdmin(Etablissement etablissement, PremierAdminDto premierAdmin) {
        if (utilisateurRepository.findByLogin(premierAdmin.login()).isPresent()) {
            throw new RegleGestionException("Ce login est déjà utilisé.");
        }

        Etablissement etablissementCree = etablissementRepository.save(etablissement);

        Utilisateur admin = Utilisateur.builder()
                .nom(premierAdmin.nom())
                .prenom(premierAdmin.prenom())
                .login(premierAdmin.login())
                .motDePasseHash(passwordEncoder.encode(premierAdmin.motDePasse()))
                .email(premierAdmin.email())
                .telephone(premierAdmin.telephone())
                .role(Role.ADMINISTRATEUR)
                .statutActif(Boolean.TRUE)
                .dateCreation(LocalDateTime.now())
                .build();
        // Bootstrap : aucun TenantContext ne peut exister pour un établissement qui vient tout
        // juste d'être créé (personne n'y est encore connecté) - on le renseigne nous-mêmes.
        admin.setEtablissementId(etablissementCree.getId());
        utilisateurRepository.save(admin);

        return etablissementCree;
    }

    @Override
    public Etablissement update(UUID id, Etablissement etablissement) {
        findById(id);
        etablissement.setId(id);
        return etablissementRepository.save(etablissement);
    }

    @Override
    @Transactional(readOnly = true)
    public Etablissement findById(UUID id) {
        return etablissementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Établissement", id));
    }

    /** Configuration de l'établissement de la requête en cours (cf. V32__multi_etablissement.sql). */
    @Override
    @Transactional(readOnly = true)
    public Etablissement getConfiguration() {
        UUID etablissementId = TenantContext.get();
        if (etablissementId == null) {
            throw new ResourceNotFoundException("Aucun établissement résolu pour cette requête.");
        }
        return findById(etablissementId);
    }

    @Override
    public Etablissement uploaderLogo(UUID id, MultipartFile fichier) {
        Etablissement etablissement = findById(id);

        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX_LOGO) {
            throw new RegleGestionException("Le logo dépasse la taille maximale autorisée (3 Mo).");
        }
        String typeContenu = fichier.getContentType();
        if (typeContenu == null || !TYPES_IMAGE_AUTORISES.contains(typeContenu.toLowerCase())) {
            throw new RegleGestionException("Format de logo non supporté (JPEG ou PNG uniquement).");
        }

        String extension = "image/png".equals(typeContenu.toLowerCase()) ? ".png" : ".jpg";
        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException("Impossible de lire le logo envoyé", e);
        }

        String chemin = storageService.sauvegarder("logos", id + extension, contenu);
        etablissement.setLogo(chemin);
        return etablissementRepository.save(etablissement);
    }

    @Override
    public Etablissement uploaderMaquetteBulletin(UUID id, MultipartFile fichier) {
        Etablissement etablissement = findById(id);

        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX_MAQUETTE) {
            throw new RegleGestionException("La maquette dépasse la taille maximale autorisée (5 Mo).");
        }
        String typeContenu = fichier.getContentType();
        if (typeContenu == null || !"application/pdf".equalsIgnoreCase(typeContenu)) {
            throw new RegleGestionException("La maquette du bulletin doit être un fichier PDF.");
        }

        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException("Impossible de lire la maquette envoyée", e);
        }

        String chemin = storageService.sauvegarder("maquettes-bulletin", id + ".pdf", contenu);
        etablissement.setBulletinMaquettePdf(chemin);
        return etablissementRepository.save(etablissement);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        etablissementRepository.deleteById(id);
    }
}
