package com.gestionscolaire.service;

import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.TypeDecision;
import com.gestionscolaire.repository.DecisionFinAnneeRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.Set;

/**
 * Étape 6 (S2) : un établissement de destination n'est proposé que s'il accueille le cycle de
 * l'élève, c'est-à-dire celui de son niveau actuel ou celui du niveau validé pour l'année suivante
 * (une élève de 9e admise en 10e peut partir vers un lycée).
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CompatibiliteTransfert {

    private final InscriptionRepository inscriptionRepository;
    private final DecisionFinAnneeRepository decisionFinAnneeRepository;

    /** Cycles que l'élève peut suivre dans l'établissement d'accueil ; vide si aucun n'est connu. */
    public Set<Cycle> cyclesCibles(Eleve eleve) {
        Set<Cycle> cycles = EnumSet.noneOf(Cycle.class);
        inscriptionRepository.findByEleveIdOrderByAnneeScolaireIdDesc(eleve.getId()).stream()
                .filter(i -> i.getAnneeScolaire() != null && i.getAnneeScolaire().getDateDebut() != null)
                .max(Comparator.comparing((Inscription i) -> i.getAnneeScolaire().getDateDebut()))
                .map(i -> i.getClasse().getNiveau())
                .map(Niveau::getCycle)
                .ifPresent(cycles::add);
        // Dernière décision validée : le niveau de l'année suivante (ex. 10e après le DEF).
        decisionFinAnneeRepository.findTopByEleveIdAndStatutOrderByDateValidationDesc(eleve.getId(), StatutDecision.VALIDEE)
                .filter(d -> d.getTypeDecision() == TypeDecision.PASSAGE || d.getTypeDecision() == TypeDecision.REDOUBLEMENT)
                .map(DecisionFinAnnee::getNiveauValide)
                .map(Niveau::getCycle)
                .ifPresent(cycles::add);
        return cycles;
    }

    /** Vrai si la destination accueille au moins un des cycles de l'élève (ou si aucun n'est connu). */
    public boolean accepte(Etablissement destination, Eleve eleve) {
        Set<Cycle> cycles = cyclesCibles(eleve);
        if (cycles.isEmpty() || destination.getProfil() == null) {
            return true;
        }
        return cycles.stream().anyMatch(destination.getProfil()::autorise);
    }
}
