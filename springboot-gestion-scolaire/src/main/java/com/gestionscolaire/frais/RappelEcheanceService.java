package com.gestionscolaire.frais;

import com.gestionscolaire.dto.SituationPaiementDto.EcheanceSituationDto;
import com.gestionscolaire.frais.ComptesScolarite.Compte;
import com.gestionscolaire.model.RappelEcheance;
import com.gestionscolaire.model.ReglageFrais;
import com.gestionscolaire.model.enums.EtapeRappel;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.RappelEcheanceRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Rappels courtois avant, le jour et après chaque échéance ; ils s'arrêtent dès qu'elle est payée (FRA-08, AUT-09). */
@Service
@RequiredArgsConstructor
@Transactional
public class RappelEcheanceService {

    /** Un serveur arrêté le bon jour rattrape le rappel le lendemain ou le surlendemain, pas plus tard. */
    private static final int RATTRAPAGE_JOURS = 2;
    private static final DateTimeFormatter JOUR_MOIS = DateTimeFormatter.ofPattern("dd/MM");

    private final AnneeScolaireRepository anneeRepository;
    private final RappelEcheanceRepository rappelRepository;
    private final ComptesScolarite comptes;
    private final ReglageFraisService reglageService;
    private final MessageFamille messages;
    private final AuteurCourant auteur;

    public void rappeler() {
        ReglageFrais reglage = reglageService.courant();
        if (!reglage.isRappelsActifs()) {
            return;
        }
        anneeRepository.findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, TenantContext.get())
                .ifPresent(annee -> comptes.deLAnnee(annee.getId()).stream().filter(c -> !c.parti() && !c.situation().rappelsSuspendus()).forEach(c -> rappeler(c, reglage, LocalDate.now())));
    }

    private void rappeler(Compte compte, ReglageFrais reglage, LocalDate jour) {
        // Deux frais dus le même jour font un seul message.
        Map<LocalDate, BigDecimal> impayes = compte.situation().echeances().stream().filter(e -> !e.couverte())
                .collect(Collectors.groupingBy(EcheanceSituationDto::dateEcheance, TreeMap::new, Collectors.reducing(BigDecimal.ZERO, EcheanceSituationDto::reste, BigDecimal::add)));
        impayes.forEach((date, montant) -> {
            EtapeRappel etape = etape(date, jour, reglage.getRappelAvantJours(), reglage.getRappelApresJours());
            if (etape == null || rappelRepository.existsByInscriptionIdAndDateEcheanceAndEtape(compte.inscription().getId(), date, etape)) {
                return;
            }
            String eleve = compte.inscription().getEleve().getPrenom() + " " + compte.inscription().getEleve().getNom().charAt(0) + ".";
            String texte = "la somme de " + Francs.nombre(montant) + " F CFA pour " + eleve + (etape == EtapeRappel.APRES ? " était attendue le " : " est attendue le ") + date.format(JOUR_MOIS)
                    + ". Si c'est déjà réglé, merci d'ignorer ce message.";
            if (messages.envoyer(compte.inscription().getEleve().getId(), "Frais de scolarité", Character.toUpperCase(texte.charAt(0)) + texte.substring(1))) {
                rappelRepository.save(RappelEcheance.builder().inscriptionId(compte.inscription().getId()).dateEcheance(date).etape(etape).montant(montant).envoyeLe(LocalDateTime.now()).build());
                auteur.tracer("RAPPEL_ECHEANCE", "Inscription", compte.inscription().getId(), null, eleve + " : " + Francs.ecrire(montant) + ", échéance du " + date.format(Francs.DATE));
            }
        });
    }

    /** null : rien à envoyer ce jour-là. */
    static EtapeRappel etape(LocalDate echeance, LocalDate jour, int avant, int apres) {
        if (jour.isBefore(echeance)) {
            return dansLaFenetre(echeance.minusDays(avant), jour) ? EtapeRappel.AVANT : null;
        }
        return dansLaFenetre(echeance.plusDays(apres), jour) ? EtapeRappel.APRES : dansLaFenetre(echeance, jour) ? EtapeRappel.JOUR : null;
    }

    private static boolean dansLaFenetre(LocalDate prevu, LocalDate jour) {
        return !jour.isBefore(prevu) && !jour.isAfter(prevu.plusDays(RATTRAPAGE_JOURS));
    }
}
