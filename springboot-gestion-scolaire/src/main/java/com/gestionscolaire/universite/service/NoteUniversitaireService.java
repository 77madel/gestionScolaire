package com.gestionscolaire.universite.service;

import com.gestionscolaire.service.ClasseurSimple;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.CorrectionNote;
import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.model.EvaluationUniversitaire;
import com.gestionscolaire.universite.model.ExamenPlace;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Justificatif;
import com.gestionscolaire.universite.model.NoteUniversitaire;
import com.gestionscolaire.universite.model.OrganisationExamen;
import com.gestionscolaire.universite.model.StatutControle;
import com.gestionscolaire.universite.model.StatutCorrection;
import com.gestionscolaire.universite.repository.CorrectionNoteRepository;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.EvaluationUniversitaireRepository;
import com.gestionscolaire.universite.repository.ExamenPlaceRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.NoteUniversitaireRepository;
import com.gestionscolaire.universite.repository.OrganisationExamenRepository;
import com.gestionscolaire.universite.repository.SoutenanceRepository;
import com.gestionscolaire.universite.service.EvaluationUniversitaireService.Situation;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.service.ReferentielNotes.Etudiant;
import com.gestionscolaire.universite.web.EvaluationDtos.AnomalieImportDto;
import com.gestionscolaire.universite.web.EvaluationDtos.CorrectionDto;
import com.gestionscolaire.universite.web.EvaluationDtos.DecisionCorrectionDto;
import com.gestionscolaire.universite.web.EvaluationDtos.DemandeCorrectionDto;
import com.gestionscolaire.universite.web.EvaluationDtos.FeuilleNotesDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ImportNotesDto;
import com.gestionscolaire.universite.web.EvaluationDtos.LigneNoteDto;
import com.gestionscolaire.universite.web.EvaluationDtos.NoteSaisieDto;
import com.gestionscolaire.universite.web.EvaluationDtos.NotesEnregistreesDto;
import com.gestionscolaire.universite.web.EvaluationDtos.RefusNoteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Saisie, import et correction des notes (EF-EVA-05 à 07 et 09). */
@Service
@RequiredArgsConstructor
@Transactional
public class NoteUniversitaireService {

    private static final List<String> COLONNES = List.of("Matricule", "Nom", "Prénom", "Note");
    private static final List<String> COLONNES_ANONYMES = List.of("Copie", "Note");
    /** Ce que la colonne « Note » du classeur accepte à la place d'un nombre. */
    private static final Map<String, EtatNote> ABREVIATIONS = Map.of("abs", EtatNote.ABSENT, "abj", EtatNote.ABSENT_JUSTIFIE, "nr", EtatNote.NON_REMISE);
    /** Demandes déjà décidées que la liste montre encore. */
    private static final int DECIDEES_AFFICHEES = 50;

    private final NoteUniversitaireRepository noteRepository;
    private final CorrectionNoteRepository correctionRepository;
    private final EvaluationUniversitaireRepository evaluationRepository;
    private final OrganisationExamenRepository examenRepository;
    private final ExamenPlaceRepository placeRepository;
    private final EcRepository ecRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final EffetsJury effetsJury;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EvaluationUniversitaireService evaluationService;
    private final ReferentielNotes referentielNotes;
    private final AnneeUniversitaireService anneeService;
    private final CalculAssiduite assiduite;
    private final AlertePresence alerte;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    /**
     * Une épreuve et les étudiants que la personne connectée y voit. copies : par inscription, quand les noms sont cachés ;
     * la place remplace alors l'inscription partout où l'étudiant est désigné. Sinon, copies est null.
     */
    record Feuille(Situation situation, EvaluationUniversitaire evaluation, List<Etudiant> tous, List<Etudiant> visibles, Map<UUID, ExamenPlace> copies) {

        boolean anonyme() {
            return copies != null;
        }

        UUID reference(UUID inscriptionId) {
            return anonyme() ? copies.get(inscriptionId).getId() : inscriptionId;
        }

        /** Ce que la personne connectée connaît de l'étudiant : son matricule, ou son numéro de copie. */
        String nommer(Etudiant e) {
            return anonyme() ? copies.get(e.id()).getCopie() : e.eleve().getMatricule();
        }

        Map<UUID, NoteUniversitaire> notes() {
            return situation.notes().getOrDefault(evaluation.getId(), Map.of());
        }
    }

