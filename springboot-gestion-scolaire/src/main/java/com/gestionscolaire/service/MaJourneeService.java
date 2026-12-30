package com.gestionscolaire.service;

import com.gestionscolaire.dto.MaJourneeDto;
import com.gestionscolaire.dto.MaJourneeDto.LigneInscriptionDto;
import com.gestionscolaire.dto.MaJourneeDto.LigneRecuDto;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MaJourneeService {

    private static final int LIGNES = 20;
    /** Dossiers rendus au secrétariat, avec un motif ou une pièce à demander. */
    private static final Set<StatutDossier> A_REPRENDRE = EnumSet.of(StatutDossier.A_CORRIGER, StatutDossier.INCOMPLET);

    private final InscriptionRepository inscriptionRepository;
    private final PaiementScolariteRepository paiementRepository;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public MaJourneeDto lire() {
        UUID moi = auteur.id();
        LocalDate jour = LocalDate.now();
        List<Inscription> siennes = inscriptionRepository.findBySaisiParIdAndStatutInOrderBySoumisLeDescIdDesc(moi,
                        EnumSet.of(StatutDossier.EN_ATTENTE, StatutDossier.A_CORRIGER, StatutDossier.INCOMPLET, StatutDossier.VALIDE)).stream()
                .filter(i -> i.getStatut() != StatutDossier.VALIDE || i.getDecideLe() != null && i.getDecideLe().toLocalDate().equals(jour)).toList();
        List<PaiementScolarite> recus = paiementRepository.findByEncaisseParIdAndDatePaiementOrderByNumeroRecuDesc(moi, jour);
        return new MaJourneeDto(jour, compter(siennes, EnumSet.of(StatutDossier.EN_ATTENTE)), compter(siennes, A_REPRENDRE), compter(siennes, EnumSet.of(StatutDossier.VALIDE)),
                // Ce qui attend un geste d'abord.
                siennes.stream().sorted((a, b) -> Boolean.compare(A_REPRENDRE.contains(b.getStatut()), A_REPRENDRE.contains(a.getStatut()))).limit(LIGNES)
                        .map(i -> new LigneInscriptionDto(i.getId(), nom(i.getEleve()), i.getClasse().getNom(), i.getStatut(), i.getMotifStatut())).toList(),
                recus.stream().filter(PaiementScolarite::compte).map(PaiementScolarite::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add),
                recus.stream().map(p -> new LigneRecuDto(p.getId(), p.getEleve().getId(), nom(p.getEleve()), p.getNumeroRecu(), p.getImputations().keySet().stream().sorted().toList(), p.getMode(), p.getMontant(), !p.compte())).toList());
    }

    private static long compter(List<Inscription> inscriptions, Set<StatutDossier> statuts) {
        return inscriptions.stream().filter(i -> statuts.contains(i.getStatut())).count();
    }

    private static String nom(Eleve eleve) {
        return eleve.getPrenom() + " " + eleve.getNom();
    }
}
