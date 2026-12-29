package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.CanalNotification;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.model.enums.TypeMotifAbsence;
import com.gestionscolaire.model.enums.TypeNotification;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.pdf.RecapitulatifAssiduitePdfGenerator;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.CreneauEdtRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.AbsenceService;
import com.gestionscolaire.service.AlerteAssiduite;
import com.gestionscolaire.service.AppelEntree;
import com.gestionscolaire.service.LigneRecapitulatifAssiduite;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import com.gestionscolaire.service.NotificationService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class AbsenceServiceImpl implements AbsenceService {

    private static final Set<String> TYPES_JUSTIFICATIF_AUTORISES = Set.of("application/pdf", "image/jpeg", "image/png");
    private static final long TAILLE_JUSTIFICATIF_MAX = 5 * 1024 * 1024; // 5 Mo

    private final AbsenceRepository absenceRepository;
    private final EnseignantRepository enseignantRepository;
    private final InscriptionRepository inscriptionRepository;
    private final TuteurRepository tuteurRepository;
    private final CreneauEdtRepository creneauEdtRepository;
    private final EleveRepository eleveRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final StorageService storageService;
    private final EtablissementRepository etablissementRepository;
    private final NotificationService notificationService;
    private final NotificationInterneService notificationInterneService;
    private final ClasseRepository classeRepository;
    private final SecurityService securityService;

    @Override
    public Absence enregistrer(Absence absence) {
        validerDateAbsence(absence.getDate());
        if (absence.getEleve() != null && absence.getEleve().getStatutScolarite() == StatutScolarite.SORTI) {
            throw new RegleGestionException(
                    "L'élève " + absence.getEleve().getMatricule() + " est marqué sorti : il n'est plus appelable.");
        }
        if (absence.getStatutJustification() == null) {
            absence.setStatutJustification(StatutJustification.NON_JUSTIFIE);
        }
        Absence enregistree = absenceRepository.save(absence);
        notifierTuteurs(enregistree);
        return enregistree;
    }

    @Override
    public Absence declarerAbsenceEnseignant(Absence absence) {
        if (absence.getEnseignant() == null || absence.getCreneau() == null || absence.getDate() == null) {
            throw new RegleGestionException("Enseignant, créneau et date sont obligatoires pour déclarer une absence.");
        }
        absence.setEleve(null);
        absence.setStatutJustification(null);
        absence.setType(TypeAbsence.ABSENCE_ENSEIGNANT);
        return absenceRepository.save(absence);
    }

    @Override
    public Absence affecterRemplacant(UUID absenceId, UUID enseignantRemplacantId) {
        Absence absence = findById(absenceId);
        if (absence.getType() != TypeAbsence.ABSENCE_ENSEIGNANT && absence.getType() != TypeAbsence.REMPLACEMENT) {
            throw new RegleGestionException("Cette modification n'est pas une absence enseignant.");
        }
        if (!absenceRepository.findConflitsRemplacant(enseignantRemplacantId, absence.getDate(),
                absence.getCreneau().getHeureDebut(), absence.getCreneau().getHeureFin(), absence.getId()).isEmpty()) {
            throw new RegleGestionException("Conflit détecté : ce remplaçant est déjà affecté sur un autre cours à cette date/heure.");
        }
        Enseignant remplacant = enseignantRepository.findById(enseignantRemplacantId)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant", enseignantRemplacantId));
        absence.setType(TypeAbsence.REMPLACEMENT);
        absence.setEnseignantRemplacant(remplacant);
        return absenceRepository.save(absence);
    }

    @Override
    public Absence deplacerCours(Absence modification) {
        if (modification.getCreneau() == null || modification.getDate() == null
                || modification.getNouvelleDate() == null || modification.getNouvelHeureDebut() == null
                || modification.getNouvelHeureFin() == null || modification.getNouvelleSalle() == null) {
            throw new RegleGestionException(
                    "Créneau, date d'origine, nouvelle date, nouvelle plage horaire et nouvelle salle sont obligatoires.");
        }
        if (!absenceRepository.findConflitsDeplacementSalle(modification.getNouvelleSalle().getId(),
                modification.getNouvelleDate(), modification.getNouvelHeureDebut(), modification.getNouvelHeureFin(),
                modification.getId()).isEmpty()) {
            throw new RegleGestionException("Conflit détecté : la salle est déjà occupée par un autre cours déplacé sur ce créneau.");
        }
        modification.setEleve(null);
        modification.setEnseignant(null);
        modification.setStatutJustification(null);
        modification.setType(TypeAbsence.DEPLACEMENT);
        return absenceRepository.save(modification);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Absence> findModificationsPonctuellesClasse(UUID classeId, LocalDate debut, LocalDate fin) {
        return absenceRepository.findModificationsPonctuellesClasse(classeId, debut, fin, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Utilisateur> findDestinatairesClasse(UUID classeId) {
        List<Inscription> inscriptions = inscriptionRepository.findByClasseIdAndStatut(classeId, StatutDossier.VALIDE);
        Set<UUID> vus = new HashSet<>();
        List<Utilisateur> destinataires = new ArrayList<>();
        for (Inscription inscription : inscriptions) {
            for (Tuteur tuteur : tuteurRepository.findByEleveId(inscription.getEleve().getId())) {
                Utilisateur utilisateur = tuteur.getUtilisateur();
                if (utilisateur != null && vus.add(utilisateur.getId())) {
                    org.hibernate.Hibernate.initialize(utilisateur);
                    destinataires.add(utilisateur);
                }
            }
        }
        return destinataires;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Absence> findAppelExistant(UUID creneauId, LocalDate date) {
        return absenceRepository.findByCreneauIdAndDateAndTypeInAndEtablissementId(
                creneauId, date, List.of(TypeAbsence.ABSENCE, TypeAbsence.RETARD), TenantContext.get());
    }

    @Override
    public List<Absence> enregistrerAppel(UUID classeId, UUID creneauId, LocalDate date, UUID saisiParId, List<AppelEntree> entrees) {
        validerDateAbsence(date);
        CreneauEdt creneau = creneauEdtRepository.findById(creneauId)
                .orElseThrow(() -> new ResourceNotFoundException("Créneau emploi du temps", creneauId));
        securityService.verifierMemeEtablissement(creneau.getEtablissementId());
        if (!creneau.getClasse().getId().equals(classeId)) {
            throw new RegleGestionException("Ce créneau n'appartient pas à la classe indiquée.");
        }
        Utilisateur saisiPar = utilisateurRepository.findById(saisiParId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", saisiParId));

        List<Absence> existantes = absenceRepository.findByCreneauIdAndDateAndTypeInAndEtablissementId(
                creneauId, date, List.of(TypeAbsence.ABSENCE, TypeAbsence.RETARD), TenantContext.get());
        Map<UUID, Absence> existantesParEleve = existantes.stream()
                .collect(Collectors.toMap(a -> a.getEleve().getId(), a -> a));
        Set<UUID> eleveIdsSouhaites = entrees.stream().map(AppelEntree::eleveId).collect(Collectors.toSet());

        for (Absence existante : existantes) {
            if (!eleveIdsSouhaites.contains(existante.getEleve().getId())) {
                absenceRepository.delete(existante);
            }
        }

        List<Absence> resultat = new ArrayList<>();
        for (AppelEntree entree : entrees) {
            Absence existante = existantesParEleve.get(entree.eleveId());
            if (existante != null) {
                existante.setType(entree.type());
                existante.setMotif(entree.motif());
                resultat.add(absenceRepository.save(existante));
            } else {
                Eleve eleve = eleveRepository.findById(entree.eleveId())
                        .orElseThrow(() -> new ResourceNotFoundException("Élève", entree.eleveId()));
                Absence nouvelle = Absence.builder()
                        .eleve(eleve)
                        .creneau(creneau)
                        .date(date)
                        .type(entree.type())
                        .statutJustification(StatutJustification.NON_JUSTIFIE)
                        .motif(entree.motif())
                        .saisiPar(saisiPar)
                        .dateSaisie(LocalDateTime.now())
                        .build();
                Absence enregistree = absenceRepository.save(nouvelle);
                notifierTuteurs(enregistree);
                resultat.add(enregistree);
            }
        }
        return resultat;
    }

    /**
     * Notifie automatiquement (SMS/e-mail) les tuteurs ayant un compte lié d'une nouvelle absence
     * ou d'un nouveau retard élève - cf. ABS-06. Les tuteurs sans compte de connexion ne sont pas
     * notifiables par ce mécanisme (limitation assumée).
     */
    private void notifierTuteurs(Absence absence) {
        if (absence.getEleve() == null
                || (absence.getType() != TypeAbsence.ABSENCE && absence.getType() != TypeAbsence.RETARD)) {
            return;
        }
        TypeNotification type = absence.getType() == TypeAbsence.ABSENCE ? TypeNotification.ABSENCE : TypeNotification.RETARD;
        String contenu = "Votre enfant " + absence.getEleve().getPrenom() + " " + absence.getEleve().getNom()
                + " a été signalé(e) " + (absence.getType() == TypeAbsence.ABSENCE ? "absent(e)" : "en retard")
                + " le " + absence.getDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ".";

        for (Tuteur tuteur : tuteurRepository.findByEleveId(absence.getEleve().getId())) {
            Utilisateur destinataire = tuteur.getUtilisateur();
            if (destinataire == null) {
                continue;
            }
            if (destinataire.getEmail() != null && !destinataire.getEmail().isBlank()) {
                notificationService.envoyer(destinataire, type, CanalNotification.EMAIL, contenu);
            }
            if (destinataire.getTelephone() != null && !destinataire.getTelephone().isBlank()) {
                notificationService.envoyer(destinataire, type, CanalNotification.SMS, contenu);
            }
        }
        notificationInterneService.notifierNouvelleAbsence(absence);
    }

    @Override
    public Absence justifier(UUID id, TypeMotifAbsence typeMotif, String motif) {
        Absence absence = findById(id);
        verifierAbsenceEleve(absence);
        if (typeMotif == null) {
            throw new RegleGestionException("Le motif (maladie, autorisation ou sans motif) est obligatoire pour justifier une absence.");
        }
        absence.setStatutJustification(StatutJustification.JUSTIFIE);
        absence.setTypeMotif(typeMotif);
        absence.setMotif(motif);
        Absence justifiee = absenceRepository.save(absence);
        notificationInterneService.notifierAbsenceJustifiee(justifiee);
        return justifiee;
    }

    @Override
    public Absence corriger(UUID id, LocalDate date, TypeAbsence type, TypeMotifAbsence typeMotif, String motif) {
        Absence absence = findById(id);
        verifierAbsenceEleve(absence);
        validerDateAbsence(date);
        if (type != TypeAbsence.ABSENCE && type != TypeAbsence.RETARD) {
            throw new RegleGestionException("Le type corrigé doit être ABSENCE ou RETARD.");
        }
        absence.setDate(date);
        absence.setType(type);
        absence.setTypeMotif(typeMotif);
        absence.setMotif(motif);
        return absenceRepository.save(absence);
    }

    @Override
    public Absence ajouterJustificatif(UUID id, MultipartFile fichier) {
        Absence absence = findById(id);
        verifierAbsenceEleve(absence);

        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_JUSTIFICATIF_MAX) {
            throw new RegleGestionException("Le fichier dépasse la taille maximale autorisée (5 Mo).");
        }
        String typeContenu = fichier.getContentType();
        if (typeContenu == null || !TYPES_JUSTIFICATIF_AUTORISES.contains(typeContenu.toLowerCase())) {
            throw new RegleGestionException("Format non supporté (PDF, JPEG ou PNG uniquement).");
        }
        com.gestionscolaire.fichier.SignatureFichier.verifier(fichier, typeContenu);
        String extension = switch (typeContenu.toLowerCase()) {
            case "application/pdf" -> ".pdf";
            case "image/png" -> ".png";
            default -> ".jpg";
        };

        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
        }

        String nomFichierStocke = UUID.randomUUID() + extension;
        String chemin = storageService.sauvegarder("absences-justificatifs", nomFichierStocke, contenu);

        absence.setDocumentJustificatif(chemin);
        absence.setNomFichierJustificatif(fichier.getOriginalFilename());
        if (absence.getStatutJustification() == StatutJustification.NON_JUSTIFIE) {
            absence.setStatutJustification(StatutJustification.EN_ATTENTE);
        }
        return absenceRepository.save(absence);
    }

    /** Une absence/retard élève ne peut être daté ni dans le futur, ni hors de l'année scolaire active - cf. ABS-01. */
    private void validerDateAbsence(LocalDate date) {
        if (date == null) {
            return; // @NotNull sur AbsenceDto.date couvre déjà ce cas côté contrôleur.
        }
        if (date.isAfter(LocalDate.now())) {
            throw new RegleGestionException("La date de l'absence ne peut pas être dans le futur.");
        }
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        AnneeScolaire active = etablissement != null ? etablissement.getAnneeScolaireActive() : null;
        if (active != null && (date.isBefore(active.getDateDebut()) || date.isAfter(active.getDateFin()))) {
            throw new RegleGestionException("La date de l'absence doit être comprise dans l'année scolaire active ("
                    + active.getDateDebut() + " au " + active.getDateFin() + ").");
        }
    }

    /** Un motif/justificatif ne concerne que les absences/retards élève, pas les modifications ponctuelles d'EDT - cf. EDT-06. */
    private void verifierAbsenceEleve(Absence absence) {
        if (absence.getType() != TypeAbsence.ABSENCE && absence.getType() != TypeAbsence.RETARD) {
            throw new RegleGestionException("Seules les absences/retards d'élève peuvent avoir un motif ou un justificatif.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Absence findById(UUID id) {
        Absence absence = absenceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Absence", id));
        securityService.verifierMemeEtablissement(absence.getEtablissementId());
        return absence;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Absence> historiqueEleve(UUID eleveId, LocalDate debut, LocalDate fin) {
        return absenceRepository.findByEleveIdAndDateBetweenAndEtablissementId(eleveId, debut, fin, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Absence> historiqueEleve(UUID eleveId, LocalDate debut, LocalDate fin, Pageable pageable) {
        return absenceRepository.findByEleveIdAndDateBetweenAndEtablissementId(eleveId, debut, fin, TenantContext.get(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public double tauxAssiduite(UUID eleveId, long nombreTotalCreneauxPeriode) {
        long absencesNonJustifiees = absenceRepository
                .countByEleveIdAndStatutJustificationNot(eleveId, StatutJustification.JUSTIFIE);
        return calculerTaux(absencesNonJustifiees, nombreTotalCreneauxPeriode);
    }

    @Override
    @Transactional(readOnly = true)
    public double tauxAssiduiteSurPeriode(UUID eleveId, UUID classeId, UUID anneeScolaireId, LocalDate debut, LocalDate fin) {
        LocalDate finEffective = com.gestionscolaire.regles.CreneauxSurPlage.finEffective(fin);
        long creneaux = com.gestionscolaire.regles.CreneauxSurPlage.compter(
                creneauEdtRepository.findByClasseIdAndAnneeScolaireIdAndEtablissementId(classeId, anneeScolaireId, TenantContext.get()),
                debut, finEffective);
        return calculerTaux(compterNonJustifiees(eleveId, debut, fin), creneaux);
    }

    /** Formule du taux d'assiduité (%), partagée entre le calcul "depuis toujours" (bulletin) et le calcul borné à une période (ABS-07). */
    private double calculerTaux(long absencesNonJustifiees, long nombreTotalCreneaux) {
        if (nombreTotalCreneaux <= 0) {
            return 100.0;
        }
        double taux = 100.0 * (1 - ((double) absencesNonJustifiees / nombreTotalCreneaux));
        return Math.max(0.0, Math.round(taux * 100.0) / 100.0);
    }

    @Override
    @Transactional(readOnly = true)
    public long compterNonJustifiees(UUID eleveId) {
        return absenceRepository.countByEleveIdAndStatutJustificationNot(eleveId, StatutJustification.JUSTIFIE);
    }

    @Override
    @Transactional(readOnly = true)
    public long compterNonJustifiees(UUID eleveId, LocalDate debut, LocalDate fin) {
        // Absences seulement : un retard n'est pas une absence et ne doit pas coûter autant de points
        // de conduite (le réglage parle de "pénalité par absence non justifiée / incident").
        return absenceRepository.countByEleveIdAndTypeAndStatutJustificationNotAndDateBetween(
                eleveId, TypeAbsence.ABSENCE, StatutJustification.JUSTIFIE, debut, fin);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        notificationInterneService.supprimerNotificationsAbsence(id);
        absenceRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public AlerteAssiduite evaluerAlerte(UUID eleveId, LocalDate debut, LocalDate fin) {
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        int seuilAbsences = etablissement != null ? etablissement.getSeuilAlerteAbsencesNonJustifiees() : 3;
        int seuilRetards = etablissement != null ? etablissement.getSeuilAlerteRetardsNonJustifies() : 3;

        long absencesNonJustifiees = absenceRepository.countByEleveIdAndTypeAndStatutJustificationNotAndDateBetween(
                eleveId, TypeAbsence.ABSENCE, StatutJustification.JUSTIFIE, debut, fin);
        long retardsNonJustifies = absenceRepository.countByEleveIdAndTypeAndStatutJustificationNotAndDateBetween(
                eleveId, TypeAbsence.RETARD, StatutJustification.JUSTIFIE, debut, fin);

        return new AlerteAssiduite(absencesNonJustifiees, retardsNonJustifies, seuilAbsences, seuilRetards,
                absencesNonJustifiees >= seuilAbsences, retardsNonJustifies >= seuilRetards);
    }

    @Override
    @Transactional(readOnly = true)
    public LigneRecapitulatifAssiduite genererRecapitulatifEleve(UUID eleveId, LocalDate debut, LocalDate fin) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        UUID classeId = etablissement != null && etablissement.getAnneeScolaireActive() != null
                ? inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, etablissement.getAnneeScolaireActive().getId())
                        .map(i -> i.getClasse().getId()).orElse(null)
                : null;
        return construireLigneRecapitulatif(eleve, classeId, debut, fin, etablissement);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneRecapitulatifAssiduite> genererRecapitulatifClasse(UUID classeId, LocalDate debut, LocalDate fin) {
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        return inscriptionRepository.findByClasseIdAndStatutAndEtablissementId(classeId, StatutDossier.VALIDE, TenantContext.get()).stream()
                .map(inscription -> construireLigneRecapitulatif(inscription.getEleve(), classeId, debut, fin, etablissement))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] genererRecapitulatifElevePdf(UUID eleveId, LocalDate debut, LocalDate fin) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        LigneRecapitulatifAssiduite ligne = genererRecapitulatifEleve(eleveId, debut, fin);
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        String titre = "Élève : " + eleve.getNom() + " " + eleve.getPrenom() + " (matricule " + eleve.getMatricule() + ")";
        return RecapitulatifAssiduitePdfGenerator.generer(titre, debut, fin, List.of(ligne), etablissement);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] genererRecapitulatifClassePdf(UUID classeId, LocalDate debut, LocalDate fin) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new ResourceNotFoundException("Classe", classeId));
        securityService.verifierMemeEtablissement(classe.getEtablissementId());
        List<LigneRecapitulatifAssiduite> lignes = genererRecapitulatifClasse(classeId, debut, fin);
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        return RecapitulatifAssiduitePdfGenerator.generer("Classe : " + classe.getNom(), debut, fin, lignes, etablissement);
    }

    /**
     * Construit la ligne récapitulative d'un élève : absences/retards justifiés et non justifiés sur la
     * période, taux d'assiduité borné à cette période (nombre de créneaux hebdomadaires de sa classe comme
     * approximation du volume de cours, cohérent avec le calcul utilisé pour le bulletin), et dépassement
     * des seuils d'alerte paramétrés - cf. ABS-05/ABS-07.
     */
    private LigneRecapitulatifAssiduite construireLigneRecapitulatif(Eleve eleve, UUID classeId, LocalDate debut,
                                                                        LocalDate fin, Etablissement etablissement) {
        long absencesJustifiees = absenceRepository.countByEleveIdAndTypeAndStatutJustificationAndDateBetween(
                eleve.getId(), TypeAbsence.ABSENCE, StatutJustification.JUSTIFIE, debut, fin);
        long absencesNonJustifiees = absenceRepository.countByEleveIdAndTypeAndStatutJustificationNotAndDateBetween(
                eleve.getId(), TypeAbsence.ABSENCE, StatutJustification.JUSTIFIE, debut, fin);
        long retardsJustifies = absenceRepository.countByEleveIdAndTypeAndStatutJustificationAndDateBetween(
                eleve.getId(), TypeAbsence.RETARD, StatutJustification.JUSTIFIE, debut, fin);
        long retardsNonJustifies = absenceRepository.countByEleveIdAndTypeAndStatutJustificationNotAndDateBetween(
                eleve.getId(), TypeAbsence.RETARD, StatutJustification.JUSTIFIE, debut, fin);

        // Créneaux réellement programmés sur la plage (et non ceux d'une seule semaine) ; un retard
        // n'est pas une absence et ne fait pas baisser le taux d'assiduité.
        long nombreCreneauxPeriode = classeId != null && etablissement != null && etablissement.getAnneeScolaireActive() != null
                ? com.gestionscolaire.regles.CreneauxSurPlage.compter(creneauEdtRepository.findByClasseIdAndAnneeScolaireIdAndEtablissementId(
                        classeId, etablissement.getAnneeScolaireActive().getId(), TenantContext.get()),
                        debut, com.gestionscolaire.regles.CreneauxSurPlage.finEffective(fin))
                : 0;
        double taux = calculerTaux(absencesNonJustifiees, nombreCreneauxPeriode);

        int seuilAbsences = etablissement != null ? etablissement.getSeuilAlerteAbsencesNonJustifiees() : 3;
        int seuilRetards = etablissement != null ? etablissement.getSeuilAlerteRetardsNonJustifies() : 3;

        return new LigneRecapitulatifAssiduite(eleve.getId(), eleve.getMatricule(), eleve.getNom(), eleve.getPrenom(),
                absencesJustifiees, absencesNonJustifiees, retardsJustifies, retardsNonJustifies, taux,
                absencesNonJustifiees >= seuilAbsences, retardsNonJustifies >= seuilRetards);
    }
}
