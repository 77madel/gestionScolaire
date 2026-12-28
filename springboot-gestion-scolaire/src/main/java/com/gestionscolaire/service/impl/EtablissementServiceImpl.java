package com.gestionscolaire.service.impl;

import com.gestionscolaire.dto.PremierAdminDto;
import com.gestionscolaire.exception.CycleNonAutoriseException;
import com.gestionscolaire.exception.ProfilVerrouilleException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.enums.ProfilEtablissement;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EtablissementService;
import com.gestionscolaire.service.UtilisateurService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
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
    private final UtilisateurService utilisateurService;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final InscriptionRepository inscriptionRepository;
    private final NiveauRepository niveauRepository;

    @Override
    public Etablissement create(Etablissement etablissement) {
        exigerProfil(etablissement);
        if (etablissement.getDelaiInactiviteMinutes() == null) {
            etablissement.setDelaiInactiviteMinutes(Etablissement.DELAI_INACTIVITE_DEFAUT_MINUTES);
        }
        etablissement.setStatutActif(true);
        etablissement.setDateCreation(LocalDateTime.now());
        return etablissementRepository.save(etablissement);
    }

    @Override
    public Etablissement creerAvecPremierAdmin(Etablissement etablissement, PremierAdminDto premierAdmin) {
        exigerProfil(etablissement);
        if (etablissement.getDelaiInactiviteMinutes() == null) {
            etablissement.setDelaiInactiviteMinutes(Etablissement.DELAI_INACTIVITE_DEFAUT_MINUTES);
        }
        etablissement.setStatutActif(true);
        etablissement.setDateCreation(LocalDateTime.now());
        Etablissement etablissementCree = etablissementRepository.save(etablissement);

        Utilisateur admin = Utilisateur.builder()
                .nom(premierAdmin.nom())
                .prenom(premierAdmin.prenom())
                .login(premierAdmin.login())
                .email(premierAdmin.email())
                .telephone(premierAdmin.telephone())
                .role(Role.ADMINISTRATEUR)
                .build();
        // Bootstrap : aucun TenantContext ne peut exister pour un établissement qui vient tout
        // juste d'être créé (personne n'y est encore connecté) - on le renseigne nous-mêmes ;
        // creerAvecMotDePasseGenere respecte un etablissementId déjà renseigné (ne l'écrase que
        // s'il est encore null).
        admin.setEtablissementId(etablissementCree.getId());
        // Génère le mot de passe, l'envoie par e-mail et marque le compte comme devant en changer
        // à la première connexion - cf. UtilisateurServiceImpl.creerAvecMotDePasseGenere.
        utilisateurService.creerAvecMotDePasseGenere(admin);

        return etablissementCree;
    }

    @Override
    public Etablissement update(UUID id, Etablissement etablissement) {
        Etablissement existant = findById(id);
        etablissement.setId(id);
        // statutActif/dateCreation ne sont pas des champs de configuration modifiables depuis ce
        // DTO (écran "paramètres" de l'établissement) - on les préserve explicitement, sinon ils
        // repartiraient à leurs valeurs par défaut Java (false/null) à chaque enregistrement.
        etablissement.setStatutActif(existant.isStatutActif());
        etablissement.setDateCreation(existant.getDateCreation());
        // Le profil ne change que par changerProfil (SUPER_ADMIN, contrôles dédiés), jamais par
        // l'écran "paramètres" de l'établissement.
        etablissement.setProfil(existant.getProfil());
        // Réglé depuis l'écran Périodes, absent du DTO "paramètres" : on le conserve.
        etablissement.setPeriodesChevauchementAutorise(existant.isPeriodesChevauchementAutorise());
        // Un client qui n'envoie pas encore le délai d'inactivité (étape 7) ne le remet pas à zéro.
        if (etablissement.getDelaiInactiviteMinutes() == null) {
            etablissement.setDelaiInactiviteMinutes(existant.getDelaiInactiviteMinutes());
        }
        // Le contenu du site vitrine (cf. mettreAJourVitrine) n'est pas un champ de ce DTO
        // "paramètres" - sans ce report, chaque enregistrement depuis cet écran effacerait
        // silencieusement slogan/réseaux sociaux/vitrineActive (repartis à null/false, valeurs
        // par défaut Java puisque la requête n'est jamais construite via le @Builder).
        etablissement.setVitrineSlogan(existant.getVitrineSlogan());
        etablissement.setVitrineHoraires(existant.getVitrineHoraires());
        etablissement.setVitrineFacebook(existant.getVitrineFacebook());
        etablissement.setVitrineLinkedin(existant.getVitrineLinkedin());
        etablissement.setVitrineX(existant.getVitrineX());
        etablissement.setVitrineInstagram(existant.getVitrineInstagram());
        etablissement.setVitrineWhatsapp(existant.getVitrineWhatsapp());
        etablissement.setVitrineActive(existant.isVitrineActive());
        etablissement.setVitrineHeroTitre(existant.getVitrineHeroTitre());
        etablissement.setVitrineHeroAccroche(existant.getVitrineHeroAccroche());
        etablissement.setVitrineAPropos(existant.getVitrineAPropos());
        etablissement.setVitrineCouleurPrimaire(existant.getVitrineCouleurPrimaire());
        etablissement.setVitrineCouleurAccent(existant.getVitrineCouleurAccent());
        etablissement.setVitrineImageHero(existant.getVitrineImageHero());
        etablissement.setVitrineImageAPropos1(existant.getVitrineImageAPropos1());
        etablissement.setVitrineImageAPropos2(existant.getVitrineImageAPropos2());
        etablissement.setVitrineImageCta(existant.getVitrineImageCta());
        return etablissementRepository.save(etablissement);
    }

    @Override
    public Etablissement mettreAJourVitrine(UUID id, com.gestionscolaire.dto.VitrineConfigDto dto) {
        Etablissement etablissement = findById(id);
        etablissement.setVitrineSlogan(dto.slogan());
        etablissement.setVitrineHoraires(dto.horaires());
        etablissement.setVitrineFacebook(dto.facebook());
        etablissement.setVitrineLinkedin(dto.linkedin());
        etablissement.setVitrineX(dto.x());
        etablissement.setVitrineInstagram(dto.instagram());
        etablissement.setVitrineWhatsapp(dto.whatsapp());
        etablissement.setVitrineActive(dto.active() == null || dto.active());
        etablissement.setVitrineHeroTitre(dto.heroTitre());
        etablissement.setVitrineHeroAccroche(dto.heroAccroche());
        etablissement.setVitrineAPropos(dto.aPropos());
        etablissement.setVitrineCouleurPrimaire(couleurOuNull(dto.couleurPrimaire()));
        etablissement.setVitrineCouleurAccent(couleurOuNull(dto.couleurAccent()));
        return etablissementRepository.save(etablissement);
    }

    /** Couleur au format #RRGGBB, sinon null (le front public retombe alors sur ses couleurs par défaut). */
    private String couleurOuNull(String couleur) {
        if (couleur == null || couleur.isBlank()) return null;
        if (!couleur.matches("^#[0-9a-fA-F]{6}$")) {
            throw new RegleGestionException("Couleur invalide : utilisez le format #RRGGBB.");
        }
        return couleur;
    }

    @Override
    @Transactional(readOnly = true)
    public Etablissement findById(UUID id) {
        Etablissement etablissement = etablissementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Établissement", id));
        securityService.verifierMemeEtablissementOuSuperAdmin(id);
        return etablissement;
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
        com.gestionscolaire.fichier.SignatureFichier.verifier(fichier, typeContenu);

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
        com.gestionscolaire.fichier.SignatureFichier.verifier(fichier, typeContenu);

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

    @Override
    @Transactional(readOnly = true)
    public List<Etablissement> findAll() {
        return etablissementRepository.findAll();
    }

    @Override
    public Etablissement activer(UUID id) {
        Etablissement etablissement = findById(id);
        etablissement.setStatutActif(true);
        return etablissementRepository.save(etablissement);
    }

    @Override
    public Etablissement desactiver(UUID id) {
        Etablissement etablissement = findById(id);
        etablissement.setStatutActif(false);
        return etablissementRepository.save(etablissement);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Etablissement> findAutresActifs() {
        UUID etablissementCourant = TenantContext.get();
        return etablissementRepository.findByStatutActifTrue().stream()
                .filter(e -> !e.getId().equals(etablissementCourant))
                .toList();
    }

    @Override
    public Etablissement changerProfil(UUID id, ProfilEtablissement profil) {
        if (profil == null) {
            throw new RegleGestionException("Le profil de l'établissement est obligatoire.");
        }
        Etablissement etablissement = findById(id);
        if (etablissement.getProfil() == profil) {
            return etablissement;
        }
        if (inscriptionRepository.existsByEtablissementId(id)) {
            throw new ProfilVerrouilleException();
        }
        List<String> niveauxIncompatibles = niveauRepository.findByEtablissementId(id).stream()
                .filter(niveau -> !profil.autorise(niveau.getCycle()))
                .map(Niveau::getLibelle)
                .sorted()
                .toList();
        if (!niveauxIncompatibles.isEmpty()) {
            throw new CycleNonAutoriseException("Ces niveaux n'appartiennent pas au nouveau profil de l'établissement : "
                    + String.join(", ", niveauxIncompatibles) + ".");
        }
        etablissement.setProfil(profil);
        return etablissementRepository.save(etablissement);
    }

    /** Le profil se choisit obligatoirement à la création : il conditionne niveaux, règles et modules. */
    private void exigerProfil(Etablissement etablissement) {
        if (etablissement.getProfil() == null) {
            throw new RegleGestionException("Le profil de l'établissement (fondamental, secondaire, groupe scolaire ou université) est obligatoire.");
        }
    }
}