    // --- Lecture ---

    @Transactional(readOnly = true)
    public FeuilleNotesDto feuille(UUID id) {
        Feuille f = lire(evaluationService.evaluation(id));
        Cours cours = f.situation().cours();
        String raison = raison(f);
        StatutControle statut = referentielNotes.controle(cours, f.evaluation().getType().session()).getStatut();
        Set<UUID> visibles = f.visibles().stream().map(Etudiant::id).collect(Collectors.toSet());
        List<CorrectionNote> corrections = correctionRepository.findByEvaluationIdOrderByDemandeeLeDesc(id).stream().filter(c -> visibles.contains(c.getInscriptionId())).toList();
        return new FeuilleNotesDto(evaluationService.presenter(f.situation()), evaluationService.presenter(f.situation(), f.evaluation(), f.tous()), statut,
                raison == null, raison, f.anonyme(), lignes(f, f.visibles()), f.anonyme() ? List.of() : presenter(corrections));
    }

    Feuille lire(EvaluationUniversitaire e) {
        Cours cours = referentielNotes.accessible(e.getAnneeId(), e.getEcId());
        Situation s = evaluationService.situation(cours);
        List<Etudiant> tous = evaluationService.passent(s, e);
        return lire(s, e, tous, referentielNotes.visibles(cours, tous));
    }

    /** Toutes les copies de l'épreuve, pour un second correcteur qui n'enseigne pas forcément ce cours. */
    Feuille lireEntiere(EvaluationUniversitaire e, Cours cours) {
        Situation s = evaluationService.situation(cours);
        List<Etudiant> tous = evaluationService.passent(s, e);
        return lire(s, e, tous, tous);
    }

    private Feuille lire(Situation s, EvaluationUniversitaire e, List<Etudiant> tous, List<Etudiant> visibles) {
        if (examenRepository.findById(e.getId()).filter(OrganisationExamen::cacheLesNoms).isEmpty()) {
            return new Feuille(s, e, tous, visibles, null);
        }
        Map<UUID, ExamenPlace> copies = placeRepository.findByEvaluationIdIn(List.of(e.getId())).stream()
                .collect(Collectors.toMap(ExamenPlace::getInscriptionId, Function.identity()));
        return new Feuille(s, e, tous, visibles.stream().filter(x -> copies.containsKey(x.id()))
                .sorted(Comparator.comparing(x -> copies.get(x.id()).getCopie())).toList(), copies);
    }

    /** Pourquoi la personne connectée n'écrit pas ici ; null si elle le peut. */
    private String raison(Feuille f) {
        if (anneeService.estCloturee(f.situation().cours().annee().getId())) {
            return "Cette année est clôturée : les notes ne changent plus.";
        }
        StatutControle statut = referentielNotes.controle(f.situation().cours(), f.evaluation().getType().session()).getStatut();
        if (statut != StatutControle.SAISIE) {
            return statut == StatutControle.VERROUILLE ? "Ces notes sont verrouillées. Pour en changer une, demandez une correction."
                    : "Ces notes sont transmises au responsable pédagogique : il doit les renvoyer pour qu'elles changent.";
        }
        if (!evaluationService.peutSaisir()) {
            return "L'enseignant saisit ses notes. La direction peut l'ouvrir au personnel dans les règles d'évaluation.";
        }
        return EvaluationUniversitaireService.passee(f.evaluation()) ? null
                : "L'épreuve a lieu le " + f.evaluation().getDate().format(ControlePlanning.DATE) + " : les notes se saisissent ensuite.";
    }

    private List<LigneNoteDto> lignes(Feuille f, List<Etudiant> etudiants) {
        Map<UUID, List<Justificatif>> justificatifs = assiduite.acceptes(etudiants.stream().map(e -> e.eleve().getId()).toList());
        Set<UUID> enAttente = correctionRepository.findByEvaluationIdOrderByDemandeeLeDesc(f.evaluation().getId()).stream()
                .filter(c -> c.getStatut() == StatutCorrection.DEMANDEE).map(CorrectionNote::getInscriptionId).collect(Collectors.toSet());
        return etudiants.stream().map(e -> {
            NoteUniversitaire n = f.notes().get(e.id());
            if (f.anonyme()) {
                return new LigneNoteDto(f.reference(e.id()), f.nommer(e), "", "", List.of(), n == null ? null : n.getEtat(), n == null ? null : n.getValeur(),
                        n == null ? 0 : n.getVersion(), false, false);
            }
            return new LigneNoteDto(e.id(), e.eleve().getMatricule(), e.eleve().getNom(), e.eleve().getPrenom(), ReferentielNotes.noms(e.groupes()),
                    n == null ? null : n.getEtat(), n == null ? null : n.getValeur(), n == null ? 0 : n.getVersion(),
                    justificatifs.getOrDefault(e.eleve().getId(), List.of()).stream().anyMatch(j -> j.couvre(f.evaluation().getDate())), enAttente.contains(e.id()));
        }).toList();
    }

