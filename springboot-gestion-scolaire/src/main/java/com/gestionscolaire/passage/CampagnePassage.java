package com.gestionscolaire.passage;

import com.gestionscolaire.acces.DetenteursDroit;
import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.dto.PassageDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeDecision;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.DecisionFinAnneeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

/**
 * Fin du dernier trimestre : les propositions de passage se font seules la nuit, et le conseil est prévenu (automatisme 15). Chaque élève a
 * sa transaction : un dossier qui bloque n'arrête pas les autres.
 */
@Service
@RequiredArgsConstructor
public class CampagnePassage {

    private final EtablissementRepository etablissementRepository;
    private final InscriptionRepository inscriptionRepository;
    private final BulletinRepository bulletinRepository;
    private final DecisionFinAnneeRepository repository;
    private final VoeuOrientationRepository voeuRepository;
    private final DecisionFinAnneeService decisions;
    private final DetenteursDroit personnel;

    public void proposer() {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).map(Etablissement::getAnneeScolaireActive).orElse(null);
        Periode derniere = annee == null ? null : decisions.periodeFinale(annee.getId()).orElse(null);
        if (derniere == null || LocalDate.now().isBefore(derniere.getDateFin())) {
            return;
        }
        List<Inscription> eleves = inscriptionRepository.findComptes(annee.getId(), TenantContext.get()).stream().filter(i -> i.getEleve().getStatutScolarite() != StatutScolarite.SORTI).toList();
        if (eleves.isEmpty()) {
            return;
        }
        Map<UUID, StatutDecision> deja = new HashMap<>();
        repository.deLAnnee(annee.getId(), TenantContext.get()).forEach(d -> deja.merge(d.getEleve().getId(), d.getStatut(), (a, b) -> b == StatutDecision.VALIDEE ? b : a));
        Set<UUID> brouillons = new HashSet<>();
        bulletinRepository.dernieresVersions(eleves.stream().map(i -> i.getEleve().getId()).toList(), derniere.getId()).stream().filter(b -> b.getStatut() == StatutBulletin.BROUILLON).forEach(b -> brouillons.add(b.getEleve().getId()));
        int nouvelles = 0;
        for (Inscription i : eleves) {
            UUID eleve = i.getEleve().getId();
            if (deja.get(eleve) == StatutDecision.VALIDEE || brouillons.contains(eleve)) {
                continue;
            }
            try {
                decisions.proposer(i.getEleve(), annee.getId());
                nouvelles += deja.containsKey(eleve) ? 0 : 1;
            } catch (RegleGestionException e) {
                // Pas encore de notes ou de résultat d'examen : une prochaine nuit.
            }
        }
        if (nouvelles > 0) {
            personnel.prevenir(DroitEcole.PASSAGE, "Décisions de fin d'année à valider", nouvelles + " nouvelle(s) proposition(s) attendent le conseil.", "/ecole/decisions-fin-annee");
        }
    }

    /** Une décision par transaction : celles qui bloquent sont rendues avec leur raison. */
    public BilanDto valider(LotDecisionsDto dto, UUID validateur) {
        int faits = 0;
        List<RefusDto> refus = new ArrayList<>();
        // En lot, chacun va dans la première filière qu'il demande et que le conseil approuve.
        Map<UUID, UUID> favorables = new HashMap<>();
        voeuRepository.favorables(TenantContext.get(), new LinkedHashSet<>(dto.decisions())).forEach(l -> favorables.putIfAbsent((UUID) l[0], (UUID) l[1]));
        for (DecisionFinAnnee d : repository.findByIdInAndEtablissementId(new LinkedHashSet<>(dto.decisions()), TenantContext.get())) {
            if (dto.type() != null && dto.type() != d.getTypeDecision()) {
                refus.add(new RefusDto(nom(d.getEleve()), "La proposition est différente : décidez de ce cas à part."));
                continue;
            }
            try {
                decisions.valider(d.getId(), validateur, new ChoixConseilDto(null, dto.type(), d.getTypeDecision() == TypeDecision.PASSAGE ? favorables.get(d.getEleve().getId()) : null, null, null, dto.demandeFamille()));
                faits++;
            } catch (RegleGestionException e) {
                refus.add(new RefusDto(nom(d.getEleve()), e.getMessage()));
            }
        }
        return new BilanDto(faits, refus);
    }

    static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }
}
