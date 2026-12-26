package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.EcheancePersonnelle;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Remise;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutRemise;
import com.gestionscolaire.universite.model.Tranche;
import com.gestionscolaire.universite.model.Versement;
import com.gestionscolaire.universite.repository.EcheancePersonnelleRepository;
import com.gestionscolaire.universite.repository.RemiseRepository;
import com.gestionscolaire.universite.repository.TrancheRepository;
import com.gestionscolaire.universite.repository.VersementRepository;
import com.gestionscolaire.universite.web.FinanceDtos.CompteDto;
import com.gestionscolaire.universite.web.FinanceDtos.EcheanceDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Ce qu'un étudiant doit et a payé, toujours calculé à partir des opérations (EF-FIN-02, EF-FIN-07, RG-FIN-05). */
@Component
@RequiredArgsConstructor
class CompteEtudiant {

    private final VersementRepository versementRepository;
    private final RemiseRepository remiseRepository;
    private final TrancheRepository trancheRepository;
    private final EcheancePersonnelleRepository echeanceRepository;
    private final AnneeUniversitaireService anneeService;

    record Etat(CompteDto compte, List<EcheanceDto> echeances) {

        /** Première échéance dépassée et non réglée, ou null. */
        LocalDate retardDepuis() {
            return echeances.stream().filter(EcheanceDto::enRetard).map(EcheanceDto::date).findFirst().orElse(null);
        }
    }

    record Part(LocalDate date, long montant) {
    }

    Etat etat(InscriptionUniversitaire inscription) {
        return etats(List.of(inscription)).get(inscription.getId());
    }

    Map<UUID, Etat> etats(Collection<InscriptionUniversitaire> inscriptions) {
        List<UUID> ids = inscriptions.stream().map(InscriptionUniversitaire::getId).toList();
        Map<UUID, Long> verses = versementRepository.findByInscriptionIdIn(ids).stream()
                .collect(Collectors.groupingBy(Versement::getInscriptionId, Collectors.summingLong(Versement::getMontantSigne)));
        Map<UUID, Long> remises = remiseRepository.findByInscriptionIdInAndStatut(ids, StatutRemise.VALIDEE).stream()
                .collect(Collectors.groupingBy(Remise::getInscriptionId, Collectors.summingLong(Remise::getMontant)));
        Map<UUID, List<Part>> personnelles = echeanceRepository.findByInscriptionIdInOrderByEcheance(ids).stream()
                .collect(Collectors.groupingBy(EcheancePersonnelle::getInscriptionId, Collectors.mapping(e -> new Part(e.getEcheance(), e.getMontant()), Collectors.toList())));
        List<UUID> annees = inscriptions.stream().map(InscriptionUniversitaire::getAnneeId).distinct().toList();
        Map<UUID, List<Tranche>> tranches = trancheRepository.findByAnneeIdInOrderByEcheance(annees).stream().collect(Collectors.groupingBy(Tranche::getAnneeId));
        Map<UUID, LocalDate> fins = annees.stream().collect(Collectors.toMap(Function.identity(), id -> anneeService.annee(id).getDateFin()));
        LocalDate jour = LocalDate.now();
        return inscriptions.stream().collect(Collectors.toMap(InscriptionUniversitaire::getId, i -> {
            // Une inscription annulée ne doit plus rien : ce qui a été payé devient une avance.
            boolean annulee = i.getStatut() == StatutInscription.ANNULEE;
            long remise = annulee ? 0 : remises.getOrDefault(i.getId(), 0L);
            long du = annulee ? 0 : i.getMontant() - remise;
            long verse = verses.getOrDefault(i.getId(), 0L);
            List<Part> prevues = personnelles.containsKey(i.getId()) ? ajuster(personnelles.get(i.getId()), du)
                    : partager(tranches.getOrDefault(i.getAnneeId(), List.of()), du, fins.get(i.getAnneeId()));
            List<EcheanceDto> echeances = regler(prevues, verse, jour);
            long retard = echeances.stream().filter(EcheanceDto::enRetard).mapToLong(e -> e.montant() - e.regle()).sum();
            return new Etat(new CompteDto(annulee ? 0 : i.getMontant(), remise, du, verse, Math.max(0, du - verse), Math.max(0, verse - du), retard), echeances);
        }));
    }

    /** Partage le montant dû selon l'échéancier de l'année ; sans échéancier, tout est dû à la fin de l'année. L'arrondi va sur la dernière part. */
    static List<Part> partager(List<Tranche> tranches, long du, LocalDate fin) {
        if (du == 0) {
            return List.of();
        }
        if (tranches.isEmpty()) {
            return List.of(new Part(fin, du));
        }
        List<Part> parts = new ArrayList<>();
        long reste = du;
        for (int i = 0; i < tranches.size(); i++) {
            long montant = i == tranches.size() - 1 ? reste : du * tranches.get(i).getPart() / 100;
            reste -= montant;
            if (montant > 0) {
                parts.add(new Part(tranches.get(i).getEcheance(), montant));
            }
        }
        return parts;
    }

    /** Une remise ou un changement de frais survenu depuis se répercute sur les dernières échéances : la somme reste égale au dû. */
    static List<Part> ajuster(List<Part> parts, long du) {
        List<Part> ajustees = new ArrayList<>();
        long reste = du;
        for (int i = 0; i < parts.size() && reste > 0; i++) {
            long montant = i == parts.size() - 1 ? reste : Math.min(reste, parts.get(i).montant());
            ajustees.add(new Part(parts.get(i).date(), montant));
            reste -= montant;
        }
        return ajustees;
    }

    /** Ce qui est versé règle d'abord l'échéance la plus ancienne. */
    static List<EcheanceDto> regler(List<Part> parts, long verse, LocalDate jour) {
        List<EcheanceDto> echeances = new ArrayList<>();
        long disponible = verse;
        for (Part part : parts) {
            long regle = Math.max(0, Math.min(disponible, part.montant()));
            disponible -= regle;
            echeances.add(new EcheanceDto(part.date(), part.montant(), regle, regle < part.montant() && part.date().isBefore(jour)));
        }
        return echeances;
    }
}