    // --- Saisie (EF-EVA-05) ---

    /**
     * Enregistre chaque note séparément : une valeur refusée ne fait pas perdre les autres. Renvoyer deux fois la même
     * saisie ne change rien, un appareil qui n'a pas reçu la réponse peut donc recommencer.
     */
    @Transactional(noRollbackFor = NotesVerrouilleesException.class)
    public NotesEnregistreesDto enregistrer(UUID id, List<NoteSaisieDto> saisies) {
        EvaluationUniversitaire e = evaluationService.evaluation(id);
        evaluationService.modifiable(referentielNotes.accessible(e.getAnneeId(), e.getEcId()));
        Feuille f = lire(e);
        StatutControle statut = referentielNotes.controle(f.situation().cours(), e.getType().session()).getStatut();
        String raison = raison(f);
        if (statut != StatutControle.SAISIE) {
            contexte.tracer("REFUS_MODIFICATION_NOTE", "Evaluation", id, null, saisies.size() + " note(s) refusée(s), saisie " + statut.name().toLowerCase());
            throw new NotesVerrouilleesException(raison);
        }
        if (raison != null) {
            throw new RegleGestionException(raison);
        }
        List<RefusNoteDto> refus = ecrire(f, saisies);
        Set<UUID> envoyees = saisies.stream().map(NoteSaisieDto::inscriptionId).collect(Collectors.toSet());
        Feuille apres = lire(e);
        return new NotesEnregistreesDto(lignes(apres, apres.visibles().stream().filter(x -> envoyees.contains(apres.reference(x.id()))).toList()), refus);
    }

    List<RefusNoteDto> ecrire(Feuille f, List<NoteSaisieDto> saisies) {
        Map<UUID, Etudiant> visibles = f.visibles().stream().collect(Collectors.toMap(e -> f.reference(e.id()), Function.identity()));
        Map<UUID, NoteSaisieDto> dernieres = new LinkedHashMap<>();
        saisies.forEach(n -> dernieres.put(n.inscriptionId(), n));
        Set<UUID> soutenues = Set.copyOf(soutenanceRepository.inscriptionsNotees(f.evaluation().getId()));
        List<RefusNoteDto> refus = new ArrayList<>();
        List<NoteUniversitaire> ecrites = new ArrayList<>();
        List<NoteUniversitaire> videes = new ArrayList<>();
        List<String> avant = new ArrayList<>();
        List<String> apres = new ArrayList<>();
        for (NoteSaisieDto n : dernieres.values()) {
            Etudiant etudiant = visibles.get(n.inscriptionId());
            NoteUniversitaire actuelle = etudiant == null ? null : f.notes().get(etudiant.id());
            String erreur = etudiant == null ? "Cet étudiant n'est pas dans votre liste pour cette épreuve." : erreur(f.evaluation(), n.etat(), n.valeur());
            if (erreur == null && identique(actuelle, n.etat(), n.valeur())) {
                continue;
            }
            if (erreur == null && soutenues.contains(etudiant.id())) {
                erreur = "Cette note vient du jury de soutenance : elle se change dans la fiche du mémoire.";
            }
            if (erreur == null && n.version() != (actuelle == null ? 0 : actuelle.getVersion())) {
                erreur = "Cette note a changé entre-temps : elle est maintenant « " + decrire(actuelle) + " ».";
            }
            if (erreur != null) {
                refus.add(new RefusNoteDto(n.inscriptionId(), erreur));
                continue;
            }
            if (actuelle != null) {
                avant.add(f.nommer(etudiant) + " " + decrire(actuelle));
                apres.add(f.nommer(etudiant) + " " + decrire(n.etat(), n.valeur()));
            }
            if (n.etat() == null) {
                videes.add(actuelle);
            } else {
                ecrites.add(remplir(actuelle == null ? NoteUniversitaire.builder().evaluationId(f.evaluation().getId()).inscriptionId(etudiant.id()).build() : actuelle,
                        n.etat(), n.valeur()));
            }
        }
        noteRepository.deleteAll(videes);
        noteRepository.saveAllAndFlush(ecrites);
        if (!avant.isEmpty()) {
            contexte.tracer("MODIFICATION_NOTE", "Evaluation", f.evaluation().getId(), String.join(" ; ", avant), String.join(" ; ", apres));
        }
        return refus;
    }

