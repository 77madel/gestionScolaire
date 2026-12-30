package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.absences.CoursPrevus;
import com.gestionscolaire.absences.MessagesAbsenceService;
import com.gestionscolaire.absences.SeuilsAbsenceService;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.model.enums.TypeMotifAbsence;
import com.gestionscolaire.pdf.RecapitulatifAssiduitePdfGenerator;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.CreneauEdtRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.AbsenceService;
import com.gestionscolaire.service.AlerteAssiduite;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.model.enums.DemiJournee;
import com.gestionscolaire.service.LigneRecapitulatifAssiduite;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AbsenceServiceImpl implements AbsenceService {

    private static final Set<String> TYPES_JUSTIFICATIF_AUTORISES = Set.of("application/pdf", "image/jpeg", "image/png");
    private static final long TAILLE_JUSTIFICATIF_MAX = 5 * 1024 * 1024; // 5 Mo

    private final AbsenceRepository absenceRepository;
    private final InscriptionRepository inscriptionRepository;
    private final TuteurRepository tuteurRepository;
    private final CreneauEdtRepository creneauEdtRepository;
    private final EleveRepository eleveRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final StorageService storageService;
    private final EtablissementRepository etablissementRepository;
    private final NotificationInterneService notificationInterneService;
    private final ClasseRepository classeRepository;
    private final SecurityService securityService;
    private final CoursPrevus coursPrevus;
    private final MessagesAbsenceService messages;
    private final SeuilsAbsenceService seuils;
    private final AuteurCourant auteur;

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
        if (absence.getSaisiPar() == null) {
            absence.setSaisiPar(auteur.utilisateur());
        }
        if (absence.getCreneau() != null) {
            absence.setDemiJournee(DemiJournee.de(absence.getCreneau().getHeureDebut()));
        }
        Absence enregistree = absenceRepository.save(absence);
        if (absence.getEleve() != null) {
            messages.suivre(absence.getEleve(), absence.getDate());
            seuils.verifier(List.of(absence.getEleve()));
        }
        return enregistree;
    }

    @Override
    public Absence justifier(UUID id, TypeMotifAbsence typeMotif, String motif) {
        Absence absence = findById(id);
        verifierAbsenceEleve(absence);
        if (typeMotif == null) {
            throw new RegleGestionException("Le motif (maladie, autorisation, événement familial ou sans motif) est obligatoire pour justifier une absence.");
        }
        absence.setStatutJustification(StatutJustification.JUSTIFIE);
        absence.setTypeMotif(typeMotif);
        absence.setMotif(motif);
        absence.setJustifiePar(auteur.utilisateur());
        absence.setJustifieLe(LocalDateTime.now());
        Absence justifiee = absenceRepository.save(absence);
        messages.suivre(absence.getEleve(), absence.getDate());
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
        LocalDate avant = absence.getDate();
        if (absence.getAppel() != null && !avant.equals(date)) {
            throw new RegleGestionException("Cette absence vient d'un appel : sa date ne change pas.");
        }
        corrigerAppel(absence);
        absence.setDate(date);
        absence.setType(type);
        absence.setTypeMotif(typeMotif);
        absence.setMotif(motif);
        Absence corrigee = absenceRepository.save(absence);
        messages.suivre(absence.getEleve(), avant);
        if (!avant.equals(date)) {
            messages.suivre(absence.getEleve(), date);
        }
        return corrigee;
    }

    /** L'appareil de l'enseignant verra que l'appel a changé, au lieu de remettre sa version (règle 28). */
    private static void corrigerAppel(Absence absence) {
        if (absence.getAppel() != null) {
            absence.getAppel().setVersion(absence.getAppel().getVersion() + 1);
        }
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
        absence.setNomFichierJustificatif(com.gestionscolaire.fichier.DocumentRecu.nom(fichier));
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
        long creneaux = coursPrevus.compter(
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
        Absence absence = findById(id);
        corrigerAppel(absence);
        notificationInterneService.supprimerNotificationsAbsence(id);
        absenceRepository.delete(absence);
        if (absence.getEleve() != null) {
            messages.suivre(absence.getEleve(), absence.getDate());
        }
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
        return inscriptionRepository.findAdmis(classeId, TenantContext.get()).stream()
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
                ? coursPrevus.compter(creneauEdtRepository.findByClasseIdAndAnneeScolaireIdAndEtablissementId(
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
