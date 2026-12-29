package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.dto.BulletinGenerationNiveauResultatDto;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypeEvaluation;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.pdf.BulletinPdfGenerator;
import com.gestionscolaire.pdf.MaquetteBulletinConfig;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.model.enums.TypeNotification;
import com.gestionscolaire.service.AbsenceService;
import com.gestionscolaire.service.BulletinService;
import com.gestionscolaire.service.NoteService;
import com.gestionscolaire.service.NotificationService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Automatise entièrement la production du bulletin scolaire : calcule la moyenne
 * générale pondérée par les coefficients, le rang dans la classe et le taux
 * d'assiduité, à partir des modules Notes et Absences - cf. NOT-06/NOT-07.
 * Un bulletin déjà publié n'est jamais modifié : toute correction crée une
 * nouvelle version (regenererNouvelleVersion).
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class BulletinServiceImpl implements BulletinService {

    private final BulletinRepository bulletinRepository;
    private final BulletinMatiereRepository bulletinMatiereRepository;
    private final ClasseRepository classeRepository;
    private final EleveRepository eleveRepository;
    private final PeriodeRepository periodeRepository;
    private final MatiereNiveauRepository matiereNiveauRepository;
    private final InscriptionRepository inscriptionRepository;
    private final CreneauEdtRepository creneauEdtRepository;
    private final NoteService noteService;
    private final AbsenceService absenceService;
    private final com.gestionscolaire.service.IncidentDisciplineService incidentDisciplineService;
    private final EtablissementRepository etablissementRepository;
    private final StorageService storageService;
    private final ObjectMapper objectMapper;
    private final SecurityService securityService;
    private final com.gestionscolaire.regles.ReglesCycleResolver reglesCycleResolver;
    private final DecisionFinAnneeRepository decisionFinAnneeRepository;
    private final NotificationService notificationService;

    @Override
    public Bulletin genererBulletin(UUID eleveId, UUID classeId, UUID periodeId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new ResourceNotFoundException("Classe", classeId));
        securityService.verifierMemeEtablissement(classe.getEtablissementId());
        Periode periode = periodeRepository.findById(periodeId)
                .orElseThrow(() -> new ResourceNotFoundException("Période", periodeId));
        securityService.verifierMemeEtablissement(periode.getEtablissementId());
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        int decimales = etablissement != null && etablissement.getBulletinDecimalesMoyenne() != null
                ? etablissement.getBulletinDecimalesMoyenne() : 2;

        List<MatiereNiveau> matieresDuNiveau = matieresApplicables(classe);
        com.gestionscolaire.regles.ReglesCycle regles = reglesCycleResolver.pour(classe);

        Map<UUID, BigDecimal> moyennesParMatiere = new TreeMap<>();
        Map<UUID, String> notesDetailParMatiere = new TreeMap<>();
        BigDecimal sommePonderee = BigDecimal.ZERO;
        BigDecimal sommeCoefficients = BigDecimal.ZERO;

        for (MatiereNiveau mn : matieresDuNiveau) {
            BigDecimal moyenneMatiere = noteService.moyenneMatiere(eleveId, mn.getMatiere().getId(), periodeId);
            if (moyenneMatiere != null) {
                moyennesParMatiere.put(mn.getMatiere().getId(), moyenneMatiere);
                sommePonderee = sommePonderee.add(moyenneMatiere.multiply(mn.getCoefficient()));
                sommeCoefficients = sommeCoefficients.add(mn.getCoefficient());
            }
            String notesDetail = formaterNotesDetail(noteService.findByEleveMatierePeriode(eleveId, mn.getMatiere().getId(), periodeId));
            if (notesDetail != null) {
                notesDetailParMatiere.put(mn.getMatiere().getId(), notesDetail);
            }
        }

        // Note de conduite paramétrée sur 20, ramenée à l'échelle des moyennes du cycle.
        BigDecimal noteConduite = regles.depuisParametrage(calculerNoteConduite(eleveId, periode, etablissement));
        BigDecimal coefConduite = poidsConduite(etablissement);
        // La conduite seule ne fait pas une moyenne : un élève sans aucune note n'est pas classé.
        if (coefConduite.compareTo(BigDecimal.ZERO) > 0 && !moyennesParMatiere.isEmpty()) {
            sommePonderee = sommePonderee.add(noteConduite.multiply(coefConduite));
            sommeCoefficients = sommeCoefficients.add(coefConduite);
        }

        BigDecimal moyenneGenerale = sommeCoefficients.compareTo(BigDecimal.ZERO) > 0
                ? sommePonderee.divide(sommeCoefficients, decimales, RoundingMode.HALF_UP)
                : null;

        // Sur la période du bulletin : absences de la période / créneaux programmés sur la période
        // (avant : toutes les absences depuis toujours / créneaux d'une seule semaine, au moins 1).
        double tauxAssiduite = absenceService.tauxAssiduiteSurPeriode(eleveId, classeId, classe.getAnneeScolaire().getId(),
                periode.getDateDebut(), periode.getDateFin());

        Integer rang = calculerRang(classeId, periode, eleveId, moyenneGenerale, decimales, etablissement);

        Bulletin bulletin = Bulletin.builder()
                .eleve(eleve)
                .classe(classe)
                .periode(periode)
                .moyenneGenerale(moyenneGenerale)
                .rang(rang)
                .tauxAssiduite(BigDecimal.valueOf(tauxAssiduite))
                .noteConduite(noteConduite)
                .decisionConseil(calculerMentionAutomatique(moyenneGenerale, etablissement, regles))
                .decisionConseilFinale(periode.isPeriodeFinale() ? resoudreDecisionFinale(eleveId, classe) : null)
                .statut(StatutBulletin.BROUILLON)
                .version(1)
                .dateGeneration(LocalDateTime.now())
                .build();
        bulletin = bulletinRepository.save(bulletin);

        for (MatiereNiveau mn : matieresDuNiveau) {
            BigDecimal moyenneMatiere = moyennesParMatiere.get(mn.getMatiere().getId());
            BulletinMatiere ligne = BulletinMatiere.builder()
                    .bulletin(bulletin)
                    .matiere(mn.getMatiere())
                    .moyenneMatiere(moyenneMatiere)
                    .coefficient(mn.getCoefficient())
                    .notesDetail(notesDetailParMatiere.get(mn.getMatiere().getId()))
                    .build();
            bulletinMatiereRepository.save(ligne);
        }

        List<BulletinMatiere> lignesGenerees = bulletinMatiereRepository.findByBulletinId(bulletin.getId());
        byte[] pdf = genererPdf(bulletin, lignesGenerees, etablissement);
        String chemin = storageService.sauvegarder("bulletins", bulletin.getId() + ".pdf", pdf);
        bulletin.setFichierPdf(chemin);
        bulletin = bulletinRepository.save(bulletin);

        return bulletin;
    }

    /** Détail compact des notes individuelles (ex. "Devoir : 15, Composition : 17") - cf. NOT-07. */
    private String formaterNotesDetail(List<Note> notes) {
        if (notes.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (Note note : notes) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(libelleTypeEvaluation(note.getEvaluation().getTypeEvaluation())).append(" : ").append(note.getValeur());
        }
        return sb.toString();
    }

    private String libelleTypeEvaluation(TypeEvaluation type) {
        return switch (type) {
            case DEVOIR -> "Devoir";
            case COMPOSITION -> "Composition";
            case EXAMEN -> "Examen";
            default -> type.name();
        };
    }

    /**
     * Vraie décision du conseil de classe (passage/redoublement/sortie), reprise de DecisionFinAnnee
     * uniquement si elle a déjà été validée par l'administration - cf. NOT-07. Une proposition encore
     * en attente n'est jamais affichée sur le bulletin (pas de bascule par défaut, cf. règles de gestion).
     */
    private String resoudreDecisionFinale(UUID eleveId, Classe classe) {
        return decisionFinAnneeRepository.findByEleveIdAndAnneeScolaireId(eleveId, classe.getAnneeScolaire().getId())
                .filter(decision -> decision.getStatut() == StatutDecision.VALIDEE)
                .map(decision -> {
                    String niveau = decision.getNiveauValide() != null ? " (" + decision.getNiveauValide().getLibelle() + ")" : "";
                    return switch (decision.getTypeDecision()) {
                        case PASSAGE -> "Passage en classe supérieure" + niveau;
                        case REDOUBLEMENT -> "Redoublement" + niveau;
                        case SORTIE -> "Sortie de l'établissement";
                    };
                })
                .orElse(null);
    }

    /**
     * Mention automatique (Félicitations/Encouragements/Avertissement) à partir des seuils
     * configurés par l'établissement - remplit automatiquement la décision du conseil. Un
     * seuil non configuré (null) désactive simplement cette mention.
     */
    private String calculerMentionAutomatique(BigDecimal moyenneGenerale, Etablissement etablissement,
                                              com.gestionscolaire.regles.ReglesCycle regles) {
        if (moyenneGenerale == null || etablissement == null) {
            return null;
        }
        // Seuils paramétrés sur 20, comparés dans l'échelle du cycle (sur 10 en 1er cycle).
        BigDecimal felicitations = regles.depuisParametrage(etablissement.getBulletinSeuilFelicitations());
        BigDecimal encouragements = regles.depuisParametrage(etablissement.getBulletinSeuilEncouragements());
        BigDecimal avertissement = regles.depuisParametrage(etablissement.getBulletinSeuilAvertissement());
        if (felicitations != null && moyenneGenerale.compareTo(felicitations) >= 0) {
            return "Félicitations";
        }
        if (encouragements != null && moyenneGenerale.compareTo(encouragements) >= 0) {
            return "Encouragements";
        }
        if (avertissement != null && moyenneGenerale.compareTo(avertissement) < 0) {
            return "Avertissement";
        }
        return null;
    }

    @Override
    public List<Bulletin> genererPourClasse(UUID classeId, UUID periodeId) {
        return inscriptionRepository.findByClasseIdAndStatutAndEtablissementId(classeId, StatutDossier.VALIDE, TenantContext.get())
                .stream()
                .map(inscription -> inscription.getEleve().getId())
                .filter(eleveId -> bulletinRepository.findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(eleveId, periodeId).isEmpty())
                .map(eleveId -> genererBulletin(eleveId, classeId, periodeId))
                .toList();
    }

    /**
     * Génère en lot pour chaque classe du niveau, en isolant les échecs par classe : contrairement
     * à genererPourClasse, l'échec d'une classe n'empêche pas la génération des autres - cf. NOT-08.
     */
    @Override
    public List<BulletinGenerationNiveauResultatDto> genererPourNiveau(UUID niveauId, UUID periodeId) {
        Periode periode = periodeRepository.findById(periodeId)
                .orElseThrow(() -> new ResourceNotFoundException("Période", periodeId));
        securityService.verifierMemeEtablissement(periode.getEtablissementId());
        List<Classe> classes = classeRepository.findByNiveauIdAndAnneeScolaireIdAndEtablissementId(
                niveauId, periode.getAnneeScolaire().getId(), TenantContext.get());

        List<BulletinGenerationNiveauResultatDto> resultats = new ArrayList<>();
        for (Classe classe : classes) {
            try {
                List<Bulletin> generes = genererPourClasse(classe.getId(), periodeId);
                resultats.add(new BulletinGenerationNiveauResultatDto(classe.getId(), classe.getNom(), generes.size(), null));
            } catch (Exception e) {
                log.error("Échec de la génération en lot des bulletins pour la classe {} / période {}",
                        classe.getId(), periodeId, e);
                resultats.add(new BulletinGenerationNiveauResultatDto(classe.getId(), classe.getNom(), 0, e.getMessage()));
            }
        }
        return resultats;
    }

    /**
     * Matières applicables à une classe : celles génériques de son niveau, plus celles
     * spécifiques à sa filière le cas échéant - cf. CLS-04.
     */
    private List<MatiereNiveau> matieresApplicables(Classe classe) {
        List<MatiereNiveau> generiques = matiereNiveauRepository.findByNiveauIdAndFiliereIsNullAndEtablissementId(
                classe.getNiveau().getId(), TenantContext.get());
        if (classe.getFiliere() == null) {
            return generiques;
        }
        List<MatiereNiveau> specifiques = matiereNiveauRepository
                .findByNiveauIdAndFiliereIdAndEtablissementId(classe.getNiveau().getId(), classe.getFiliere().getId(), TenantContext.get());
        List<MatiereNiveau> combinees = new ArrayList<>(specifiques);
        combinees.addAll(generiques);
        return combinees;
    }

    /**
     * Calcule le rang de l'élève par comparaison de sa moyenne générale à celle des autres élèves
     * de la classe. Seules les inscriptions validées comptent dans l'effectif concurrent, cohérent
     * avec genererPourClasse() et le reste de l'effectif "réel" d'une classe (cf. ABS-07).
     */
    private Integer calculerRang(UUID classeId, Periode periode, UUID eleveId, BigDecimal moyenneEleve, int decimales,
                              Etablissement etablissement) {
        if (moyenneEleve == null) {
            return null; // Non classé.
        }
        List<Inscription> inscriptions = inscriptionRepository.findByClasseIdAndStatutAndEtablissementId(classeId, StatutDossier.VALIDE, TenantContext.get());
        List<BigDecimal> moyennes = new ArrayList<>();
        BigDecimal coefConduite = poidsConduite(etablissement);

        for (Inscription inscription : inscriptions) {
            UUID autreEleveId = inscription.getEleve().getId();
            List<MatiereNiveau> matieresDuNiveau = matieresApplicables(inscription.getClasse());

            BigDecimal sommePonderee = BigDecimal.ZERO;
            BigDecimal sommeCoefficients = BigDecimal.ZERO;
            for (MatiereNiveau mn : matieresDuNiveau) {
                BigDecimal moyenneMatiere = noteService.moyenneMatiere(autreEleveId, mn.getMatiere().getId(), periode.getId());
                if (moyenneMatiere != null) {
                    sommePonderee = sommePonderee.add(moyenneMatiere.multiply(mn.getCoefficient()));
                    sommeCoefficients = sommeCoefficients.add(mn.getCoefficient());
                }
            }
            if (sommeCoefficients.signum() > 0 && coefConduite.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal noteConduiteAutre = reglesCycleResolver.pour(inscription.getClasse())
                        .depuisParametrage(calculerNoteConduite(autreEleveId, periode, etablissement));
                sommePonderee = sommePonderee.add(noteConduiteAutre.multiply(coefConduite));
                sommeCoefficients = sommeCoefficients.add(coefConduite);
            }
            if (sommeCoefficients.compareTo(BigDecimal.ZERO) > 0) {
                moyennes.add(sommePonderee.divide(sommeCoefficients, decimales, RoundingMode.HALF_UP));
            }
        }

        // Ex æquo : même rang, rang suivant sauté (1, 2, 2, 4).
        return com.gestionscolaire.regles.Moyennes.rangDe(moyenneEleve, moyennes);
    }

    /**
     * Note de conduite (/base) : part d'une note de base fixée par l'établissement et
     * retire une pénalité par absence non justifiée ou incident disciplinaire enregistré
     * sur la période (plancher à 0).
     */
    private BigDecimal calculerNoteConduite(UUID eleveId, Periode periode, Etablissement etablissement) {
        BigDecimal base = etablissement != null && etablissement.getBulletinConduiteNoteBase() != null
                ? etablissement.getBulletinConduiteNoteBase() : new BigDecimal("18.00");
        BigDecimal penalite = etablissement != null && etablissement.getBulletinConduitePenalite() != null
                ? etablissement.getBulletinConduitePenalite() : new BigDecimal("2.00");

        long absencesNonJustifiees = absenceService.compterNonJustifiees(eleveId, periode.getDateDebut(), periode.getDateFin());
        long incidents = incidentDisciplineService.compterSurPeriode(eleveId, periode.getId());

        BigDecimal note = base.subtract(penalite.multiply(BigDecimal.valueOf(absencesNonJustifiees + incidents)));
        return note.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : note;
    }

    private BigDecimal poidsConduite(Etablissement etablissement) {
        return etablissement != null && etablissement.getBulletinCoefConduite() != null
                ? etablissement.getBulletinCoefConduite() : BigDecimal.ONE;
    }

    /**
     * Si l'établissement a chargé sa propre maquette PDF, le bulletin est généré par-dessus
     * celle-ci aux coordonnées configurées ; sinon la mise en page générique est utilisée.
     */
    private byte[] genererPdf(Bulletin bulletin, List<BulletinMatiere> lignes, Etablissement etablissement) {
        boolean afficherRang = etablissement == null || etablissement.isBulletinAfficherRang();
        boolean afficherAssiduite = etablissement == null || etablissement.isBulletinAfficherAssiduite();

        if (etablissement != null && etablissement.getBulletinMaquettePdf() != null
                && !etablissement.getBulletinMaquettePdf().isBlank()) {
            byte[] maquette = storageService.lire(etablissement.getBulletinMaquettePdf());
            MaquetteBulletinConfig config = parserMaquetteConfig(etablissement.getBulletinMaquettePositions());
            return BulletinPdfGenerator.genererSurMaquette(bulletin, lignes, maquette, config, afficherRang, afficherAssiduite);
        }
        byte[] logo = etablissement != null && etablissement.getLogo() != null && !etablissement.getLogo().isBlank()
                ? storageService.lire(etablissement.getLogo()) : null;
        // Contrairement au logo, le cachet n'a aujourd'hui aucun circuit d'upload dédié : on tente sa
        // lecture sans jamais faire échouer la génération du bulletin si la valeur stockée n'est pas
        // (ou plus) un chemin de fichier valide.
        byte[] cachet = null;
        if (etablissement != null && etablissement.getCachet() != null && !etablissement.getCachet().isBlank()) {
            try {
                cachet = storageService.lire(etablissement.getCachet());
            } catch (java.io.UncheckedIOException ignore) {
                cachet = null;
            }
        }
        return BulletinPdfGenerator.generer(bulletin, lignes, etablissement, afficherRang, afficherAssiduite, logo, cachet);
    }

    private MaquetteBulletinConfig parserMaquetteConfig(String positionsJson) {
        if (positionsJson == null || positionsJson.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(positionsJson, MaquetteBulletinConfig.class);
        } catch (Exception e) {
            return null;
        }
    }

    /** Notifie les tuteurs ayant un compte à la publication du bulletin - cf. COM-01. */
    @Override
    public Bulletin publier(UUID id) {
        Bulletin bulletin = findById(id);
        if (bulletin.getStatut() == StatutBulletin.PUBLIE) {
            throw new RegleGestionException("Ce bulletin est déjà publié.");
        }
        bulletin.setStatut(StatutBulletin.PUBLIE);
        Bulletin publie = bulletinRepository.save(bulletin);

        notificationService.notifierTuteursEleve(publie.getEleve().getId(), TypeNotification.BULLETIN_PUBLIE,
                "Le bulletin de " + publie.getEleve().getPrenom() + " " + publie.getEleve().getNom()
                        + " pour la période " + publie.getPeriode().getLibelle() + " est disponible.");

        return publie;
    }

    @Override
    public Bulletin regenererNouvelleVersion(UUID bulletinExistantId) {
        Bulletin ancien = findById(bulletinExistantId);
        Bulletin nouveau = genererBulletin(ancien.getEleve().getId(), ancien.getClasse().getId(), ancien.getPeriode().getId());
        nouveau.setVersion(ancien.getVersion() + 1);
        return bulletinRepository.save(nouveau);
    }

    @Override
    public Bulletin saisirAppreciationGenerale(UUID id, String appreciation) {
        Bulletin bulletin = findById(id);
        if (bulletin.getStatut() == StatutBulletin.PUBLIE) {
            throw new RegleGestionException(
                    "Ce bulletin est déjà publié : passez par une nouvelle version pour corriger l'appréciation générale.");
        }
        securityService.verifierProfesseurPrincipal(bulletin.getClasse());
        bulletin.setAppreciationGenerale(appreciation);
        return bulletinRepository.save(bulletin);
    }

    @Override
    @Transactional(readOnly = true)
    public Bulletin findById(UUID id) {
        Bulletin bulletin = bulletinRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bulletin", id));
        securityService.verifierMemeEtablissement(bulletin.getEtablissementId());
        return bulletin;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Bulletin> findByEleve(UUID eleveId) {
        return bulletinRepository.findByEleveIdAndEtablissementIdOrderByPeriodeIdDescVersionDesc(eleveId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Bulletin> findByEleve(UUID eleveId, Pageable pageable) {
        return bulletinRepository.findByEleveIdAndEtablissementId(eleveId, TenantContext.get(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Bulletin> findByElevePublies(UUID eleveId, Pageable pageable) {
        return bulletinRepository.findDernieresVersionsPubliees(eleveId, StatutBulletin.PUBLIE, TenantContext.get(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Bulletin> classementClasse(UUID classeId, UUID periodeId) {
        return bulletinRepository.findByClasseIdAndPeriodeIdAndEtablissementIdOrderByRangAsc(classeId, periodeId, TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        if (findById(id).getStatut() == StatutBulletin.PUBLIE) {
            throw new RegleGestionException("Ce bulletin est publié : il ne se supprime pas. Faites une nouvelle version pour le corriger.");
        }
        bulletinRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Bulletin> findSupprimes() {
        return bulletinRepository.findSupprimes(TenantContext.get());
    }

    @Override
    public Bulletin restaurer(UUID id) {
        if (bulletinRepository.restaurer(id, TenantContext.get()) == 0) {
            throw new ResourceNotFoundException("Bulletin", id);
        }
        return findById(id);
    }
}