    private NoteUniversitaire remplir(NoteUniversitaire note, EtatNote etat, BigDecimal valeur) {
        note.setEtat(etat);
        note.setValeur(etat == EtatNote.NOTE ? valeur : null);
        note.setVersion(note.getVersion() + 1);
        note.setSaisieLe(LocalDateTime.now());
        note.setSaisieParId(contexte.utilisateurId());
        return note;
    }

    /** Une note va de 0 au barème, avec deux décimales au plus (PR-16, SR-08). */
    static String erreur(EvaluationUniversitaire e, EtatNote etat, BigDecimal valeur) {
        if (etat != EtatNote.NOTE) {
            return null;
        }
        if (valeur == null) {
            return "Indiquez la note.";
        }
        if (valeur.signum() < 0 || valeur.compareTo(e.getBareme()) > 0) {
            return "La note doit être entre 0 et " + EvaluationUniversitaireService.nombre(e) + ".";
        }
        return valeur.stripTrailingZeros().scale() > 2 ? "Deux chiffres au plus après la virgule." : null;
    }

    private static boolean identique(NoteUniversitaire actuelle, EtatNote etat, BigDecimal valeur) {
        return actuelle == null ? etat == null : identique(actuelle.getEtat(), actuelle.getValeur(), etat, valeur);
    }

    private static boolean identique(EtatNote etat, BigDecimal valeur, EtatNote autreEtat, BigDecimal autreValeur) {
        return etat == autreEtat && (etat != EtatNote.NOTE || valeur.compareTo(autreValeur) == 0);
    }

    private static String decrire(NoteUniversitaire n) {
        return n == null ? "vide" : decrire(n.getEtat(), n.getValeur());
    }

    private static String decrire(EtatNote etat, BigDecimal valeur) {
        return etat == null ? "vide" : switch (etat) {
            case NOTE -> valeur.stripTrailingZeros().toPlainString().replace('.', ',');
            case ABSENT -> "absent";
            case ABSENT_JUSTIFIE -> "absent, justifié";
            case NON_REMISE -> "copie non remise";
        };
    }

    // --- Classeur (EF-EVA-07) ---

    /** Modèle à remplir, avec les étudiants et les notes déjà saisies. */
    @Transactional(readOnly = true)
    public PlanningService.Document classeur(UUID id) {
        Feuille f = lire(evaluationService.evaluation(id));
        List<List<String>> lignes = f.visibles().stream().map(e -> {
            NoteUniversitaire n = f.notes().get(e.id());
            String note = n == null ? "" : n.getEtat() == EtatNote.NOTE ? decrire(n)
                    : ABREVIATIONS.entrySet().stream().filter(a -> a.getValue() == n.getEtat()).findFirst().orElseThrow().getKey().toUpperCase();
            return f.anonyme() ? List.of(f.nommer(e), note) : List.of(e.eleve().getMatricule(), e.eleve().getNom(), e.eleve().getPrenom(), note);
        }).toList();
        return new PlanningService.Document("notes-" + f.situation().cours().ec().getCode() + "-" + f.evaluation().getDate() + ".xlsx",
                ClasseurSimple.generer("Notes", f.anonyme() ? COLONNES_ANONYMES : COLONNES, lignes));
    }

