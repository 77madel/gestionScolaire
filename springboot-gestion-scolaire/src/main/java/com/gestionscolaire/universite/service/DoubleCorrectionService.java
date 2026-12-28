package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.DoubleCorrection;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.model.EvaluationUniversitaire;
import com.gestionscolaire.universite.model.NoteUniversitaire;
import com.gestionscolaire.universite.model.SecondeNote;
import com.gestionscolaire.universite.repository.DoubleCorrectionRepository;
import com.gestionscolaire.universite.repository.EvaluationUniversitaireRepository;
import com.gestionscolaire.universite.repository.SecondeNoteRepository;
import com.gestionscolaire.universite.service.NoteUniversitaireService.Feuille;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.service.ReferentielNotes.Etudiant;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.CopieDoubleDto;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.CopieSecondeDto;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.DoubleCorrectionDto;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.NoteCopieDto;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.SecondeEpreuveDto;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.SecondeFeuilleDto;
import com.gestionscolaire.universite.web.EvaluationDtos.NoteSaisieDto;
import com.gestionscolaire.universite.web.EvaluationDtos.RefusNoteDto;
import com.gestionscolaire.universite.web.PlanningDtos.EnseignantPlanningDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Double correction et harmonisation (EF-EVA-10). Le second correcteur note sans voir la première note, et le premier ne
 * voit la seconde qu'une fois la sienne écrite. La note retenue remplace ensuite la première dans la feuille du cours.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class DoubleCorrectionService {

    private final DoubleCorrectionRepository doubleRepository;
    private final SecondeNoteRepository secondeRepository;
    private final EvaluationUniversitaireRepository evaluationRepository;
    private final EnseignantRepository enseignantRepository;
    private final EvaluationUniversitaireService evaluationService;
    private final NoteUniversitaireService notes;
    private final ReferentielNotes referentielNotes;
    private final ReferentielPlanning referentiel;
    private final AnneeUniversitaireService anneeService;
    private final ReglesNotes regles;
    private final AlertePresence alerte;
    private final ContexteUniversite contexte;

    // --- Côté cours : choisir le second correcteur, comparer, harmoniser ---

    @Transactional(readOnly = true)
    public DoubleCorrectionDto lire(UUID evaluationId) {
        return presenter(notes.lire(evaluationService.evaluation(evaluationId)));
    }

    public DoubleCorrectionDto confier(UUID evaluationId, UUID correcteurId) {
        if (referentielNotes.estEnseignant()) {
            throw new AccessDeniedException("Le personnel choisit le second correcteur.");
        }
        EvaluationUniversitaire e = evaluationService.evaluation(evaluationId);
        Cours cours = evaluationService.modifiable(referentielNotes.accessible(e.getAnneeId(), e.getEcId()));
        evaluationService.exigerSaisie(cours, e.getType().session());
        DoubleCorrection actuelle = doubleRepository.findById(evaluationId).orElse(null);
        if (Objects.equals(correcteurId, actuelle == null ? null : actuelle.getCorrecteurId())) {
            return lire(evaluationId);
        }
        if (secondeRepository.existsByEvaluationId(evaluationId)) {
            throw new RegleGestionException("Le second correcteur a déjà saisi des notes : il doit d'abord vider ses cases.");
        }
        String avant = actuelle == null ? null : nom(actuelle.getCorrecteurId());
        if (correcteurId == null) {
            doubleRepository.delete(actuelle);
            doubleRepository.flush();
            contexte.tracer("DOUBLE_CORRECTION", "Evaluation", evaluationId, avant, "arrêtée");
            return lire(evaluationId);
        }
        Enseignant correcteur = referentiel.enseignantActif(correcteurId);
        List<Enseignant> enseignants = referentielNotes.enseignants(cours);
        if (enseignants.size() == 1 && enseignants.get(0).getId().equals(correcteurId)) {
            throw new RegleGestionException("Cet enseignant corrige déjà ces copies : choisissez une autre personne.");
        }
        if (actuelle == null) {
            actuelle = DoubleCorrection.builder().evaluationId(evaluationId).build();
        }
        actuelle.setCorrecteurId(correcteurId);
        doubleRepository.saveAndFlush(actuelle);
        contexte.tracer("DOUBLE_CORRECTION", "Evaluation", evaluationId, avant, ReferentielPlanning.nom(correcteur));
        if (correcteur.getUtilisateur() != null) {
            alerte.creer(correcteur.getUtilisateur(), TypeNotificationInterne.NOTE, "Copies à corriger", "Vous êtes second correcteur de « " + e.getIntitule() + " », en « "
                    + cours.ec().getIntitule() + " ».", "/ecole/evaluations/seconde-correction/" + evaluationId);
        }
        return lire(evaluationId);
    }

    /** Retient une note pour chaque copie donnée. Tout passe, ou rien. */
    public DoubleCorrectionDto harmoniser(UUID evaluationId, List<NoteCopieDto> retenues) {
        EvaluationUniversitaire e = evaluationService.evaluation(evaluationId);
        Cours cours = evaluationService.modifiable(referentielNotes.accessible(e.getAnneeId(), e.getEcId()));
        evaluationService.exigerSaisie(cours, e.getType().session());
        if (!peutHarmoniser()) {
            throw new AccessDeniedException("L'enseignant du cours ou le responsable harmonise les notes.");
        }
        Feuille f = notes.lire(e);
        Map<UUID, Etudiant> visibles = f.visibles().stream().collect(Collectors.toMap(x -> f.reference(x.id()), Function.identity()));
        Map<UUID, SecondeNote> secondes = secondes(evaluationId);
        List<NoteSaisieDto> saisies = new ArrayList<>();
        for (NoteCopieDto r : retenues) {
            Etudiant etudiant = visibles.get(r.reference());
            NoteUniversitaire premiere = etudiant == null ? null : f.notes().get(etudiant.id());
            SecondeNote seconde = etudiant == null ? null : secondes.get(etudiant.id());
            if (seconde == null || premiere == null || premiere.getEtat() != EtatNote.NOTE || r.valeur() == null) {
                throw new RegleGestionException("Une copie s'harmonise quand ses deux notes sont saisies. Rechargez la page.");
            }
            if (!seconde.estHarmonisee(premiere)) {
                seconde.setPremiere(premiere.getValeur());
            }
            seconde.setFinale(r.valeur());
            seconde.setHarmoniseeParId(contexte.utilisateurId());
            seconde.setHarmoniseeLe(LocalDateTime.now());
            saisies.add(new NoteSaisieDto(r.reference(), EtatNote.NOTE, r.valeur(), premiere.getVersion()));
        }
        List<RefusNoteDto> refus = notes.ecrire(f, saisies);
        if (!refus.isEmpty()) {
            throw new RegleGestionException(f.nommer(visibles.get(refus.get(0).inscriptionId())) + " : " + refus.get(0).message());
        }
        secondeRepository.saveAllAndFlush(secondes.values());
        contexte.tracer("HARMONISATION_NOTES", "Evaluation", evaluationId, null, saisies.size() + " note(s) retenue(s) après double correction");
        return lire(evaluationId);
    }

    private boolean peutHarmoniser() {
        return evaluationService.peutSaisir() || contexte.peut(Droit.NOTES_VERROUILLER);
    }

    private DoubleCorrectionDto presenter(Feuille f) {
        EvaluationUniversitaire e = f.evaluation();
        Cours cours = f.situation().cours();
        DoubleCorrection d = doubleRepository.findById(e.getId()).orElse(null);
        boolean ouverte = !anneeService.estCloturee(cours.annee().getId()) && referentielNotes.saisieOuverte(cours, e.getType().session());
        List<EnseignantPlanningDto> enseignants = !ouverte || referentielNotes.estEnseignant() || !contexte.peut(Droit.NOTES_SAISIR) ? List.of()
                : enseignantRepository.findByEtablissementId(TenantContext.get()).stream().filter(x -> x.getStatut() == StatutCompte.ACTIF)
                .sorted(Comparator.comparing(ReferentielPlanning::nom)).map(x -> new EnseignantPlanningDto(x.getId(), ReferentielPlanning.nom(x), x.getMatriculeEnseignant())).toList();
        BigDecimal ecartMax = regles.reglage().getEcartCorrecteurs();
        Map<UUID, SecondeNote> secondes = d == null ? Map.of() : secondes(e.getId());
        List<CopieDoubleDto> copies = d == null ? List.of() : f.visibles().stream()
                .map(x -> copie(f, x, f.notes().get(x.id()), secondes.get(x.id()), ecartMax)).toList();
        return new DoubleCorrectionDto(e.getId(), e.getAnneeId(), e.getEcId(), cours.ec().getIntitule(), e.getIntitule(), e.getDate(), e.getBareme(), f.anonyme(),
                d == null ? null : d.getCorrecteurId(), d == null ? null : nom(d.getCorrecteurId()), enseignants, ecartMax, ouverte && peutHarmoniser(), copies);
    }

    private static CopieDoubleDto copie(Feuille f, Etudiant x, NoteUniversitaire note, SecondeNote seconde, BigDecimal ecartMax) {
        UUID reference = f.reference(x.id());
        String nom = nommer(f, x);
        if (note != null && note.getEtat() != EtatNote.NOTE) {
            return new CopieDoubleDto(reference, nom, note.getEtat(), null, null, null, false, null, null, null);
        }
        if (note == null || seconde == null) {
            return new CopieDoubleDto(reference, nom, null, null, null, null, false, null, null,
                    note == null && seconde == null ? "Les deux notes manquent" : note == null ? "La première note manque" : "La seconde note manque");
        }
        boolean harmonisee = seconde.estHarmonisee(note);
        BigDecimal premiere = harmonisee ? seconde.getPremiere() : note.getValeur();
        BigDecimal ecart = premiere.subtract(seconde.getValeur()).abs();
        boolean fort = ecart.multiply(BigDecimal.valueOf(20)).compareTo(ecartMax.multiply(f.evaluation().getBareme())) > 0;
        return new CopieDoubleDto(reference, nom, EtatNote.NOTE, premiere, seconde.getValeur(), ecart, fort,
                premiere.add(seconde.getValeur()).divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP), harmonisee ? seconde.getFinale() : null, null);
    }

    // --- Côté second correcteur ---

    @Transactional(readOnly = true)
    public List<SecondeEpreuveDto> miennes() {
        UUID enseignantId = referentielNotes.enseignantConnecte();
        if (enseignantId == null) {
            return List.of();
        }
        List<UUID> ids = doubleRepository.findByCorrecteurId(enseignantId).stream().map(DoubleCorrection::getEvaluationId).toList();
        return evaluationRepository.findAllById(ids).stream().filter(e -> !anneeService.estCloturee(e.getAnneeId()))
                .sorted(Comparator.comparing(EvaluationUniversitaire::getDate).reversed())
                .map(e -> resumer(feuilleSeconde(e), secondes(e.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public SecondeFeuilleDto feuille(UUID evaluationId) {
        return presenterSeconde(feuilleSeconde(confiee(evaluationId)));
    }

    /** Enregistre toutes les notes données, ou aucune. */
    public SecondeFeuilleDto noter(UUID evaluationId, List<NoteCopieDto> saisies) {
        EvaluationUniversitaire e = confiee(evaluationId);
        evaluationService.modifiable(referentielNotes.cours(anneeService.annee(e.getAnneeId()), referentiel.ec(e.getEcId())));
        Feuille f = feuilleSeconde(e);
        String raison = raison(f);
        if (raison != null) {
            throw new RegleGestionException(raison);
        }
        Map<UUID, Etudiant> copies = f.visibles().stream().collect(Collectors.toMap(x -> f.reference(x.id()), Function.identity()));
        Map<UUID, SecondeNote> secondes = new HashMap<>(secondes(evaluationId));
        List<String> avant = new ArrayList<>();
        List<String> apres = new ArrayList<>();
        for (NoteCopieDto n : saisies) {
            Etudiant x = copies.get(n.reference());
            if (x == null) {
                throw new RegleGestionException("Une copie n'est plus dans la liste. Rechargez la page.");
            }
            SecondeNote actuelle = secondes.get(x.id());
            if (actuelle == null ? n.valeur() == null : n.valeur() != null && n.valeur().compareTo(actuelle.getValeur()) == 0) {
                continue;
            }
            if (actuelle != null && actuelle.estHarmonisee(f.notes().get(x.id()))) {
                throw new RegleGestionException(f.nommer(x) + " : cette copie est déjà harmonisée.");
            }
            String erreur = n.valeur() == null ? null : NoteUniversitaireService.erreur(e, EtatNote.NOTE, n.valeur());
            if (erreur != null) {
                throw new RegleGestionException(f.nommer(x) + " : " + erreur);
            }
            if (actuelle != null) {
                avant.add(f.nommer(x) + " " + texte(actuelle.getValeur()));
                apres.add(f.nommer(x) + " " + (n.valeur() == null ? "vide" : texte(n.valeur())));
                secondes.remove(x.id());
                secondeRepository.delete(actuelle);
                secondeRepository.flush();
            }
            if (n.valeur() != null) {
                secondes.put(x.id(), secondeRepository.save(SecondeNote.builder().evaluationId(evaluationId).inscriptionId(x.id()).valeur(n.valeur())
                        .saisieParId(contexte.utilisateurId()).saisieLe(LocalDateTime.now()).build()));
            }
        }
        secondeRepository.flush();
        if (!avant.isEmpty()) {
            contexte.tracer("MODIFICATION_SECONDE_NOTE", "Evaluation", evaluationId, String.join(" ; ", avant), String.join(" ; ", apres));
        }
        return presenterSeconde(f);
    }

    private EvaluationUniversitaire confiee(UUID evaluationId) {
        EvaluationUniversitaire e = evaluationService.evaluation(evaluationId);
        UUID enseignantId = referentielNotes.enseignantConnecte();
        doubleRepository.findById(evaluationId).filter(d -> d.getCorrecteurId().equals(enseignantId))
                .orElseThrow(() -> new ResourceNotFoundException("Épreuve", evaluationId));
        return e;
    }

    private Feuille feuilleSeconde(EvaluationUniversitaire e) {
        return notes.lireEntiere(e, referentielNotes.cours(anneeService.annee(e.getAnneeId()), referentiel.ec(e.getEcId())));
    }

    private String raison(Feuille f) {
        if (anneeService.estCloturee(f.evaluation().getAnneeId()) || !referentielNotes.saisieOuverte(f.situation().cours(), f.evaluation().getType().session())) {
            return "Les notes de ce cours sont transmises : elles ne changent plus.";
        }
        return EvaluationUniversitaireService.passee(f.evaluation()) ? null
                : "L'épreuve a lieu le " + f.evaluation().getDate().format(ControlePlanning.DATE) + " : les notes se saisissent ensuite.";
    }

    private SecondeFeuilleDto presenterSeconde(Feuille f) {
        Map<UUID, SecondeNote> secondes = secondes(f.evaluation().getId());
        return new SecondeFeuilleDto(resumer(f, secondes), raison(f), f.visibles().stream().map(x -> {
            SecondeNote n = secondes.get(x.id());
            return new CopieSecondeDto(f.reference(x.id()), nommer(f, x), n == null ? null : n.getValeur(), n != null && n.estHarmonisee(f.notes().get(x.id())));
        }).toList());
    }

    private static SecondeEpreuveDto resumer(Feuille f, Map<UUID, SecondeNote> secondes) {
        EvaluationUniversitaire e = f.evaluation();
        Cours cours = f.situation().cours();
        return new SecondeEpreuveDto(e.getId(), cours.ec().getIntitule(), e.getIntitule(), cours.annee().getLibelle(), e.getDate(), e.getBareme(),
                (int) f.visibles().stream().filter(x -> secondes.containsKey(x.id())).count(), f.visibles().size());
    }

    // --- Outils ---

    private Map<UUID, SecondeNote> secondes(UUID evaluationId) {
        return secondeRepository.findByEvaluationId(evaluationId).stream().collect(Collectors.toMap(SecondeNote::getInscriptionId, Function.identity()));
    }

    private String nom(UUID enseignantId) {
        return enseignantRepository.findById(enseignantId).map(ReferentielPlanning::nom).orElse("");
    }

    private static String nommer(Feuille f, Etudiant x) {
        return f.anonyme() ? "Copie " + f.nommer(x) : x.eleve().getNom() + " " + x.eleve().getPrenom() + " (" + f.nommer(x) + ")";
    }

    private static String texte(BigDecimal valeur) {
        return valeur.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
