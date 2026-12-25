package com.gestionscolaire.service;

import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.dto.SituationPaiementEleveDto;
import com.gestionscolaire.dto.SommeParAnneeDto;
import com.gestionscolaire.dto.SommeParTypeDto;
import com.gestionscolaire.dto.StatistiqueFinanciereDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.EcheanceScolarite;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.GrilleTarifaire;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypePaiement;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EcheanceScolariteRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.GrilleTarifaireRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.PaiementScolariteServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Le numéro de reçu n'est jamais fourni par le client (cf. PaiementScolariteController) :
 * enregistrerPaiement() doit toujours en générer un, scopé à l'établissement courant.
 */
@ExtendWith(MockitoExtension.class)
class PaiementScolariteServiceImplTest {

    @Mock
    private PaiementScolariteRepository paiementScolariteRepository;

    @Mock
    private EleveRepository eleveRepository;

    @Mock
    private InscriptionRepository inscriptionRepository;

    @Mock
    private ClasseRepository classeRepository;

    @Mock
    private GrilleTarifaireRepository grilleTarifaireRepository;

    @Mock
    private EcheanceScolariteRepository echeanceScolariteRepository;

    @Mock
    private AnneeScolaireRepository anneeScolaireRepository;

    @Mock
    private SecurityService securityService;

    @InjectMocks
    private PaiementScolariteServiceImpl paiementScolariteService;

    @AfterEach
    void nettoyerTenantContext() {
        TenantContext.clear();
    }

    /** Élève et année scolaire du même établissement - évite le NPE de verifierMemeEtablissement(). */
    private PaiementScolarite nouveauPaiement(UUID etablissementId) {
        Eleve eleve = new Eleve();
        eleve.setEtablissementId(etablissementId);
        AnneeScolaire anneeScolaire = new AnneeScolaire();
        anneeScolaire.setEtablissementId(etablissementId);
        PaiementScolarite paiement = new PaiementScolarite();
        paiement.setEleve(eleve);
        paiement.setAnneeScolaire(anneeScolaire);
        return paiement;
    }