    /** Compare le classeur à la liste ; n'enregistre que si on le demande et qu'il ne reste aucun écart. */
    public ImportNotesDto importer(UUID id, MultipartFile fichier, boolean appliquer) {
        EvaluationUniversitaire evaluation = evaluationService.evaluation(id);
        evaluationService.modifiable(referentielNotes.accessible(evaluation.getAnneeId(), evaluation.getEcId()));
        Feuille f = lire(evaluation);
        String raison = raison(f);
        if (raison != null) {
            throw new RegleGestionException(raison);
        }
        String cle = f.anonyme() ? "Copie" : "Matricule";
        String nomCle = f.anonyme() ? "Ce numéro de copie" : "Ce matricule";
        Map<String, Etudiant> parCle = f.visibles().stream().collect(Collectors.toMap(e -> f.nommer(e).toUpperCase(), Function.identity()));
        List<AnomalieImportDto> anomalies = new ArrayList<>();
        List<NoteSaisieDto> saisies = new ArrayList<>();
        Set<UUID> lus = new HashSet<>();
        int modifiees = 0;
        int identiques = 0;
        int vides = 0;
        for (LecteurClasseur.Ligne ligne : LecteurClasseur.lire(fichier, f.anonyme() ? COLONNES_ANONYMES : COLONNES)) {
            String lue = ligne.texte(cle);
            try {
                Etudiant etudiant = parCle.get(ligne.obligatoire(cle).toUpperCase());
                if (etudiant == null) {
                    throw new RegleGestionException(nomCle + " n'est pas dans la liste de cette épreuve.");
                }
                if (!lus.add(etudiant.id())) {
                    throw new RegleGestionException(nomCle + " est présent deux fois.");
                }
                if (!f.anonyme()) {
                    verifierIdentite(ligne, etudiant.eleve());
                }
                NoteSaisieDto saisie = saisie(ligne, etudiant, f);
                NoteUniversitaire actuelle = f.notes().get(etudiant.id());
                if (saisie == null) {
                    vides++;
                } else if (identique(actuelle, saisie.etat(), saisie.valeur())) {
                    identiques++;
                } else {
                    modifiees += actuelle == null ? 0 : 1;
                    saisies.add(saisie);
                }
            } catch (RegleGestionException e) {
                anomalies.add(new AnomalieImportDto(ligne.numero(), lue, e.getMessage()));
            }
        }
        boolean enregistre = appliquer && anomalies.isEmpty();
        if (enregistre) {
            ecrire(f, saisies);
            contexte.tracer("IMPORT_NOTES", "Evaluation", id, null, saisies.size() + " note(s)");
        }
        return new ImportNotesDto(saisies.size() - modifiees, modifiees, identiques, vides, enregistre, anomalies);
    }

    private static void verifierIdentite(LecteurClasseur.Ligne ligne, Eleve eleve) {
        String lue = LecteurClasseur.cle(ligne.obligatoire("Nom") + ligne.obligatoire("Prénom"));
        if (!lue.equals(LecteurClasseur.cle(eleve.getNom() + eleve.getPrenom()))) {
            throw new RegleGestionException("Ce matricule est celui de " + eleve.getPrenom() + " " + eleve.getNom() + ", pas de "
                    + ligne.texte("Prénom") + " " + ligne.texte("Nom") + ".");
        }
    }

    /** null si la case est vide : elle ne change rien à la note déjà saisie. */
    private static NoteSaisieDto saisie(LecteurClasseur.Ligne ligne, Etudiant etudiant, Feuille f) {
        String texte = ligne.texte("Note");
        if (texte == null) {
            return null;
        }
        EtatNote etat = ABREVIATIONS.getOrDefault(LecteurClasseur.cle(texte), EtatNote.NOTE);
        BigDecimal valeur = etat == EtatNote.NOTE ? ligne.nombre("Note") : null;
        String erreur = erreur(f.evaluation(), etat, valeur);
        if (erreur != null) {
            throw new RegleGestionException(erreur);
        }
        NoteUniversitaire actuelle = f.notes().get(etudiant.id());
        return new NoteSaisieDto(f.reference(etudiant.id()), etat, valeur, actuelle == null ? 0 : actuelle.getVersion());
    }

    // --- Correction après verrouillage (EF-EVA-09) ---

