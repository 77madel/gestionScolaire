package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.model.enums.TypeMotifAbsence;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface AbsenceService {

    /**
     * Enregistre une absence/retard élève ; notifie automatiquement (SMS/e-mail) les tuteurs
     * ayant un compte de connexion lié - cf. ABS-06.
     */
    Absence enregistrer(Absence absence);

    /** Justifie une absence/retard élève avec un motif catégorisé (maladie, autorisation, sans motif) - cf. ABS-04. */
    Absence justifier(UUID id, TypeMotifAbsence typeMotif, String motif);

    /**
     * Corrige une absence/retard élève déjà saisie (date, type, motif) - cf. ABS-03
     * (ex. erreur de saisie, régularisation d'une absence journée saisie a posteriori).
     */
    Absence corriger(UUID id, LocalDate date, TypeAbsence type, TypeMotifAbsence typeMotif, String motif);

    /**
     * Valide, stocke et rattache une pièce jointe (certificat médical, autorisation...) à une
     * absence/retard élève déjà saisie - cf. ABS-04.
     */
    Absence ajouterJustificatif(UUID id, MultipartFile fichier);

    Absence findById(UUID id);

    List<Absence> historiqueEleve(UUID eleveId, LocalDate debut, LocalDate fin);
    Page<Absence> historiqueEleve(UUID eleveId, LocalDate debut, LocalDate fin, Pageable pageable);

    /** Taux d'assiduité (%) d'un élève sur une période, utilisé pour alimenter le bulletin - cf. ABS-09. */
    double tauxAssiduite(UUID eleveId, long nombreTotalCreneauxPeriode);

    /**
     * Taux d'assiduité (%) sur une période : absences (hors retards) non justifiées de la période,
     * rapportées aux créneaux de l'emploi du temps de la classe effectivement programmés sur cette
     * période (jusqu'à aujourd'hui si elle est en cours). 100 % sans emploi du temps.
     */
    double tauxAssiduiteSurPeriode(UUID eleveId, UUID classeId, UUID anneeScolaireId, LocalDate debut, LocalDate fin);

    long compterNonJustifiees(UUID eleveId);

    /** Absences (hors retards) non justifiées sur une plage de dates (ex. une période), utilisé pour la note de conduite. */
    long compterNonJustifiees(UUID eleveId, LocalDate debut, LocalDate fin);

    /**
     * Évalue, pour un élève et une période, si les compteurs d'absences/retards non justifiés
     * dépassent les seuils d'alerte paramétrés par l'établissement - cf. ABS-05.
     */
    AlerteAssiduite evaluerAlerte(UUID eleveId, LocalDate debut, LocalDate fin);

    void deleteById(UUID id);

    /**
     * Déclare l'absence d'un enseignant sur une occurrence précise (créneau + date) de
     * l'emploi du temps, sans toucher au créneau hebdomadaire permanent - cf. EDT-06.
     */
    Absence declarerAbsenceEnseignant(Absence absence);

    /** Affecte un enseignant remplaçant à une absence enseignant déjà déclarée - cf. EDT-06. */
    Absence affecterRemplacant(UUID absenceId, UUID enseignantRemplacantId);

    /**
     * Déplace une occurrence précise d'un cours (créneau + date d'origine) vers une nouvelle
     * date/heure/salle, sans modifier le créneau hebdomadaire permanent - cf. EDT-06.
     */
    Absence deplacerCours(Absence modification);

    /** Modifications ponctuelles (absence enseignant / remplacement / déplacement) d'une classe sur une période - cf. EDT-06. */
    List<Absence> findModificationsPonctuellesClasse(UUID classeId, LocalDate debut, LocalDate fin);

    /** Tuteurs ayant un compte de connexion, pour les élèves inscrits dans cette classe - utilisé pour notifier manuellement en cas de modification ponctuelle (cf. EDT-06). */
    List<Utilisateur> findDestinatairesClasse(UUID classeId);

    /** Appel déjà enregistré (absents/retards) pour un créneau et une date - cf. ABS-01. */
    List<Absence> findAppelExistant(UUID creneauId, LocalDate date);

    /**
     * Enregistre l'appel d'une classe pour un créneau/date : synchronise les lignes absence/retard
     * avec la liste transmise (crée les nouvelles, met à jour celles qui changent de type, supprime
     * celles qui ne sont plus cochées) - cf. ABS-01. Chaque nouvelle ligne déclenche la notification
     * automatique des tuteurs ayant un compte lié - cf. ABS-06.
     */
    List<Absence> enregistrerAppel(UUID classeId, UUID creneauId, LocalDate date, UUID saisiParId, List<AppelEntree> entrees);

    /**
     * Génère la ligne récapitulative d'assiduité (absences/retards justifiés et non justifiés,
     * taux, alerte) d'un élève sur une période (mensuelle, trimestrielle, annuelle...) - cf. ABS-07.
     */
    LigneRecapitulatifAssiduite genererRecapitulatifEleve(UUID eleveId, LocalDate debut, LocalDate fin);

    /** Génère l'état récapitulatif d'assiduité de chaque élève inscrit dans une classe sur une période - cf. ABS-07. */
    List<LigneRecapitulatifAssiduite> genererRecapitulatifClasse(UUID classeId, LocalDate debut, LocalDate fin);

    /** Génère le PDF de l'état récapitulatif d'assiduité d'un élève sur une période - cf. ABS-07. */
    byte[] genererRecapitulatifElevePdf(UUID eleveId, LocalDate debut, LocalDate fin);

    /** Génère le PDF de l'état récapitulatif d'assiduité d'une classe sur une période - cf. ABS-07. */
    byte[] genererRecapitulatifClassePdf(UUID classeId, LocalDate debut, LocalDate fin);
}
