package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.StatutScolarite;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface EleveService {
    Eleve create(Eleve eleve);

    /** Crée l'élève et, si un e-mail est fourni, son compte de connexion (identifiants envoyés par e-mail). */
    Eleve create(Eleve eleve, String email);
    Eleve update(UUID id, Eleve eleve);

    /** Met à jour l'élève ; un e-mail fourni crée son compte s'il n'en a pas encore, ou met à jour celui du compte. */
    Eleve update(UUID id, Eleve eleve, String email);
    Eleve findById(UUID id);
    Eleve findByMatricule(String matricule);

    /** Résout le dossier élève lié à un compte de connexion - cf. COM-03. */
    Eleve findByUtilisateurId(UUID utilisateurId);
    List<Eleve> findAll();
    List<Eleve> findByStatutScolarite(StatutScolarite statut);
    List<Eleve> rechercherParNom(String motCle);
    Page<Eleve> rechercherParNom(String motCle, Pageable pageable);
    Page<Eleve> findAll(Pageable pageable);
    Page<Eleve> findByStatutScolarite(StatutScolarite statut, Pageable pageable);

    /** "Ses élèves" : ceux inscrits (année active) dans une classe affectée à l'enseignant connecté. */
    Page<Eleve> findByEnseignantConnecte(Pageable pageable);

    /** Vérifie les doublons (nom, prénom, date de naissance) avant validation - cf. INS-05. */
    List<Eleve> detecterDoublons(String nom, String prenom, LocalDate dateNaissance);

    /** Génère un matricule unique et permanent (ex. AAAA-NNNNN) - cf. INS-03. */
    String genererMatricule();

    /** Valide, stocke et rattache la photo d'identité de l'élève (remplace l'ancienne le cas échéant). */
    Eleve uploaderPhoto(UUID id, MultipartFile fichier);

    void deleteById(UUID id);

    /** Élèves soft-supprimés de l'établissement courant - cf. plan "Soft-delete". */
    List<Eleve> findSupprimes();

    /** Annule une suppression : l'élève redevient visible normalement. */
    Eleve restaurer(UUID id);
}