    public CorrectionDto demander(UUID evaluationId, DemandeCorrectionDto dto) {
        EvaluationUniversitaire e = evaluationService.evaluation(evaluationId);
        evaluationService.modifiable(referentielNotes.accessible(e.getAnneeId(), e.getEcId()));
        Feuille f = lire(e);
        if (referentielNotes.controle(f.situation().cours(), e.getType().session()).getStatut() != StatutControle.VERROUILLE) {
            throw new RegleGestionException("Ces notes ne sont pas verrouillées : elles se modifient dans la feuille de saisie.");
        }
        Etudiant etudiant = f.visibles().stream().filter(x -> x.id().equals(dto.inscriptionId())).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Étudiant", dto.inscriptionId()));
        String erreur = erreur(e, dto.etat(), dto.valeur());
        if (erreur != null) {
            throw new RegleGestionException(erreur);
        }
        if (dto.etat() != EtatNote.NOTE && soutenanceRepository.notee(evaluationId, dto.inscriptionId()).isPresent()) {
            throw new RegleGestionException("Cet étudiant a soutenu son mémoire : indiquez une note.");
        }
        NoteUniversitaire actuelle = f.notes().get(dto.inscriptionId());
        if (identique(actuelle, dto.etat(), dto.valeur())) {
            throw new RegleGestionException("C'est déjà la note enregistrée.");
        }
        if (correctionRepository.findByEvaluationIdOrderByDemandeeLeDesc(evaluationId).stream()
                .anyMatch(c -> c.getInscriptionId().equals(dto.inscriptionId()) && c.getStatut() == StatutCorrection.DEMANDEE)) {
            throw new RegleGestionException("Une correction de cette note attend déjà une décision.");
        }
        CorrectionNote c = correctionRepository.saveAndFlush(CorrectionNote.builder().evaluationId(evaluationId).inscriptionId(dto.inscriptionId())
                .ancienEtat(actuelle == null ? null : actuelle.getEtat()).ancienneValeur(actuelle == null ? null : actuelle.getValeur())
                .nouvelEtat(dto.etat()).nouvelleValeur(dto.etat() == EtatNote.NOTE ? dto.valeur() : null).motif(dto.motif().trim())
                .statut(StatutCorrection.DEMANDEE).demandeeParId(contexte.utilisateurId()).demandeeLe(LocalDateTime.now()).build());
        contexte.tracer("DEMANDE_CORRECTION_NOTE", "CorrectionNote", c.getId(), decrire(actuelle),
                etudiant.eleve().getMatricule() + " " + decrire(dto.etat(), dto.valeur()) + " ; " + dto.motif().trim());
        alerte.prevenir(Role.RESPONSABLE_PEDAGOGIQUE, "Correction de note demandée", "En « " + f.situation().cours().ec().getIntitule() + " », pour "
                + etudiant.eleve().getPrenom() + " " + etudiant.eleve().getNom() + ".", "/universite/corrections");
        return presenter(List.of(c)).get(0);
    }

    /** Demandes en attente, puis les dernières décidées. */
    @Transactional(readOnly = true)
    public List<CorrectionDto> corrections() {
        List<CorrectionNote> toutes = contexte.perimetre().parInscription(correctionRepository.findByEtablissementIdOrderByDemandeeLeDesc(TenantContext.get()), CorrectionNote::getInscriptionId);
        List<CorrectionNote> liste = new ArrayList<>(toutes.stream().filter(c -> c.getStatut() == StatutCorrection.DEMANDEE).toList());
        liste.addAll(toutes.stream().filter(c -> c.getStatut() != StatutCorrection.DEMANDEE).limit(DECIDEES_AFFICHEES).toList());
        return presenter(liste);
    }