    @Test
    void enregistrerPaiement_devraitGenererUnNumeroRecu_siAucunFourni() {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        when(paiementScolariteRepository.countByEtablissementIdIncludingDeleted(etablissementId)).thenReturn(0L);
        when(paiementScolariteRepository.existsByNumeroRecuAndEtablissementIdIncludingDeleted(any(), eq(etablissementId))).thenReturn(false);
        when(paiementScolariteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PaiementScolarite paiement = nouveauPaiement(etablissementId);
        PaiementScolarite enregistre = paiementScolariteService.enregistrerPaiement(paiement);

        assertThat(enregistre.getNumeroRecu()).isEqualTo("RECU-" + Year.now().getValue() + "-0001");
    }

    @Test
    void enregistrerPaiement_neDevraitPasEcraser_unNumeroDejaFourni() {
        when(paiementScolariteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PaiementScolarite paiement = nouveauPaiement(UUID.randomUUID());
        paiement.setNumeroRecu("RECU-PERSONNALISE");
        PaiementScolarite enregistre = paiementScolariteService.enregistrerPaiement(paiement);

        assertThat(enregistre.getNumeroRecu()).isEqualTo("RECU-PERSONNALISE");
    }

    @Test
    void enregistrerPaiement_devraitReessayer_siLeCandidatExisteDeja() {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        when(paiementScolariteRepository.countByEtablissementIdIncludingDeleted(etablissementId)).thenReturn(0L);
        when(paiementScolariteRepository.existsByNumeroRecuAndEtablissementIdIncludingDeleted(any(), eq(etablissementId))).thenReturn(true, false);
        when(paiementScolariteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PaiementScolarite paiement = nouveauPaiement(etablissementId);
        PaiementScolarite enregistre = paiementScolariteService.enregistrerPaiement(paiement);

        assertThat(enregistre.getNumeroRecu()).isEqualTo("RECU-" + Year.now().getValue() + "-0001");
    }

    @Test
    void restaurer_devraitRendreLePaiementDeNouveauVisible() {
        UUID etablissementId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        TenantContext.set(etablissementId);
        PaiementScolarite paiement = new PaiementScolarite();
        paiement.setId(id);
        paiement.setEtablissementId(etablissementId);
        when(paiementScolariteRepository.restaurer(id, etablissementId)).thenReturn(1);
        when(paiementScolariteRepository.findById(id)).thenReturn(Optional.of(paiement));

        PaiementScolarite restaure = paiementScolariteService.restaurer(id);

        assertThat(restaure.getId()).isEqualTo(id);
    }

    @Test
    void restaurer_devraitEchouer_siAucunePaiementNAEteModifie() {
        UUID etablissementId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        TenantContext.set(etablissementId);
        when(paiementScolariteRepository.restaurer(id, etablissementId)).thenReturn(0);

        assertThatThrownBy(() -> paiementScolariteService.restaurer(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    /** Prépare élève + niveau + grille tarifaire pour les tests de situation() ci-dessous. */
    private UUID preparerEleveAvecGrille(UUID eleveId, UUID anneeScolaireId, BigDecimal montantFraisInscription, BigDecimal montantScolariteAnnuelle) {
        return preparerEleveAvecGrille(eleveId, anneeScolaireId, montantFraisInscription, montantScolariteAnnuelle, UUID.randomUUID()).niveauId();
    }

    private record EleveClasseNiveau(UUID classeId, UUID niveauId) {}

    private EleveClasseNiveau preparerEleveAvecGrille(UUID eleveId, UUID anneeScolaireId, BigDecimal montantFraisInscription,
                                                       BigDecimal montantScolariteAnnuelle, UUID classeId) {
        Eleve eleve = new Eleve();
        eleve.setId(eleveId);
        eleve.setEtablissementId(TenantContext.get());
        when(eleveRepository.findById(eleveId)).thenReturn(Optional.of(eleve));

        UUID niveauId = UUID.randomUUID();
        Niveau niveau = new Niveau();
        niveau.setId(niveauId);
        Classe classe = new Classe();
        classe.setId(classeId);
        classe.setNiveau(niveau);
        Inscription inscription = new Inscription();
        inscription.setClasse(classe);
        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId))
                .thenReturn(Optional.of(inscription));

        GrilleTarifaire grille = new GrilleTarifaire();
        grille.setMontantFraisInscription(montantFraisInscription);
        grille.setMontantScolariteAnnuelle(montantScolariteAnnuelle);
        when(grilleTarifaireRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNull(niveauId, anneeScolaireId))
                .thenReturn(Optional.of(grille));
        return new EleveClasseNiveau(classeId, niveauId);
    }

    /** Prépare élève + classe (avec son niveau) pour les tests de surcharge par classe ci-dessous, sans stub inutile. */
    private UUID preparerEleveAvecClasse(UUID eleveId, UUID anneeScolaireId, UUID classeId, UUID niveauId) {
        Eleve eleve = new Eleve();
        eleve.setId(eleveId);
        eleve.setEtablissementId(TenantContext.get());
        when(eleveRepository.findById(eleveId)).thenReturn(Optional.of(eleve));

        Niveau niveau = new Niveau();
        niveau.setId(niveauId);
        Classe classe = new Classe();
        classe.setId(classeId);
        classe.setNiveau(niveau);
        Inscription inscription = new Inscription();
        inscription.setClasse(classe);
        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId))
                .thenReturn(Optional.of(inscription));
        return niveauId;
    }

    /**
     * Un tarif propre à la classe de l'élève doit l'emporter sur le tarif par défaut du niveau -
     * cf. signalement "les montants ne sont pas forcément les mêmes selon les classes".
     */
    @Test
    void situation_devraitPrivilegierLeTarifDeLaClasse_surCeluiDuNiveau() {
        UUID etablissementId = UUID.randomUUID();
        UUID eleveId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        UUID classeId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        preparerEleveAvecClasse(eleveId, anneeScolaireId, classeId, UUID.randomUUID());

        // Surcharge propre à la classe de cet élève : 150 000 de scolarité (ex. section bilingue).
        // Le tarif par défaut du niveau n'est volontairement pas stubé : il ne doit jamais être consulté
        // puisqu'une surcharge de classe existe (Mockito signale toute consultation inattendue comme un échec).
        GrilleTarifaire grilleClasse = new GrilleTarifaire();
        grilleClasse.setMontantFraisInscription(new BigDecimal("5000"));
        grilleClasse.setMontantScolariteAnnuelle(new BigDecimal("150000"));
        when(grilleTarifaireRepository.findByClasseIdAndAnneeScolaireId(classeId, anneeScolaireId))
                .thenReturn(Optional.of(grilleClasse));
        when(echeanceScolariteRepository.findByClasseIdAndAnneeScolaireIdOrderByDateEcheanceAsc(classeId, anneeScolaireId))
                .thenReturn(List.of());

        when(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId))
                .thenReturn(List.of());

        SituationPaiementDto situation = paiementScolariteService.situation(eleveId, anneeScolaireId);

        assertThat(situation.montantDuTotal()).isEqualByComparingTo("155000");
    }

    /** Un échéancier propre à la classe remplace entièrement celui du niveau (pas de fusion). */
    @Test
    void situation_devraitUtiliserLEcheancierDeLaClasse_siConfigure() {
        UUID etablissementId = UUID.randomUUID();
        UUID eleveId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        UUID classeId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        preparerEleveAvecClasse(eleveId, anneeScolaireId, classeId, UUID.randomUUID());

        // Le niveau n'est volontairement pas stubé pour la grille (classe == null) : la surcharge
        // de classe ci-dessous le rend inutile à consulter.
        when(grilleTarifaireRepository.findByClasseIdAndAnneeScolaireId(classeId, anneeScolaireId))
                .thenReturn(Optional.empty());

        // Échéancier propre à la classe : remplace entièrement celui du niveau (jamais consulté ici).
        EcheanceScolarite echeanceClasse = new EcheanceScolarite();
        echeanceClasse.setLibelle("Tranche unique");
        echeanceClasse.setDateEcheance(LocalDate.now().plusMonths(1));
        echeanceClasse.setMontant(new BigDecimal("100000"));
        when(echeanceScolariteRepository.findByClasseIdAndAnneeScolaireIdOrderByDateEcheanceAsc(classeId, anneeScolaireId))
                .thenReturn(List.of(echeanceClasse));

        when(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId))
                .thenReturn(List.of());

        SituationPaiementDto situation = paiementScolariteService.situation(eleveId, anneeScolaireId);

        assertThat(situation.echeances()).hasSize(1);
        assertThat(situation.echeances().get(0).libelle()).isEqualTo("Tranche unique");
    }

