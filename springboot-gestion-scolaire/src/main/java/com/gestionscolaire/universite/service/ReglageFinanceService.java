package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.ReglageFinance;
import com.gestionscolaire.universite.model.Tarif;
import com.gestionscolaire.universite.model.Tranche;
import com.gestionscolaire.universite.repository.ReglageFinanceRepository;
import com.gestionscolaire.universite.repository.TrancheRepository;
import com.gestionscolaire.universite.web.FinanceDtos.ReglageFinanceDto;
import com.gestionscolaire.universite.web.FinanceDtos.TrancheDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Statuts, caisse, relances, comptes comptables et échéancier de l'année, choisis par chaque université. */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglageFinanceService {

    private final ReglageFinanceRepository reglageRepository;
    private final TrancheRepository trancheRepository;
    private final AnneeUniversitaireService anneeService;
    private final ContexteUniversite contexte;

    ReglageFinance reglage() {
        UUID id = TenantContext.get();
        return reglageRepository.findById(id).orElseGet(() -> ReglageFinance.builder().etablissementId(id).build());
    }

    @Transactional(readOnly = true)
    public ReglageFinanceDto lire() {
        ReglageFinance r = reglage();
        return new ReglageFinanceDto(r.listeStatuts(), r.isCaisseExigee(), r.isRelanceAuto(), r.getRelanceDelai(), r.getRelanceFrequence(), r.getRelanceObjet(),
                r.getRelanceTexte(), r.getJournal(), r.getCompteEtudiants(), r.getCompteEspeces(), r.getCompteMobileMoney(), r.getCompteVirement(), r.getCompteCheque());
    }

    public ReglageFinanceDto regler(ReglageFinanceDto dto) {
        // « Normal » reste toujours : c'est le statut de départ de chaque inscription.
        List<String> statuts = Stream.concat(Stream.of(Tarif.NORMAL), dto.statuts().stream().map(s -> s.replaceAll("\\s+", " ").trim()))
                .collect(Collectors.toMap(String::toLowerCase, s -> s, (a, b) -> a, LinkedHashMap::new)).values().stream().toList();
        MessageRelance.verifier(dto.relanceObjet());
        MessageRelance.verifier(dto.relanceTexte());
        ReglageFinance r = reglage();
        r.setStatuts(String.join("\n", statuts));
        r.setCaisseExigee(dto.caisseExigee());
        r.setRelanceAuto(dto.relanceAuto());
        r.setRelanceDelai(dto.relanceDelai());
        r.setRelanceFrequence(dto.relanceFrequence());
        r.setRelanceObjet(dto.relanceObjet().trim());
        r.setRelanceTexte(dto.relanceTexte().trim());
        r.setJournal(dto.journal().trim());
        r.setCompteEtudiants(dto.compteEtudiants().trim());
        r.setCompteEspeces(dto.compteEspeces().trim());
        r.setCompteMobileMoney(dto.compteMobileMoney().trim());
        r.setCompteVirement(dto.compteVirement().trim());
        r.setCompteCheque(dto.compteCheque().trim());
        reglageRepository.saveAndFlush(r);
        contexte.tracer("REGLAGE_FINANCES", "ReglageFinance", r.getEtablissementId(), null, "statuts : " + String.join(", ", statuts) + " ; caisse "
                + (r.isCaisseExigee() ? "exigée" : "facultative") + " ; relances " + (r.isRelanceAuto() ? "automatiques" : "à la main"));
        return lire();
    }

    @Transactional(readOnly = true)
    public List<TrancheDto> tranches(UUID anneeId) {
        anneeService.annee(anneeId);
        return trancheRepository.findByAnneeIdInOrderByEcheance(List.of(anneeId)).stream().map(t -> new TrancheDto(t.getEcheance(), t.getPart())).toList();
    }

    /** Une liste vide retire l'échéancier : tout est alors dû à la fin de l'année. */
    public List<TrancheDto> reglerTranches(UUID anneeId, List<TrancheDto> tranches) {
        AnneeScolaire annee = anneeService.nonCloturee(anneeId);
        if (!tranches.isEmpty() && tranches.stream().mapToInt(TrancheDto::part).sum() != 100) {
            throw new RegleGestionException("La somme des parts doit faire 100 %.");
        }
        verifierDates(tranches.stream().map(TrancheDto::echeance).toList(), annee);
        trancheRepository.deleteAll(trancheRepository.findByAnneeIdInOrderByEcheance(List.of(anneeId)));
        trancheRepository.flush();
        trancheRepository.saveAllAndFlush(tranches.stream().map(t -> Tranche.builder().anneeId(anneeId).echeance(t.echeance()).part(t.part()).build()).toList());
        contexte.tracer("ECHEANCIER_ANNEE", "AnneeScolaire", anneeId, null, annee.getLibelle() + " : " + tranches.stream().sorted(Comparator.comparing(TrancheDto::echeance))
                .map(t -> t.part() + " % le " + t.echeance()).collect(Collectors.joining(", ")));
        return tranches(anneeId);
    }

    static void verifierDates(List<LocalDate> dates, AnneeScolaire annee) {
        if (dates.stream().distinct().count() != dates.size()) {
            throw new RegleGestionException("Deux échéances ont la même date.");
        }
        if (dates.stream().anyMatch(d -> d.isBefore(annee.getDateDebut()) || d.isAfter(annee.getDateFin()))) {
            throw new RegleGestionException("Les échéances se placent dans l'année académique, du " + annee.getDateDebut().format(ControlePlanning.DATE) + " au "
                    + annee.getDateFin().format(ControlePlanning.DATE) + ".");
        }
    }
}