    public CorrectionDto decider(UUID id, DecisionCorrectionDto dto) {
        CorrectionNote c = correctionRepository.verrouiller(id).orElseThrow(() -> new ResourceNotFoundException("Demande de correction", id));
        securityService.verifierMemeEtablissement(c.getEtablissementId());
        if (c.getStatut() != StatutCorrection.DEMANDEE) {
            throw new RegleGestionException("Cette demande est déjà décidée.");
        }
        UUID utilisateurId = contexte.utilisateurId();
        if (utilisateurId == null || utilisateurId.equals(c.getDemandeeParId())) {
            throw new RegleGestionException("La personne qui demande une correction ne peut pas la décider elle-même.");
        }
        String motif = AdmissionService.vide(dto.motif());
        if (!dto.acceptee() && motif == null) {
            throw new RegleGestionException("Indiquez pourquoi la correction est refusée.");
        }
        EvaluationUniversitaire e = evaluationService.evaluation(c.getEvaluationId());
        anneeService.nonCloturee(e.getAnneeId());
        NoteUniversitaire note = noteRepository.findByEvaluationIdIn(List.of(e.getId())).stream().filter(n -> n.getInscriptionId().equals(c.getInscriptionId())).findFirst().orElse(null);
        if (dto.acceptee()) {
            Cours cours = referentielNotes.accessible(e.getAnneeId(), e.getEcId());
            effetsJury.exigerNotesLibres(e.getAnneeId(), cours.formation().getId(), cours.ue().getSemestre());
            if (!identique(note, c.getAncienEtat(), c.getAncienneValeur())) {
                throw new RegleGestionException("La note a changé depuis cette demande : refusez-la, puis faites-en une nouvelle.");
            }
            noteRepository.saveAndFlush(remplir(note == null ? NoteUniversitaire.builder().evaluationId(e.getId()).inscriptionId(c.getInscriptionId()).build() : note,
                    c.getNouvelEtat(), c.getNouvelleValeur()));
            // Le procès-verbal de soutenance porte toujours la note du cours.
            soutenanceRepository.notee(e.getId(), c.getInscriptionId()).ifPresent(s -> {
                s.setNote(c.getNouvelleValeur().multiply(BigDecimal.valueOf(20)).divide(e.getBareme(), 2, RoundingMode.HALF_UP));
                soutenanceRepository.save(s);
            });
        }
        c.setStatut(dto.acceptee() ? StatutCorrection.ACCEPTEE : StatutCorrection.REFUSEE);
        c.setDecideeParId(utilisateurId);
        c.setDecideeLe(LocalDateTime.now());
        c.setDecisionMotif(motif);
        correctionRepository.saveAndFlush(c);
        contexte.tracer(dto.acceptee() ? "CORRECTION_NOTE_ACCEPTEE" : "CORRECTION_NOTE_REFUSEE", "CorrectionNote", id, decrire(c.getAncienEtat(), c.getAncienneValeur()),
                decrire(c.getNouvelEtat(), c.getNouvelleValeur()) + (motif == null ? "" : " ; " + motif));
        CorrectionDto resultat = presenter(List.of(c)).get(0);
        Utilisateur demandeur = c.getDemandeeParId() == null ? null : utilisateurRepository.findById(c.getDemandeeParId()).orElse(null);
        if (demandeur != null) {
            alerte.creer(demandeur, TypeNotificationInterne.NOTE, dto.acceptee() ? "Correction acceptée" : "Correction refusée",
                    resultat.cours() + ", " + resultat.etudiant() + (motif == null ? "." : " : " + motif), "/ecole/evaluations/notes/" + e.getId());
        }
        return resultat;
    }

    private List<CorrectionDto> presenter(Collection<CorrectionNote> corrections) {
        Map<UUID, EvaluationUniversitaire> evaluations = evaluationRepository.findAllById(corrections.stream().map(CorrectionNote::getEvaluationId).distinct().toList()).stream()
                .collect(Collectors.toMap(EvaluationUniversitaire::getId, Function.identity()));
        Map<UUID, InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(corrections.stream().map(CorrectionNote::getInscriptionId).distinct().toList())
                .stream().collect(Collectors.toMap(InscriptionUniversitaire::getId, Function.identity()));
        Map<UUID, Eleve> eleves = referentielNotes.eleves(inscriptions.values());
        Utilisateur utilisateur = contexte.utilisateur();
        boolean decideur = contexte.peut(Droit.NOTES_VERROUILLER);
        return corrections.stream().map(c -> {
            EvaluationUniversitaire e = evaluations.get(c.getEvaluationId());
            Eleve eleve = eleves.get(inscriptions.get(c.getInscriptionId()).getEleveId());
            return new CorrectionDto(c.getId(), e.getId(), e.getIntitule(), ecRepository.findById(e.getEcId()).orElseThrow().getIntitule(), eleve.getMatricule(),
                    eleve.getPrenom() + " " + eleve.getNom(), e.getBareme(), c.getAncienEtat(), c.getAncienneValeur(), c.getNouvelEtat(), c.getNouvelleValeur(), c.getMotif(),
                    c.getStatut(), contexte.nomComplet(c.getDemandeeParId()), c.getDemandeeLe(), contexte.nomComplet(c.getDecideeParId()), c.getDecideeLe(),
                    c.getDecisionMotif(), decideur && c.getStatut() == StatutCorrection.DEMANDEE && !utilisateur.getId().equals(c.getDemandeeParId()));
        }).toList();
    }
}
