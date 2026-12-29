package com.gestionscolaire.frais;

import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.frais.CompteScolarite.Elements;
import com.gestionscolaire.frais.CompteScolarite.Tarif;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.EtapeRappel;
import com.gestionscolaire.model.enums.StatutRemiseScolarite;
import com.gestionscolaire.model.enums.TypePaiement;
import com.gestionscolaire.model.enums.TypeRemise;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.gestionscolaire.model.enums.TypePaiement.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Ce que doit une famille, calculé à part de la base. */
class CompteScolariteTest {

    private static final LocalDate RENTREE = LocalDate.of(2026, 10, 1), JOUR = LocalDate.of(2027, 1, 10);
    private static final AnneeScolaire ANNEE = AnneeScolaire.builder().id(UUID.randomUUID()).libelle("2026-2027").dateDebut(RENTREE).dateFin(LocalDate.of(2027, 6, 30)).build();
    private static final Inscription INSCRIPTION = Inscription.builder().id(UUID.randomUUID()).dateInscription(RENTREE).classe(Classe.builder().nom("7e A").build()).build();

    @Test
    void chaqueFraisASonComptePuisUnTotal() {
        SituationPaiementDto s = situation(tarif(10000, 90000, tenue(5000)), List.of(), paiement(FRAIS_INSCRIPTION, 10000), paiement(TRANCHE_SCOLARITE, 40000));
        assertThat(s.montantDuTotal()).isEqualByComparingTo("105000");
        assertThat(s.montantPayeTotal()).isEqualByComparingTo("50000");
        assertThat(s.resteAPayer()).isEqualByComparingTo("55000");
        assertThat(s.pourcentagePaye()).isEqualTo(47);
        assertThat(s.postes()).extracting(SituationPaiementDto.PosteDto::type).containsExactly(FRAIS_INSCRIPTION, TRANCHE_SCOLARITE, TENUE);
    }

    @Test
    void leRetardVientDesEcheancesPasseesEtNonCouvertes() {
        Tarif tarif = tarif(0, 90000);
        SituationPaiementDto s = situation(tarif, List.of(), paiement(TRANCHE_SCOLARITE, 40000));
        assertThat(s.enRetard()).isTrue();
        assertThat(s.exigible()).isEqualByComparingTo("20000");
        assertThat(s.joursRetard()).isEqualTo(5);
        assertThat(situation(tarif, List.of(), paiement(TRANCHE_SCOLARITE, 60000)).enRetard()).isFalse();
    }

    @Test
    void sansTranchesLaScolariteEstDueEnFinDAnnee() {
        SituationPaiementDto s = situation(new Tarif(grille(0, 90000), List.of(), List.of()), List.of());
        assertThat(s.enRetard()).isFalse();
        assertThat(s.echeances()).singleElement().satisfies(e -> assertThat(e.dateEcheance()).isEqualTo(ANNEE.getDateFin()));
    }

    @Test
    void sansTarifRienNEstReclame() {
        SituationPaiementDto s = situation(Tarif.AUCUN, List.of(), paiement(TRANCHE_SCOLARITE, 20000));
        assertThat(s.grilleTarifaireAbsente()).isTrue();
        assertThat(s.enRetard()).isFalse();
        assertThat(s.montantPayeTotal()).isEqualByComparingTo("20000");
        assertThat(s.resteAPayer()).isZero();
    }

    @Test
    void unPaiementAnnuleOuRenduNeCompteJamais() {
        PaiementScolarite annule = paiement(TRANCHE_SCOLARITE, 30000);
        annule.setAnnuleLe(JOUR.atStartOfDay());
        PaiementScolarite rendu = paiement(TRANCHE_SCOLARITE, 30000);
        rendu.setRemboursement(com.gestionscolaire.model.enums.Remboursement.RENDU);
        assertThat(situation(tarif(0, 90000), List.of(), annule, rendu).montantPayeTotal()).isZero();
    }

    @Test
    void uneRemiseReduitChaqueTrancheSansPerdreUnFranc() {
        SituationPaiementDto s = situation(tarif(0, 90000), List.of(remise(TypeRemise.FRATRIE, 10000)));
        assertThat(s.montantDuTotal()).isEqualByComparingTo("80000");
        assertThat(s.echeances()).extracting(e -> e.montant().intValue()).containsExactly(26667, 26666, 26667);
        assertThat(situation(tarif(0, 90000), List.of(remise(TypeRemise.REMISE, 90000))).pourcentagePaye()).isEqualTo(100);
    }

    @Test
    void ceQueLEtatPrendEnChargeNEstPasReclameALaFamille() {
        RemiseScolarite etat = remise(TypeRemise.ETAT, 60000);
        PaiementScolarite verse = paiement(TRANCHE_SCOLARITE, 25000);
        verse.setPriseEnCharge(etat);
        SituationPaiementDto s = situation(tarif(0, 90000), List.of(etat), verse);
        assertThat(s.resteAPayer()).isEqualByComparingTo("30000");
        assertThat(s.montantPayeTotal()).isZero();
        assertThat(s.prisesEnCharge()).singleElement().satisfies(p -> assertThat(p.reste()).isEqualByComparingTo("35000"));
    }