    /** Relie les deux types de paiement à un même montant dû (cf. GrilleTarifaire) et calcule le reste à payer. */
    @Test
    void situation_devraitSommerLesDeuxTypesDePaiement_etCalculerLeReste() {
        UUID etablissementId = UUID.randomUUID();
        UUID eleveId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        preparerEleveAvecGrille(eleveId, anneeScolaireId, new BigDecimal("5000"), new BigDecimal("100000"));

        PaiementScolarite inscriptionPayee = new PaiementScolarite();
        inscriptionPayee.setType(TypePaiement.FRAIS_INSCRIPTION);
        inscriptionPayee.setMontant(new BigDecimal("5000"));
        PaiementScolarite scolaritePayee = new PaiementScolarite();
        scolaritePayee.setType(TypePaiement.TRANCHE_SCOLARITE);
        scolaritePayee.setMontant(new BigDecimal("20000"));
        when(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId))
                .thenReturn(List.of(inscriptionPayee, scolaritePayee));

        SituationPaiementDto situation = paiementScolariteService.situation(eleveId, anneeScolaireId);

        assertThat(situation.montantDuTotal()).isEqualByComparingTo("105000");
        assertThat(situation.montantPayeTotal()).isEqualByComparingTo("25000");
        assertThat(situation.resteAPayer()).isEqualByComparingTo("80000");
        assertThat(situation.pourcentagePaye()).isEqualTo(24);
        assertThat(situation.grilleTarifaireAbsente()).isFalse();
        // Aucune échéance de scolarité configurée : seuls les frais d'inscription (payés) sont dus à ce jour.
        assertThat(situation.enRetard()).isFalse();
    }

    /** Une échéance de scolarité déjà passée mais non couverte par les paiements reçus doit signaler un retard. */
    @Test
    void situation_devraitSignalerUnRetard_siUneEcheancePasseeNEstPasCouverte() {
        UUID etablissementId = UUID.randomUUID();
        UUID eleveId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        UUID niveauId = preparerEleveAvecGrille(eleveId, anneeScolaireId, new BigDecimal("5000"), new BigDecimal("100000"));

        PaiementScolarite scolaritePayee = new PaiementScolarite();
        scolaritePayee.setType(TypePaiement.TRANCHE_SCOLARITE);
        scolaritePayee.setMontant(new BigDecimal("20000"));
        when(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId))
                .thenReturn(List.of(scolaritePayee));

        EcheanceScolarite echeancePassee = new EcheanceScolarite();
        echeancePassee.setDateEcheance(LocalDate.now().minusDays(5));
        echeancePassee.setMontant(new BigDecimal("30000"));
        when(echeanceScolariteRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNullOrderByDateEcheanceAsc(niveauId, anneeScolaireId))
                .thenReturn(List.of(echeancePassee));

        SituationPaiementDto situation = paiementScolariteService.situation(eleveId, anneeScolaireId);

        // Attendu à ce jour : 5000 (inscription, non payée) + 30000 (échéance passée) = 35000 > 20000 payé.
        assertThat(situation.enRetard()).isTrue();
        assertThat(situation.echeances()).hasSize(1);
        assertThat(situation.echeances().get(0).depassee()).isTrue();
        assertThat(situation.echeances().get(0).couverte()).isFalse();
    }

    /** Une échéance future ne doit jamais déclencher de retard, même si rien n'a encore été payé. */
    @Test
    void situation_neDevraitPasSignalerDeRetard_pourUneEcheanceFuture() {
        UUID etablissementId = UUID.randomUUID();
        UUID eleveId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        UUID niveauId = preparerEleveAvecGrille(eleveId, anneeScolaireId, BigDecimal.ZERO, new BigDecimal("100000"));
        when(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId))
                .thenReturn(List.of());

        EcheanceScolarite echeanceFuture = new EcheanceScolarite();
        echeanceFuture.setDateEcheance(LocalDate.now().plusMonths(1));
        echeanceFuture.setMontant(new BigDecimal("30000"));
        when(echeanceScolariteRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNullOrderByDateEcheanceAsc(niveauId, anneeScolaireId))
                .thenReturn(List.of(echeanceFuture));

        SituationPaiementDto situation = paiementScolariteService.situation(eleveId, anneeScolaireId);

        assertThat(situation.enRetard()).isFalse();
        assertThat(situation.echeances().get(0).depassee()).isFalse();
    }

    /** Aucun tarif configuré pour le niveau/année de l'élève : montants dus à 0, pas de retard signalé. */
    @Test
    void situation_devraitIgnorerLeRetard_siAucuneGrilleTarifaireConfiguree() {
        UUID etablissementId = UUID.randomUUID();
        UUID eleveId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        TenantContext.set(etablissementId);

        Eleve eleve = new Eleve();
        eleve.setId(eleveId);
        eleve.setEtablissementId(etablissementId);
        when(eleveRepository.findById(eleveId)).thenReturn(Optional.of(eleve));
        when(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId))
                .thenReturn(List.of());
        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId))
                .thenReturn(Optional.empty());

        SituationPaiementDto situation = paiementScolariteService.situation(eleveId, anneeScolaireId);

        assertThat(situation.grilleTarifaireAbsente()).isTrue();
        assertThat(situation.montantDuTotal()).isEqualByComparingTo("0");
        assertThat(situation.enRetard()).isFalse();
    }

    /** Ne retient que les élèves avec un reste à payer, toutes classes confondues - les élèves à jour sont exclus. */
    @Test
    void alertesPaiement_neDevraitRetenirQueLesElevesAvecUnResteAPayer() {
        UUID etablissementId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        UUID niveauId = UUID.randomUUID();
        TenantContext.set(etablissementId);

        UUID classeId = UUID.randomUUID();
        Niveau niveau = new Niveau();
        niveau.setId(niveauId);
        Classe classe = new Classe();
        classe.setId(classeId);
        classe.setNiveau(niveau);
        classe.setNom("6ème A");

        Eleve eleveEnRetard = new Eleve();
        eleveEnRetard.setId(UUID.randomUUID());
        eleveEnRetard.setNom("Diallo");
        Inscription inscriptionEnRetard = new Inscription();
        inscriptionEnRetard.setEtablissementId(etablissementId);
        inscriptionEnRetard.setEleve(eleveEnRetard);
        inscriptionEnRetard.setClasse(classe);

        Eleve eleveAJour = new Eleve();
        eleveAJour.setId(UUID.randomUUID());
        eleveAJour.setNom("Konan");
        Inscription inscriptionAJour = new Inscription();
        inscriptionAJour.setEtablissementId(etablissementId);
        inscriptionAJour.setEleve(eleveAJour);
        inscriptionAJour.setClasse(classe);

        when(inscriptionRepository.findByAnneeScolaireIdAndStatut(anneeScolaireId, StatutDossier.VALIDE))
                .thenReturn(List.of(inscriptionEnRetard, inscriptionAJour));

        GrilleTarifaire grille = new GrilleTarifaire();
        grille.setMontantFraisInscription(new BigDecimal("5000"));
        grille.setMontantScolariteAnnuelle(BigDecimal.ZERO);
        when(grilleTarifaireRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNull(niveauId, anneeScolaireId))
                .thenReturn(Optional.of(grille));
        when(echeanceScolariteRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNullOrderByDateEcheanceAsc(niveauId, anneeScolaireId))
                .thenReturn(List.of());

        when(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveEnRetard.getId(), anneeScolaireId))
                .thenReturn(List.of());
        PaiementScolarite paiementAJour = new PaiementScolarite();
        paiementAJour.setType(TypePaiement.FRAIS_INSCRIPTION);
        paiementAJour.setMontant(new BigDecimal("5000"));
        when(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveAJour.getId(), anneeScolaireId))
                .thenReturn(List.of(paiementAJour));

        List<SituationPaiementEleveDto> alertes = paiementScolariteService.alertesPaiement(anneeScolaireId);

        assertThat(alertes).hasSize(1);
        assertThat(alertes.get(0).eleveId()).isEqualTo(eleveEnRetard.getId());
        assertThat(alertes.get(0).classeNom()).isEqualTo("6ème A");
        assertThat(alertes.get(0).enRetard()).isTrue();
    }

    @Test
    void alertesPaiement_devraitRenvoyerUneListeVide_siAucunElèveInscrit() {
        UUID anneeScolaireId = UUID.randomUUID();
        when(inscriptionRepository.findByAnneeScolaireIdAndStatut(anneeScolaireId, StatutDossier.VALIDE))
                .thenReturn(List.of());

        assertThat(paiementScolariteService.alertesPaiement(anneeScolaireId)).isEmpty();
    }

    /**
     * Chiffre d'affaires = total reçu (tous types) ; reste à percevoir = total attendu - total
     * reçu ; comparaison années précédentes = total brut par année - cf. signalement "pas de
     * chiffre d'affaires global, de statistiques financières détaillées".
     */
    @Test
    void statistiquesFinancieres_devraitCalculerLeChiffreDAffaires_etLeResteAPercevoir() {
        UUID etablissementId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        UUID classeId = UUID.randomUUID();
        UUID niveauId = UUID.randomUUID();
        TenantContext.set(etablissementId);

        AnneeScolaire annee = new AnneeScolaire();
        annee.setId(anneeScolaireId);
        annee.setEtablissementId(etablissementId);
        annee.setLibelle("2026-2027");
        annee.setDateDebut(LocalDate.of(2026, 9, 1));
        when(anneeScolaireRepository.findById(anneeScolaireId)).thenReturn(Optional.of(annee));

        when(paiementScolariteRepository.sommerParType(anneeScolaireId, etablissementId)).thenReturn(List.of(
                new SommeParTypeDto(TypePaiement.FRAIS_INSCRIPTION, new BigDecimal("50000")),
                new SommeParTypeDto(TypePaiement.TRANCHE_SCOLARITE, new BigDecimal("200000"))));

        Niveau niveau = new Niveau();
        niveau.setId(niveauId);
        niveau.setLibelle("6ème");
        Classe classe = new Classe();
        classe.setId(classeId);
        classe.setNiveau(niveau);

        Eleve eleve = new Eleve();
        eleve.setId(UUID.randomUUID());
        Inscription inscription = new Inscription();
        inscription.setEtablissementId(etablissementId);
        inscription.setEleve(eleve);
        inscription.setClasse(classe);
        when(inscriptionRepository.findByAnneeScolaireIdAndStatut(anneeScolaireId, StatutDossier.VALIDE))
                .thenReturn(List.of(inscription));

        GrilleTarifaire grille = new GrilleTarifaire();
        grille.setMontantFraisInscription(new BigDecimal("50000"));
        grille.setMontantScolariteAnnuelle(new BigDecimal("300000"));
        when(grilleTarifaireRepository.findByClasseIdAndAnneeScolaireId(classeId, anneeScolaireId)).thenReturn(Optional.empty());
        when(grilleTarifaireRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNull(niveauId, anneeScolaireId))
                .thenReturn(Optional.of(grille));
        when(echeanceScolariteRepository.findByClasseIdAndAnneeScolaireIdOrderByDateEcheanceAsc(classeId, anneeScolaireId))
                .thenReturn(List.of());
        when(echeanceScolariteRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNullOrderByDateEcheanceAsc(niveauId, anneeScolaireId))
                .thenReturn(List.of());

        PaiementScolarite paiementInscription = new PaiementScolarite();
        paiementInscription.setType(TypePaiement.FRAIS_INSCRIPTION);
        paiementInscription.setMontant(new BigDecimal("50000"));
        PaiementScolarite paiementScolarite = new PaiementScolarite();
        paiementScolarite.setType(TypePaiement.TRANCHE_SCOLARITE);
        paiementScolarite.setMontant(new BigDecimal("200000"));
        when(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaireId))
                .thenReturn(List.of(paiementInscription, paiementScolarite));

        when(paiementScolariteRepository.sommerParAnnee(etablissementId)).thenReturn(List.of(
                new SommeParAnneeDto(anneeScolaireId, new BigDecimal("250000"))));
        when(anneeScolaireRepository.findByEtablissementId(etablissementId)).thenReturn(List.of(annee));

        StatistiqueFinanciereDto stats = paiementScolariteService.statistiquesFinancieres(anneeScolaireId);

        assertThat(stats.totalRecette()).isEqualByComparingTo("250000");
        assertThat(stats.totalDu()).isEqualByComparingTo("350000");
        assertThat(stats.resteAPercevoir()).isEqualByComparingTo("100000");
        assertThat(stats.recettesParNiveau()).hasSize(1);
        assertThat(stats.recettesParNiveau().get(0).niveauLibelle()).isEqualTo("6ème");
        assertThat(stats.historiqueAnnees()).hasSize(1);
        assertThat(stats.historiqueAnnees().get(0).totalRecette()).isEqualByComparingTo("250000");
    }

    // --- Plafond au reliquat : une nouvelle facture ne peut pas dépasser ce qui reste dû ---

    /**
     * Prépare un nouveau paiement pour un élève inscrit dont la grille du niveau prévoit 5 000 de frais
     * d'inscription et 100 000 de scolarité, avec les paiements déjà reçus donnés.
     */
    private PaiementScolarite paiementAvecDejaPaye(TypePaiement type, String montant, PaiementScolarite... dejaRecus) {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        PaiementScolarite paiement = nouveauPaiement(etablissementId);
        UUID eleveId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        paiement.getEleve().setId(eleveId);
        paiement.getAnneeScolaire().setId(anneeScolaireId);
        paiement.setType(type);
        paiement.setMontant(new BigDecimal(montant));

        UUID niveauId = UUID.randomUUID();
        Niveau niveau = new Niveau();
        niveau.setId(niveauId);
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        classe.setNiveau(niveau);
        Inscription inscription = new Inscription();
        inscription.setClasse(classe);
        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId)).thenReturn(Optional.of(inscription));

        GrilleTarifaire grille = new GrilleTarifaire();
        grille.setMontantFraisInscription(new BigDecimal("5000"));
        grille.setMontantScolariteAnnuelle(new BigDecimal("100000"));
        when(grilleTarifaireRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNull(niveauId, anneeScolaireId))
                .thenReturn(Optional.of(grille));
        when(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId)).thenReturn(List.of(dejaRecus));
        return paiement;
    }

    private static PaiementScolarite recu(TypePaiement type, String montant) {
        PaiementScolarite p = new PaiementScolarite();
        p.setType(type);
        p.setMontant(new BigDecimal(montant));
        return p;
    }

    private void autoriserLaSauvegarde() {
        when(paiementScolariteRepository.countByEtablissementIdIncludingDeleted(any())).thenReturn(0L);
        when(paiementScolariteRepository.existsByNumeroRecuAndEtablissementIdIncludingDeleted(any(), any())).thenReturn(false);
        when(paiementScolariteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void enregistrerPaiement_devraitRefuser_siLaScolariteEstDejaSoldee() {
        PaiementScolarite paiement = paiementAvecDejaPaye(TypePaiement.TRANCHE_SCOLARITE, "10000",
                recu(TypePaiement.TRANCHE_SCOLARITE, "60000"), recu(TypePaiement.TRANCHE_SCOLARITE, "40000"));

        assertThatThrownBy(() -> paiementScolariteService.enregistrerPaiement(paiement))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà entièrement payée");
        verify(paiementScolariteRepository, never()).save(any());
    }

    @Test
    void enregistrerPaiement_devraitRefuser_unMontantSuperieurAuReliquat() {
        PaiementScolarite paiement = paiementAvecDejaPaye(TypePaiement.TRANCHE_SCOLARITE, "50000",
                recu(TypePaiement.TRANCHE_SCOLARITE, "70000"));

        assertThatThrownBy(() -> paiementScolariteService.enregistrerPaiement(paiement))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("30000 FCFA");
        verify(paiementScolariteRepository, never()).save(any());
    }

    @Test
    void enregistrerPaiement_devraitAccepter_unMontantEgalAuReliquat() {
        PaiementScolarite paiement = paiementAvecDejaPaye(TypePaiement.TRANCHE_SCOLARITE, "30000",
                recu(TypePaiement.TRANCHE_SCOLARITE, "70000"));
        autoriserLaSauvegarde();

        assertThat(paiementScolariteService.enregistrerPaiement(paiement).getMontant()).isEqualByComparingTo("30000");
    }

    /** Le reliquat se calcule par type : une scolarité soldée n'empêche pas de payer l'inscription restante. */
    @Test
    void enregistrerPaiement_devraitCalculerLeReliquatParType() {
        PaiementScolarite paiement = paiementAvecDejaPaye(TypePaiement.FRAIS_INSCRIPTION, "5000",
                recu(TypePaiement.TRANCHE_SCOLARITE, "100000"));
        autoriserLaSauvegarde();

        assertThat(paiementScolariteService.enregistrerPaiement(paiement).getType()).isEqualTo(TypePaiement.FRAIS_INSCRIPTION);
    }

    @Test
    void enregistrerPaiement_devraitRefuser_desFraisDInscriptionDejaPayes() {
        PaiementScolarite paiement = paiementAvecDejaPaye(TypePaiement.FRAIS_INSCRIPTION, "1000",
                recu(TypePaiement.FRAIS_INSCRIPTION, "5000"));

        assertThatThrownBy(() -> paiementScolariteService.enregistrerPaiement(paiement))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("frais d'inscription");
    }

    /** Sans grille tarifaire, le montant dû est inconnu : aucun plafond n'est appliqué. */
    @Test
    void enregistrerPaiement_neDevraitPasPlafonner_sansGrilleTarifaire() {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        PaiementScolarite paiement = nouveauPaiement(etablissementId);
        paiement.setType(TypePaiement.TRANCHE_SCOLARITE);
        paiement.setMontant(new BigDecimal("999999"));
        autoriserLaSauvegarde();

        assertThat(paiementScolariteService.enregistrerPaiement(paiement).getMontant()).isEqualByComparingTo("999999");
    }
}
