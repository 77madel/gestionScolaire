package com.gestionscolaire.service;

import com.gestionscolaire.dto.PremierAdminDto;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.ProfilEtablissement;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface EtablissementService {
    Etablissement create(Etablissement etablissement);

    /**
     * Crée un nouvel établissement et son tout premier compte administrateur en une seule
     * opération atomique (sans quoi personne ne pourrait jamais se connecter au nouvel
     * établissement) - cf. V32__multi_etablissement.sql.
     */
    Etablissement creerAvecPremierAdmin(Etablissement etablissement, PremierAdminDto premierAdmin);
    Etablissement update(UUID id, Etablissement etablissement);

    /**
     * Met à jour UNIQUEMENT le contenu du site vitrine public (slogan, horaires, réseaux sociaux) -
     * accessible à ADMINISTRATEUR et SECRETARIAT, contrairement à update() ci-dessus (ADMIN/SUPER_ADMIN
     * uniquement, qui couvre la configuration sensible carte/bulletin) - cf. SecurityConfig.
     */
    Etablissement mettreAJourVitrine(UUID id, com.gestionscolaire.dto.VitrineConfigDto dto);

    Etablissement findById(UUID id);
    Etablissement getConfiguration();

    /** Valide, stocke et rattache le logo de l'établissement (remplace l'ancien le cas échéant). */
    Etablissement uploaderLogo(UUID id, MultipartFile fichier);

    /** Valide, stocke et rattache la maquette PDF personnalisée du bulletin (remplace l'ancienne le cas échéant). */
    Etablissement uploaderMaquetteBulletin(UUID id, MultipartFile fichier);

    void deleteById(UUID id);

    /** Vue plateforme (rôle SUPER_ADMIN) : tous les établissements, tous confondus. */
    List<Etablissement> findAll();

    Etablissement activer(UUID id);

    Etablissement desactiver(UUID id);

    /**
     * Annuaire minimal (id + nom) des autres établissements actifs de la plateforme - cf.
     * DemandeTransfertEleveService.proposer. Exclut l'établissement courant : on ne se transfère
     * jamais un élève à soi-même.
     */
    List<Etablissement> findAutresActifs();

    /**
     * Change le profil d'un établissement (SUPER_ADMIN). Refusé dès qu'une inscription existe
     * (ProfilVerrouilleException), ou si un niveau existant n'appartient pas au nouveau profil.
     */
    Etablissement changerProfil(UUID id, ProfilEtablissement profil);
}
