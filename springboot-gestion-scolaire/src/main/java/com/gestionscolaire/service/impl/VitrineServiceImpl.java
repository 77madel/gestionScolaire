package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AtoutVitrine;
import com.gestionscolaire.model.Campus;
import com.gestionscolaire.model.ChiffreCleVitrine;
import com.gestionscolaire.model.EmplacementImageVitrine;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.FormationVitrine;
import com.gestionscolaire.repository.AtoutVitrineRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.FormationVitrineRepository;
import com.gestionscolaire.repository.PhotoAccueilVitrineRepository;
import com.gestionscolaire.model.PhotoAccueilVitrine;
import com.gestionscolaire.model.MembreEquipeVitrine;
import com.gestionscolaire.model.PartenaireVitrine;
import com.gestionscolaire.model.TemoignageVitrine;
import com.gestionscolaire.repository.CampusRepository;
import com.gestionscolaire.repository.ChiffreCleVitrineRepository;
import com.gestionscolaire.repository.MembreEquipeVitrineRepository;
import com.gestionscolaire.repository.PartenaireVitrineRepository;
import com.gestionscolaire.repository.TemoignageVitrineRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.VitrineService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class VitrineServiceImpl implements VitrineService {

    private static final Set<String> TYPES_IMAGE_AUTORISES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final long TAILLE_MAX_IMAGE = 3 * 1024 * 1024; // 3 Mo
    /** Grandes photos du site (bandeau d'accueil...), plus lourdes que les portraits/logos. */
    private static final long TAILLE_MAX_PHOTO = 6 * 1024 * 1024; // 6 Mo
    private static final int MAX_PHOTOS_ACCUEIL = 8;

    private final EtablissementRepository etablissementRepository;
    private final FormationVitrineRepository formationVitrineRepository;
    private final AtoutVitrineRepository atoutVitrineRepository;
    private final PhotoAccueilVitrineRepository photoAccueilVitrineRepository;
    private final CampusRepository campusRepository;
    private final ChiffreCleVitrineRepository chiffreCleVitrineRepository;
    private final MembreEquipeVitrineRepository membreEquipeVitrineRepository;
    private final TemoignageVitrineRepository temoignageVitrineRepository;
    private final PartenaireVitrineRepository partenaireVitrineRepository;
    private final SecurityService securityService;
    private final StorageService storageService;

    // --- Campus ---

    @Override
    @Transactional(readOnly = true)
    public List<Campus> findAllCampus() {
        return campusRepository.findByEtablissementIdOrderByOrdreAsc(TenantContext.get());
    }

    @Override
    public Campus createCampus(Campus campus) {
        return campusRepository.save(campus);
    }

    @Override
    public Campus updateCampus(UUID id, Campus campus) {
        Campus existant = campusRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Campus", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        campus.setId(id);
        campus.setEtablissementId(existant.getEtablissementId());
        return campusRepository.save(campus);
    }

    @Override
    public void deleteCampus(UUID id) {
        Campus existant = campusRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Campus", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        campusRepository.deleteById(id);
    }

    // --- Chiffres clés ---

    @Override
    @Transactional(readOnly = true)
    public List<ChiffreCleVitrine> findAllChiffresCles() {
        return chiffreCleVitrineRepository.findByEtablissementIdOrderByOrdreAsc(TenantContext.get());
    }

    @Override
    public ChiffreCleVitrine createChiffreCle(ChiffreCleVitrine chiffreCle) {
        return chiffreCleVitrineRepository.save(chiffreCle);
    }

    @Override
    public ChiffreCleVitrine updateChiffreCle(UUID id, ChiffreCleVitrine chiffreCle) {
        ChiffreCleVitrine existant = chiffreCleVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Chiffre clé", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        chiffreCle.setId(id);
        chiffreCle.setEtablissementId(existant.getEtablissementId());
        return chiffreCleVitrineRepository.save(chiffreCle);
    }

    @Override
    public void deleteChiffreCle(UUID id) {
        ChiffreCleVitrine existant = chiffreCleVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Chiffre clé", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        chiffreCleVitrineRepository.deleteById(id);
    }

    // --- Équipe de direction ---

    @Override
    @Transactional(readOnly = true)
    public List<MembreEquipeVitrine> findAllEquipe() {
        return membreEquipeVitrineRepository.findByEtablissementIdOrderByOrdreAsc(TenantContext.get());
    }

    @Override
    public MembreEquipeVitrine createMembreEquipe(MembreEquipeVitrine membre) {
        return membreEquipeVitrineRepository.save(membre);
    }

    @Override
    public MembreEquipeVitrine updateMembreEquipe(UUID id, MembreEquipeVitrine membre) {
        MembreEquipeVitrine existant = membreEquipeVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Membre de l'équipe", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        membre.setId(id);
        membre.setEtablissementId(existant.getEtablissementId());
        membre.setPhoto(existant.getPhoto());
        return membreEquipeVitrineRepository.save(membre);
    }

    @Override
    public void deleteMembreEquipe(UUID id) {
        MembreEquipeVitrine existant = membreEquipeVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Membre de l'équipe", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        membreEquipeVitrineRepository.deleteById(id);
    }

    @Override
    public MembreEquipeVitrine uploaderPhotoMembreEquipe(UUID id, MultipartFile fichier) {
        MembreEquipeVitrine membre = membreEquipeVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Membre de l'équipe", id));
        securityService.verifierMemeEtablissement(membre.getEtablissementId());
        String chemin = sauvegarderImage("photos-equipe", id, fichier);
        membre.setPhoto(chemin);
        return membreEquipeVitrineRepository.save(membre);
    }

    // --- Témoignages ---

    @Override
    @Transactional(readOnly = true)
    public List<TemoignageVitrine> findAllTemoignages() {
        return temoignageVitrineRepository.findByEtablissementIdOrderByOrdreAsc(TenantContext.get());
    }

    @Override
    public TemoignageVitrine createTemoignage(TemoignageVitrine temoignage) {
        return temoignageVitrineRepository.save(temoignage);
    }

    @Override
    public TemoignageVitrine updateTemoignage(UUID id, TemoignageVitrine temoignage) {
        TemoignageVitrine existant = temoignageVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Témoignage", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        temoignage.setId(id);
        temoignage.setEtablissementId(existant.getEtablissementId());
        temoignage.setPhoto(existant.getPhoto());
        return temoignageVitrineRepository.save(temoignage);
    }

    @Override
    public void deleteTemoignage(UUID id) {
        TemoignageVitrine existant = temoignageVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Témoignage", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        temoignageVitrineRepository.deleteById(id);
    }

    @Override
    public TemoignageVitrine uploaderPhotoTemoignage(UUID id, MultipartFile fichier) {
        TemoignageVitrine temoignage = temoignageVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Témoignage", id));
        securityService.verifierMemeEtablissement(temoignage.getEtablissementId());
        String chemin = sauvegarderImage("photos-temoignages", id, fichier);
        temoignage.setPhoto(chemin);
        return temoignageVitrineRepository.save(temoignage);
    }

    // --- Partenaires ---

    @Override
    @Transactional(readOnly = true)
    public List<PartenaireVitrine> findAllPartenaires() {
        return partenaireVitrineRepository.findByEtablissementIdOrderByOrdreAsc(TenantContext.get());
    }

    @Override
    public PartenaireVitrine createPartenaire(PartenaireVitrine partenaire) {
        return partenaireVitrineRepository.save(partenaire);
    }

    @Override
    public PartenaireVitrine updatePartenaire(UUID id, PartenaireVitrine partenaire) {
        PartenaireVitrine existant = partenaireVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Partenaire", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        partenaire.setId(id);
        partenaire.setEtablissementId(existant.getEtablissementId());
        partenaire.setLogo(existant.getLogo());
        return partenaireVitrineRepository.save(partenaire);
    }

    @Override
    public void deletePartenaire(UUID id) {
        PartenaireVitrine existant = partenaireVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Partenaire", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        partenaireVitrineRepository.deleteById(id);
    }

    @Override
    public PartenaireVitrine uploaderLogoPartenaire(UUID id, MultipartFile fichier) {
        PartenaireVitrine partenaire = partenaireVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Partenaire", id));
        securityService.verifierMemeEtablissement(partenaire.getEtablissementId());
        String chemin = sauvegarderImage("logos-partenaires", id, fichier);
        partenaire.setLogo(chemin);
        return partenaireVitrineRepository.save(partenaire);
    }

    // --- Formations ---

    @Override
    @Transactional(readOnly = true)
    public List<FormationVitrine> findAllFormations() {
        return formationVitrineRepository.findByEtablissementIdOrderByOrdreAsc(TenantContext.get());
    }

    @Override
    public FormationVitrine createFormation(FormationVitrine formation) {
        return formationVitrineRepository.save(formation);
    }

    @Override
    public FormationVitrine updateFormation(UUID id, FormationVitrine formation) {
        FormationVitrine existant = formationVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Formation", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        formation.setId(id);
        formation.setEtablissementId(existant.getEtablissementId());
        return formationVitrineRepository.save(formation);
    }

    @Override
    public void deleteFormation(UUID id) {
        FormationVitrine existant = formationVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Formation", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        formationVitrineRepository.deleteById(id);
    }

    // --- Atouts ("Pourquoi nous choisir") ---

    @Override
    @Transactional(readOnly = true)
    public List<AtoutVitrine> findAllAtouts() {
        return atoutVitrineRepository.findByEtablissementIdOrderByOrdreAsc(TenantContext.get());
    }

    @Override
    public AtoutVitrine createAtout(AtoutVitrine atout) {
        return atoutVitrineRepository.save(atout);
    }

    @Override
    public AtoutVitrine updateAtout(UUID id, AtoutVitrine atout) {
        AtoutVitrine existant = atoutVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Atout", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        atout.setId(id);
        atout.setEtablissementId(existant.getEtablissementId());
        return atoutVitrineRepository.save(atout);
    }

    @Override
    public void deleteAtout(UUID id) {
        AtoutVitrine existant = atoutVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Atout", id));
        securityService.verifierMemeEtablissement(existant.getEtablissementId());
        atoutVitrineRepository.deleteById(id);
    }

    // --- Photos du site (portées par l'établissement courant) ---

    @Override
    public Etablissement uploaderImage(EmplacementImageVitrine emplacement, MultipartFile fichier) {
        Etablissement etablissement = etablissementCourant();
        // Nom horodaté : l'URL change à chaque nouvelle photo, le navigateur n'affiche donc jamais
        // l'ancienne depuis son cache (cf. ?v= côté frontend).
        String chemin = sauvegarderImage("vitrine-images",
                etablissement.getId() + "-" + emplacement.getCode() + "-" + System.currentTimeMillis(),
                fichier, TAILLE_MAX_PHOTO);
        emplacement.ecrire(etablissement, chemin);
        return etablissementRepository.save(etablissement);
    }

    @Override
    public Etablissement supprimerImage(EmplacementImageVitrine emplacement) {
        Etablissement etablissement = etablissementCourant();
        emplacement.ecrire(etablissement, null);
        return etablissementRepository.save(etablissement);
    }

    // --- Diaporama du bandeau d'accueil ---

    @Override
    @Transactional(readOnly = true)
    public List<PhotoAccueilVitrine> findAllPhotosAccueil() {
        return photoAccueilVitrineRepository.findByEtablissementIdOrderByOrdreAsc(TenantContext.get());
    }

    @Override
    public PhotoAccueilVitrine ajouterPhotoAccueil(MultipartFile fichier) {
        Etablissement etablissement = etablissementCourant();
        List<PhotoAccueilVitrine> existantes =
                photoAccueilVitrineRepository.findByEtablissementIdOrderByOrdreAsc(etablissement.getId());
        if (existantes.size() >= MAX_PHOTOS_ACCUEIL) {
            throw new RegleGestionException("Le diaporama d'accueil est limité à " + MAX_PHOTOS_ACCUEIL + " photos.");
        }
        String chemin = sauvegarderImage("vitrine-images",
                etablissement.getId() + "-accueil-" + System.currentTimeMillis(), fichier, TAILLE_MAX_PHOTO);
        int ordre = existantes.stream().mapToInt(PhotoAccueilVitrine::getOrdre).max().orElse(-1) + 1;
        return photoAccueilVitrineRepository.save(PhotoAccueilVitrine.builder().chemin(chemin).ordre(ordre).build());
    }

    @Override
    public void deletePhotoAccueil(UUID id) {
        PhotoAccueilVitrine existante = photoAccueilVitrineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Photo d'accueil", id));
        securityService.verifierMemeEtablissement(existante.getEtablissementId());
        photoAccueilVitrineRepository.deleteById(id);
    }

    @Override
    public List<PhotoAccueilVitrine> reordonnerPhotosAccueil(List<UUID> ids) {
        List<PhotoAccueilVitrine> photos = findAllPhotosAccueil();
        for (PhotoAccueilVitrine photo : photos) {
            int position = ids.indexOf(photo.getId());
            // Les photos absentes de la liste reçue passent en fin, dans leur ordre actuel.
            photo.setOrdre(position >= 0 ? position : ids.size() + photo.getOrdre());
        }
        photoAccueilVitrineRepository.saveAll(photos);
        return findAllPhotosAccueil();
    }

    private Etablissement etablissementCourant() {
        UUID etablissementId = TenantContext.get();
        if (etablissementId == null) {
            throw new ResourceNotFoundException("Aucun établissement résolu pour cette requête.");
        }
        return etablissementRepository.findById(etablissementId)
                .orElseThrow(() -> new ResourceNotFoundException("Établissement", etablissementId));
    }

    private String sauvegarderImage(String sousDossier, UUID id, MultipartFile fichier) {
        return sauvegarderImage(sousDossier, id.toString(), fichier, TAILLE_MAX_IMAGE);
    }

    private String sauvegarderImage(String sousDossier, String nomSansExtension, MultipartFile fichier, long tailleMax) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > tailleMax) {
            throw new RegleGestionException("L'image dépasse la taille maximale autorisée ("
                    + tailleMax / (1024 * 1024) + " Mo).");
        }
        String typeContenu = fichier.getContentType() != null ? fichier.getContentType().toLowerCase() : null;
        if (typeContenu == null || !TYPES_IMAGE_AUTORISES.contains(typeContenu)) {
            throw new RegleGestionException("Format d'image non supporté (JPEG, PNG ou WebP uniquement).");
        }
        com.gestionscolaire.fichier.SignatureFichier.verifier(fichier, typeContenu);
        String extension = switch (typeContenu) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire l'image envoyée", e);
        }
        return storageService.sauvegarder(sousDossier, nomSansExtension + extension, contenu);
    }
}
