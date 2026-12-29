package com.gestionscolaire.notes;

import com.gestionscolaire.dto.SansInternetDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutNote;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Feuilles de notes entières : l'appareil les garde pour saisir sans réseau (NOT-01). Une note que quelqu'un d'autre a changée entre-temps
 * n'est jamais écrasée sans que la personne ait vu les deux (règle 28).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class FeuillesNotesService {

    private final EvaluationRepository evaluationRepository;
    private final NoteRepository noteRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EnseignantRepository enseignantRepository;
    private final EtablissementRepository etablissementRepository;
    private final SecurityService securityService;
    private final AuteurCourant auteur;

    /** Un enseignant a toutes ses évaluations de l'année ; les autres choisissent une classe. */
    @Transactional(readOnly = true)
    public FeuillesDto lire(UUID classeId) {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).map(Etablissement::getAnneeScolaireActive).orElse(null);
        if (annee == null) {
            throw new RegleGestionException("Aucune année scolaire n'est ouverte.");
        }
        Enseignant moi = enseignantRepository.findByUtilisateurId(auteur.id()).orElse(null);
        if (moi == null && securityService.limiteASesCours()) {
            throw new RegleGestionException("Aucun profil enseignant n'est lié à votre compte.");
        }
        if (moi == null && classeId == null) {
            throw new RegleGestionException("Choisissez une classe.");
        }
        List<Evaluation> evaluations = (moi != null && (classeId == null || securityService.limiteASesCours()) ? evaluationRepository.deLEnseignant(moi.getId(), annee.getId())
                : evaluationRepository.deLaClasse(classeId, annee.getId(), TenantContext.get())).stream().filter(e -> classeId == null || e.getClasse().getId().equals(classeId)).toList();
        return new FeuillesDto(classes(evaluations.stream().map(e -> e.getClasse().getId()).collect(Collectors.toSet())), presenter(evaluations));
    }

    private List<ClasseFeuilleDto> classes(Set<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Classe, List<EleveFeuilleDto>> classes = new LinkedHashMap<>();
        inscriptionRepository.pourLesNotes(ids).forEach(i -> classes.computeIfAbsent(i.getClasse(), c -> new ArrayList<>())
                .add(new EleveFeuilleDto(i.getEleve().getId(), i.getEleve().getMatricule(), i.getEleve().getNom(), i.getEleve().getPrenom())));
        return classes.entrySet().stream().map(e -> new ClasseFeuilleDto(e.getKey().getId(), e.getKey().getNom(), e.getValue())).sorted(Comparator.comparing(ClasseFeuilleDto::nom)).toList();
    }

    private List<FeuilleDto> presenter(List<Evaluation> evaluations) {
        Map<UUID, Map<UUID, CelluleDto>> notes = new HashMap<>();
        if (!evaluations.isEmpty()) {
            noteRepository.valeurs(evaluations.stream().map(Evaluation::getId).toList())
                    .forEach(n -> notes.computeIfAbsent((UUID) n[0], x -> new HashMap<>()).put((UUID) n[1], new CelluleDto((StatutNote) n[2], (BigDecimal) n[3])));
        }
        return evaluations.stream().map(e -> new FeuilleDto(e.getId(), e.getClasse().getId(), e.getMatiere().getId(), e.getMatiere().getLibelle(), e.getPeriode().getId(), e.getPeriode().getLibelle(),
                e.getTypeEvaluation().name(), e.getDate(), e.getLibelle(), e.getBareme(), e.getCoefficient(), limite(e), ouverte(e), notes.getOrDefault(e.getId(), Map.of()))).toList();
    }

    private static LocalDate limite(Evaluation e) {
        return e.getDateLimiteDerogation() != null ? e.getDateLimiteDerogation() : e.getPeriode().getDateLimiteSaisieNotes();
    }

    private static boolean ouverte(Evaluation e) {
        return limite(e) == null || !LocalDate.now().isAfter(limite(e));
    }

    /** Les notes sans désaccord sont enregistrées ; les autres reviennent, avec ce qui se trouve déjà dans l'école. */
    public FeuilleEnregistreeDto enregistrer(UUID evaluationId, FeuilleSaisieDto dto) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId).orElseThrow(() -> new ResourceNotFoundException("Évaluation", evaluationId));
        securityService.verifierMemeEtablissement(evaluation.getEtablissementId());
        securityService.verifierEnseignantAffecte(evaluation.getEnseignant().getId(), evaluation.getClasse().getId(), evaluation.getMatiere().getId());
        if (!ouverte(evaluation)) {
            throw new RegleGestionException("La date limite de saisie des notes est dépassée. La direction peut accorder un délai pour cette évaluation.");
        }
        evaluationRepository.verrouiller(evaluationId);
        Map<UUID, Note> actuelles = noteRepository.findByEvaluationId(evaluationId).stream().collect(Collectors.toMap(n -> n.getEleve().getId(), n -> n));
        Map<UUID, Eleve> eleves = inscriptionRepository.findByClasseIdAndEtablissementId(evaluation.getClasse().getId(), TenantContext.get()).stream().map(Inscription::getEleve)
                .collect(Collectors.toMap(Eleve::getId, e -> e, (a, b) -> a));
        Utilisateur moi = auteur.utilisateur();
        List<ConflitNoteDto> conflits = new ArrayList<>();
        for (NoteSaisieDto saisie : dto.notes()) {
            Note actuelle = actuelles.get(saisie.eleveId());
            CelluleDto presente = cellule(actuelle), voulue = saisie.note();
            if (egales(presente, voulue)) {
                continue;
            }
            String motif = !eleves.containsKey(saisie.eleveId()) ? "Cet élève n'est plus dans la classe."
                    : voulue != null && voulue.valeur() != null && voulue.valeur().compareTo(evaluation.getBareme()) > 0 ? "Cette évaluation est notée sur " + evaluation.getBareme().stripTrailingZeros().toPlainString() + "." : null;
            if (motif != null || !dto.remplacer() && !egales(presente, saisie.avant())) {
                conflits.add(new ConflitNoteDto(saisie.eleveId(), presente, actuelle == null ? null : actuelle.getSaisiPar().getPrenom() + " " + actuelle.getSaisiPar().getNom(),
                        actuelle == null ? null : actuelle.getDateSaisie(), motif));
                continue;
            }
            ecrire(evaluation, eleves.get(saisie.eleveId()), actuelle, voulue, moi);
        }
        noteRepository.flush();
        return new FeuilleEnregistreeDto(presenter(List.of(evaluation)).get(0), conflits);
    }

    private void ecrire(Evaluation evaluation, Eleve eleve, Note actuelle, CelluleDto voulue, Utilisateur moi) {
        String avant = ecrite(cellule(actuelle));
        if (voulue == null) {
            noteRepository.delete(actuelle);
            auteur.tracer("SUPPRESSION_NOTE", "Note", actuelle.getId(), avant, null);
            return;
        }
        Note note = actuelle != null ? actuelle : Note.builder().evaluation(evaluation).eleve(eleve).build();
        note.setStatut(voulue.statut());
        note.setValeur(voulue.valeur());
        note.setSaisiPar(moi);
        note.setDateSaisie(LocalDateTime.now());
        auteur.tracer(actuelle == null ? "SAISIE_NOTE" : "MODIFICATION_NOTE", "Note", noteRepository.save(note).getId(), avant, ecrite(voulue));
    }

    private static CelluleDto cellule(Note n) {
        return n == null ? null : new CelluleDto(n.getStatut(), n.getValeur());
    }

    private static String ecrite(CelluleDto c) {
        return c == null ? null : c.statut() == StatutNote.NOTE ? c.valeur().toString() : c.statut().name();
    }

    private static boolean egales(CelluleDto a, CelluleDto b) {
        return a == null || b == null ? a == b : a.statut() == b.statut() && (a.valeur() == null || a.valeur().compareTo(b.valeur()) == 0);
    }
}