    @Test
    void uneSommeRegleLePlusAncienDAbord() {
        SituationPaiementDto s = situation(tarif(10000, 90000, tenue(5000)), List.of());
        assertThat(CompteScolarite.repartir(s, BigDecimal.valueOf(50000))).containsExactlyInAnyOrderEntriesOf(
                Map.of(FRAIS_INSCRIPTION, BigDecimal.valueOf(10000), TENUE, BigDecimal.valueOf(5000), TRANCHE_SCOLARITE, BigDecimal.valueOf(35000)));
        assertThatThrownBy(() -> CompteScolarite.repartir(s, BigDecimal.valueOf(105001))).isInstanceOf(RegleGestionException.class).hasMessageContaining("dépasse");
    }

    @Test
    void lEcheancierConvenuRemplaceCeluiDeLaClasse() {
        EcheanceEleve seule = EcheanceEleve.builder().libelle("En une fois").dateEcheance(LocalDate.of(2027, 5, 1)).montant(BigDecimal.valueOf(90000)).build();
        SituationPaiementDto s = CompteScolarite.calculer(new Elements(UUID.randomUUID(), ANNEE, INSCRIPTION, tarif(0, 90000), List.of(seule), List.of(), List.of(), null), JOUR);
        assertThat(s.echeancierConvenu()).isTrue();
        assertThat(s.enRetard()).isFalse();
        assertThat(s.echeances()).hasSize(1);
    }

    @Test
    void unElevePartiNeDoitPasLesEcheancesSuivantes() {
        SituationPaiementDto s = CompteScolarite.calculer(new Elements(UUID.randomUUID(), ANNEE, INSCRIPTION, tarif(0, 90000), List.of(), List.of(), List.of(), LocalDate.of(2026, 12, 1)), JOUR);
        assertThat(s.montantDuTotal()).isEqualByComparingTo("30000");
    }

    @Test
    void unRappelPartAvantLeJourEtApres() {
        LocalDate echeance = LocalDate.of(2027, 1, 5);
        assertThat(etape(echeance, -8)).isNull();
        assertThat(etape(echeance, -7)).isEqualTo(EtapeRappel.AVANT);
        assertThat(etape(echeance, -5)).isEqualTo(EtapeRappel.AVANT);
        assertThat(etape(echeance, -4)).isNull();
        assertThat(etape(echeance, 0)).isEqualTo(EtapeRappel.JOUR);
        assertThat(etape(echeance, 3)).isNull();
        assertThat(etape(echeance, 7)).isEqualTo(EtapeRappel.APRES);
        assertThat(etape(echeance, 10)).isNull();
    }

    private static EtapeRappel etape(LocalDate echeance, int jours) {
        return RappelEcheanceService.etape(echeance, echeance.plusDays(jours), 7, 7);
    }

    private static SituationPaiementDto situation(Tarif tarif, List<RemiseScolarite> remises, PaiementScolarite... paiements) {
        return CompteScolarite.calculer(new Elements(UUID.randomUUID(), ANNEE, INSCRIPTION, tarif, List.of(), remises, Arrays.asList(paiements), null), JOUR);
    }

    private static GrilleTarifaire grille(int inscription, int scolarite) {
        return GrilleTarifaire.builder().montantFraisInscription(BigDecimal.valueOf(inscription)).montantScolariteAnnuelle(BigDecimal.valueOf(scolarite)).build();
    }

    /** Trois tranches égales : novembre, janvier, avril. */
    private static Tarif tarif(int inscription, int scolarite, FraisAnnexe... annexes) {
        return new Tarif(grille(inscription, scolarite), List.of(annexes), List.of(LocalDate.of(2026, 11, 5), LocalDate.of(2027, 1, 5), LocalDate.of(2027, 4, 5)).stream()
                .map(d -> EcheanceScolarite.builder().libelle("Tranche").dateEcheance(d).montant(BigDecimal.valueOf(scolarite / 3)).build()).toList());
    }

    private static FraisAnnexe tenue(int montant) {
        return FraisAnnexe.builder().type(TENUE).libelle("Tenue").montant(BigDecimal.valueOf(montant)).build();
    }

    private static RemiseScolarite remise(TypeRemise type, int montant) {
        return RemiseScolarite.builder().id(UUID.randomUUID()).type(type).frais(TRANCHE_SCOLARITE).montant(BigDecimal.valueOf(montant)).organisme("État").statut(StatutRemiseScolarite.ACCORDEE).build();
    }

    private static PaiementScolarite paiement(TypePaiement type, int montant) {
        return PaiementScolarite.builder().id(UUID.randomUUID()).type(type).montant(BigDecimal.valueOf(montant)).imputations(Map.of(type, BigDecimal.valueOf(montant))).build();
    }
}
