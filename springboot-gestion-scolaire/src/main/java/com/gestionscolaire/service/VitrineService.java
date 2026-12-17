package com.gestionscolaire.service;

import com.gestionscolaire.model.AtoutVitrine;
import com.gestionscolaire.model.Campus;
import com.gestionscolaire.model.EmplacementImageVitrine;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.FormationVitrine;
import com.gestionscolaire.model.ChiffreCleVitrine;
import com.gestionscolaire.model.MembreEquipeVitrine;
import com.gestionscolaire.model.PartenaireVitrine;
import com.gestionscolaire.model.PhotoAccueilVitrine;
import com.gestionscolaire.model.TemoignageVitrine;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * CRUD des listes de contenu du site vitrine (campus, chiffres clés, équipe de direction,
 * témoignages, partenaires) - regroupées dans un seul service, ce sont des listes simples sans
 * logique métier propre (même pattern que NiveauService, cf. plan "site vitrine éditable").
 */
public interface VitrineService {

    List<Campus> findAllCampus();
    Campus createCampus(Campus campus);
    Campus updateCampus(UUID id, Campus campus);
    void deleteCampus(UUID id);

    List<ChiffreCleVitrine> findAllChiffresCles();
    ChiffreCleVitrine createChiffreCle(ChiffreCleVitrine chiffreCle);
    ChiffreCleVitrine updateChiffreCle(UUID id, ChiffreCleVitrine chiffreCle);
    void deleteChiffreCle(UUID id);

    List<MembreEquipeVitrine> findAllEquipe();
    MembreEquipeVitrine createMembreEquipe(MembreEquipeVitrine membre);
    MembreEquipeVitrine updateMembreEquipe(UUID id, MembreEquipeVitrine membre);
    void deleteMembreEquipe(UUID id);
    MembreEquipeVitrine uploaderPhotoMembreEquipe(UUID id, MultipartFile fichier);

    List<TemoignageVitrine> findAllTemoignages();
    TemoignageVitrine createTemoignage(TemoignageVitrine temoignage);
    TemoignageVitrine updateTemoignage(UUID id, TemoignageVitrine temoignage);
    void deleteTemoignage(UUID id);
    TemoignageVitrine uploaderPhotoTemoignage(UUID id, MultipartFile fichier);

    List<PartenaireVitrine> findAllPartenaires();
    PartenaireVitrine createPartenaire(PartenaireVitrine partenaire);
    PartenaireVitrine updatePartenaire(UUID id, PartenaireVitrine partenaire);
    void deletePartenaire(UUID id);
    PartenaireVitrine uploaderLogoPartenaire(UUID id, MultipartFile fichier);

    List<FormationVitrine> findAllFormations();
    FormationVitrine createFormation(FormationVitrine formation);
    FormationVitrine updateFormation(UUID id, FormationVitrine formation);
    void deleteFormation(UUID id);

    List<AtoutVitrine> findAllAtouts();
    AtoutVitrine createAtout(AtoutVitrine atout);
    AtoutVitrine updateAtout(UUID id, AtoutVitrine atout);
    void deleteAtout(UUID id);

    /** Photos du site (accueil, "Pourquoi nous choisir", appel à l'action) de l'établissement courant. */
    Etablissement uploaderImage(EmplacementImageVitrine emplacement, MultipartFile fichier);
    Etablissement supprimerImage(EmplacementImageVitrine emplacement);

    /** Diaporama du bandeau d'accueil : photos ajoutées à la suite, réordonnables. */
    List<PhotoAccueilVitrine> findAllPhotosAccueil();
    PhotoAccueilVitrine ajouterPhotoAccueil(MultipartFile fichier);
    void deletePhotoAccueil(UUID id);
    /** Réordonne selon la liste d'ids reçue (ids absents ou étrangers ignorés). */
    List<PhotoAccueilVitrine> reordonnerPhotosAccueil(List<UUID> ids);
}
