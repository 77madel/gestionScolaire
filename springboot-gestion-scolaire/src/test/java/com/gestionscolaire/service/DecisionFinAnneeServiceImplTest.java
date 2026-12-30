package com.gestionscolaire.service;

import com.gestionscolaire.dto.PassageDtos.ChoixConseilDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeDecision;
import com.gestionscolaire.model.enums.TypeInscription;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.DecisionFinAnneeServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
 * Vérifie la règle centrale du cahier des charges : un élève ne passe/ne redouble/ne
 * sort de l'établissement QUE lorsque l'administration valide explicitement la décision.
 * Vérifie aussi la proposition automatique à partir du bulletin de la période finale (INS-09).
 */
@ExtendWith(MockitoExtension.class)
class DecisionFinAnneeServiceImplTest {

    @Mock private DecisionFinAnneeRepository decisionFinAnneeRepository;
    @Mock private NiveauRepository niveauRepository;
    @Mock private EleveRepository eleveRepository;
    @Mock private AnneeScolaireRepository anneeScolaireRepository;
    @Mock private UtilisateurRepository utilisateurRepository;
    @Mock private InscriptionRepository inscriptionRepository;
    @Mock private PeriodeRepository periodeRepository;
    @Mock private BulletinRepository bulletinRepository;
    @Mock private EtablissementRepository etablissementRepository;
    @Mock private ClasseRepository classeRepository;
    @Mock private InscriptionService inscriptionService;
    @Mock private SecurityService securityService;
    @Mock private com.gestionscolaire.regles.ExamensFinDeCycle examensFinDeCycle;
    @Mock private com.gestionscolaire.repository.ResultatExamenNationalRepository resultatExamenRepository;
    @Mock private com.gestionscolaire.repository.CandidatureExamenRepository candidatureExamenRepository;
    @Mock private com.gestionscolaire.repository.ReglagePassageRepository reglagePassageRepository;
    @Mock private com.gestionscolaire.repository.FiliereRepository filiereRepository;
    @Mock private SortieEleveService sortieEleveService;
    @Mock private com.gestionscolaire.repository.SortieEleveRepository sortieEleveRepository;

    /** Vraies règles par cycle (pas de mock) : le calcul testé est celui de production. */
    @org.mockito.Spy
    private com.gestionscolaire.regles.ReglesCycleResolver reglesCycleResolver = com.gestionscolaire.regles.ReglesCycleResolver.parDefaut();

    @InjectMocks
    private DecisionFinAnneeServiceImpl decisionFinAnneeService;

    private Eleve eleve;
    private AnneeScolaire anneeScolaire;
    private Niveau niveauActuel;
    private Niveau niveauSuperieur;
    private Utilisateur administrateur;

    private static final UUID ETABLISSEMENT_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        TenantContext.set(ETABLISSEMENT_ID);
        eleve = Eleve.builder().id(UUID.randomUUID()).statutScolarite(StatutScolarite.ACTIF).build();
        anneeScolaire = AnneeScolaire.builder().id(UUID.randomUUID()).build();
        niveauActuel = Niveau.builder().id(UUID.randomUUID()).libelle("Première année").ordre(1).build();
        niveauSuperieur = Niveau.builder().id(UUID.randomUUID()).libelle("Deuxième année").ordre(2).build();
        administrateur = Utilisateur.builder().id(UUID.randomUUID()).build();
    }

    @AfterEach
    void nettoyer() {
        TenantContext.clear();
    }

    /**
     * Non-régression : le niveau supérieur proposé doit être cherché dans l'établissement de la
     * requête. Avant correction, la recherche portait sur tous les établissements de la plateforme.
     */
    @Test
    void proposer_devraitChercherLeNiveauSuperieurDansLEtablissementCourantUniquement() {
        stubberProposer();
        Classe classe = Classe.builder().id(UUID.randomUUID()).niveau(niveauActuel).build();
        Inscription inscription = Inscription.builder().eleve(eleve).classe(classe).build();
        Periode periodeFinale = Periode.builder().id(UUID.randomUUID()).periodeFinale(true).build();
        Bulletin bulletin = Bulletin.builder().moyenneGenerale(new BigDecimal("14.00"))
                .statut(StatutBulletin.PUBLIE).dateGeneration(LocalDateTime.now()).build();
        Etablissement etablissement = Etablissement.builder().seuilPassage(new BigDecimal("10.00")).build();

        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(Optional.of(inscription));
        when(periodeRepository.findByAnneeScolaireIdAndPeriodeFinaleTrue(anneeScolaire.getId()))
                .thenReturn(Optional.of(periodeFinale));
        when(bulletinRepository.findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(eleve.getId(), periodeFinale.getId()))
                .thenReturn(Optional.of(bulletin));
        when(etablissementRepository.findById(any())).thenReturn(Optional.of(etablissement));
        when(niveauRepository.findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(niveauActuel.getOrdre(), ETABLISSEMENT_ID))
                .thenReturn(Optional.of(niveauSuperieur));

        decisionFinAnneeService.proposer(eleve, anneeScolaire.getId());

        verify(niveauRepository).findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(niveauActuel.getOrdre(), ETABLISSEMENT_ID);
    }

    /** Stubs communs à tous les tests de proposer() - factorisés ici pour éviter la répétition. */
    private void stubberProposer() {
        when(anneeScolaireRepository.findById(anneeScolaire.getId())).thenReturn(Optional.of(anneeScolaire));
        when(decisionFinAnneeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(eleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void proposer_neDoitPasChangerLeStatutVersActif_maisVersEnAttente() {
        stubberProposer();
        Classe classe = Classe.builder().id(UUID.randomUUID()).niveau(niveauActuel).build();
        Inscription inscription = Inscription.builder().eleve(eleve).classe(classe).build();
        Periode periodeFinale = Periode.builder().id(UUID.randomUUID()).periodeFinale(true).build();
        Bulletin bulletin = Bulletin.builder().moyenneGenerale(new BigDecimal("12.50"))
                .statut(StatutBulletin.PUBLIE).dateGeneration(LocalDateTime.now()).build();
        Etablissement etablissement = Etablissement.builder().seuilPassage(new BigDecimal("10.00")).build();

        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(Optional.of(inscription));
        when(periodeRepository.findByAnneeScolaireIdAndPeriodeFinaleTrue(anneeScolaire.getId()))
                .thenReturn(Optional.of(periodeFinale));
        when(bulletinRepository.findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(eleve.getId(), periodeFinale.getId()))
                .thenReturn(Optional.of(bulletin));
        when(etablissementRepository.findById(any())).thenReturn(Optional.of(etablissement));
        when(niveauRepository.findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(niveauActuel.getOrdre(), ETABLISSEMENT_ID))
                .thenReturn(Optional.of(niveauSuperieur));

        decisionFinAnneeService.proposer(eleve, anneeScolaire.getId());

        assertThat(eleve.getStatutScolarite()).isEqualTo(StatutScolarite.EN_ATTENTE_DECISION);
    }

    /** Proposer "Passage" par défaut sans aucune note donnait l'illusion d'une décision fondée sur des résultats réels. */
    @Test
    void proposer_devraitEchouer_siAucuneDonneeDeBulletinDisponible() {
        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(Optional.empty());
        when(anneeScolaireRepository.findById(anneeScolaire.getId())).thenReturn(Optional.of(anneeScolaire));

        assertThatThrownBy(() -> decisionFinAnneeService.proposer(eleve, anneeScolaire.getId()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("Aucune note disponible");
    }

    @Test
    void proposer_devraitEchouer_siLEleveEstDejaSorti() {
        eleve.setStatutScolarite(StatutScolarite.SORTI);

        assertThatThrownBy(() -> decisionFinAnneeService.proposer(eleve, anneeScolaire.getId()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("a déjà quitté l'établissement");
    }

    @Test
    void proposer_devraitProposerPassageAuNiveauSuperieur_siMoyenneAuDessusDuSeuil() {
        stubberProposer();
        Classe classe = Classe.builder().id(UUID.randomUUID()).niveau(niveauActuel).build();
        Inscription inscription = Inscription.builder().eleve(eleve).classe(classe).build();
        Periode periodeFinale = Periode.builder().id(UUID.randomUUID()).periodeFinale(true).build();
        Bulletin bulletin = Bulletin.builder().moyenneGenerale(new BigDecimal("12.50"))
                .statut(StatutBulletin.PUBLIE).dateGeneration(LocalDateTime.now()).build();
        Etablissement etablissement = Etablissement.builder().seuilPassage(new BigDecimal("10.00")).build();

        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(Optional.of(inscription));
        when(periodeRepository.findByAnneeScolaireIdAndPeriodeFinaleTrue(anneeScolaire.getId()))
                .thenReturn(Optional.of(periodeFinale));
        when(bulletinRepository.findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(eleve.getId(), periodeFinale.getId()))
                .thenReturn(Optional.of(bulletin));
        when(etablissementRepository.findById(any())).thenReturn(Optional.of(etablissement));
        when(niveauRepository.findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(niveauActuel.getOrdre(), ETABLISSEMENT_ID))
                .thenReturn(Optional.of(niveauSuperieur));

        DecisionFinAnnee decision = decisionFinAnneeService.proposer(eleve, anneeScolaire.getId());

        assertThat(decision.getTypeDecision()).isEqualTo(TypeDecision.PASSAGE);
        assertThat(decision.getNiveauPropose()).isEqualTo(niveauSuperieur);
    }

    @Test
    void proposer_devraitProposerRedoublement_siMoyenneSousLeSeuil() {
        stubberProposer();
        Classe classe = Classe.builder().id(UUID.randomUUID()).niveau(niveauActuel).build();
        Inscription inscription = Inscription.builder().eleve(eleve).classe(classe).build();
        Periode periodeFinale = Periode.builder().id(UUID.randomUUID()).periodeFinale(true).build();
        Bulletin bulletin = Bulletin.builder().moyenneGenerale(new BigDecimal("8.00"))
                .statut(StatutBulletin.PUBLIE).dateGeneration(LocalDateTime.now()).build();
        Etablissement etablissement = Etablissement.builder().seuilPassage(new BigDecimal("10.00")).build();

        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(Optional.of(inscription));
        when(periodeRepository.findByAnneeScolaireIdAndPeriodeFinaleTrue(anneeScolaire.getId()))
                .thenReturn(Optional.of(periodeFinale));
        when(bulletinRepository.findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(eleve.getId(), periodeFinale.getId()))
                .thenReturn(Optional.of(bulletin));
        when(etablissementRepository.findById(any())).thenReturn(Optional.of(etablissement));

        DecisionFinAnnee decision = decisionFinAnneeService.proposer(eleve, anneeScolaire.getId());

        assertThat(decision.getTypeDecision()).isEqualTo(TypeDecision.REDOUBLEMENT);
        assertThat(decision.getNiveauPropose()).isEqualTo(niveauActuel);
    }

    @Test
    void proposerPourClasse_devraitExclureLesElevesSortis_etIgnorerLesEchecsIndividuelsSansArreterLesAutres() {
        UUID classeId = UUID.randomUUID();

        Eleve eleveSorti = Eleve.builder().id(UUID.randomUUID()).matricule("SORTI-1").statutScolarite(StatutScolarite.SORTI).build();
        Eleve eleveSansBulletin = Eleve.builder().id(UUID.randomUUID()).matricule("SANS-BULLETIN").statutScolarite(StatutScolarite.ACTIF).build();
        Eleve eleveValide = Eleve.builder().id(UUID.randomUUID()).matricule("OK").statutScolarite(StatutScolarite.ACTIF).build();

        Inscription inscriptionSorti = Inscription.builder().eleve(eleveSorti).build();
        Inscription inscriptionSansBulletin = Inscription.builder().eleve(eleveSansBulletin).build();
        Classe classeValide = Classe.builder().id(UUID.randomUUID()).niveau(niveauActuel).build();
        Inscription inscriptionValide = Inscription.builder().eleve(eleveValide).classe(classeValide).build();

        when(inscriptionRepository.findAdmis(eq(classeId)))
                .thenReturn(List.of(inscriptionSorti, inscriptionSansBulletin, inscriptionValide));
        when(decisionFinAnneeRepository.findByEleveIdAndAnneeScolaireId(any(), eq(anneeScolaire.getId())))
                .thenReturn(Optional.empty());
        when(anneeScolaireRepository.findById(anneeScolaire.getId())).thenReturn(Optional.of(anneeScolaire));
        when(decisionFinAnneeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(eleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveSansBulletin.getId(), anneeScolaire.getId()))
                .thenReturn(Optional.empty());

        Periode periodeFinale = Periode.builder().id(UUID.randomUUID()).periodeFinale(true).build();
        Bulletin bulletin = Bulletin.builder().moyenneGenerale(new BigDecimal("8.00"))
                .statut(StatutBulletin.PUBLIE).dateGeneration(LocalDateTime.now()).build();
        Etablissement etablissement = Etablissement.builder().seuilPassage(new BigDecimal("10.00")).build();
        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveValide.getId(), anneeScolaire.getId()))
                .thenReturn(Optional.of(inscriptionValide));
        when(periodeRepository.findByAnneeScolaireIdAndPeriodeFinaleTrue(anneeScolaire.getId()))
                .thenReturn(Optional.of(periodeFinale));
        when(bulletinRepository.findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(eleveValide.getId(), periodeFinale.getId()))
                .thenReturn(Optional.of(bulletin));
        when(etablissementRepository.findById(any())).thenReturn(Optional.of(etablissement));

        var resultats = decisionFinAnneeService.proposerPourClasse(classeId, anneeScolaire.getId());

        assertThat(resultats.faites()).hasSize(1);
        assertThat(resultats.refus()).singleElement().satisfies(r -> assertThat(r.eleve()).isEqualTo(eleveSansBulletin));
        assertThat(resultats.faites().get(0).getEleve()).isEqualTo(eleveValide);
    }

    @Test
    void valider_devraitMettreEleveEnAttenteDePassage_pasEncoreActif_quandTypePassageEtNiveauFourni() {
        DecisionFinAnnee decision = DecisionFinAnnee.builder()
                .id(UUID.randomUUID())
                .eleve(eleve)
                .anneeScolaire(anneeScolaire)
                .typeDecision(TypeDecision.PASSAGE)
                .statut(StatutDecision.EN_ATTENTE)
                .dateProposition(LocalDate.now())
                .build();

        when(decisionFinAnneeRepository.findById(decision.getId())).thenReturn(Optional.of(decision));
        when(utilisateurRepository.findById(administrateur.getId())).thenReturn(Optional.of(administrateur));
        when(niveauRepository.findById(niveauSuperieur.getId())).thenReturn(Optional.of(niveauSuperieur));
        when(eleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(decisionFinAnneeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resultat = decisionFinAnneeService.valider(decision.getId(), administrateur.getId(), new ChoixConseilDto(niveauSuperieur.getId(), null, null, null, null, false));

        assertThat(resultat.getStatut()).isEqualTo(StatutDecision.VALIDEE);
        // Le passage n'est effectif qu'à la validation de la réinscription elle-même (InscriptionService) :
        // valider la décision seule ne doit PAS rendre l'élève actif.
        assertThat(eleve.getStatutScolarite()).isEqualTo(StatutScolarite.EN_ATTENTE_PASSAGE);
    }

    @Test
    void valider_devraitEchouer_siLePassageSauteUnNiveau() {
        Niveau niveauTroisiemeAnnee = Niveau.builder().id(UUID.randomUUID()).libelle("Troisième année").ordre(3).build();
        Classe classeActuelle = Classe.builder().id(UUID.randomUUID()).niveau(niveauActuel).build();
        Inscription inscriptionActuelle = Inscription.builder().eleve(eleve).classe(classeActuelle).build();

        DecisionFinAnnee decision = DecisionFinAnnee.builder()
                .id(UUID.randomUUID())
                .eleve(eleve)
                .anneeScolaire(anneeScolaire)
                .typeDecision(TypeDecision.PASSAGE)
                .statut(StatutDecision.EN_ATTENTE)
                .dateProposition(LocalDate.now())
                .build();

        when(decisionFinAnneeRepository.findById(decision.getId())).thenReturn(Optional.of(decision));
        when(utilisateurRepository.findById(administrateur.getId())).thenReturn(Optional.of(administrateur));
        when(niveauRepository.findById(niveauTroisiemeAnnee.getId())).thenReturn(Optional.of(niveauTroisiemeAnnee));
        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(Optional.of(inscriptionActuelle));

        assertThatThrownBy(() -> decisionFinAnneeService.valider(decision.getId(), administrateur.getId(), new ChoixConseilDto(niveauTroisiemeAnnee.getId(), null, null, null, null, false)))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("niveau immédiatement supérieur");
    }

    @Test
    void valider_devraitReussir_siLePassageMeneAuNiveauImmediatementSuperieur() {
        Classe classeActuelle = Classe.builder().id(UUID.randomUUID()).niveau(niveauActuel).build();
        Inscription inscriptionActuelle = Inscription.builder().eleve(eleve).classe(classeActuelle).build();

        DecisionFinAnnee decision = DecisionFinAnnee.builder()
                .id(UUID.randomUUID())
                .eleve(eleve)
                .anneeScolaire(anneeScolaire)
                .typeDecision(TypeDecision.PASSAGE)
                .statut(StatutDecision.EN_ATTENTE)
                .dateProposition(LocalDate.now())
                .build();

        when(decisionFinAnneeRepository.findById(decision.getId())).thenReturn(Optional.of(decision));
        when(utilisateurRepository.findById(administrateur.getId())).thenReturn(Optional.of(administrateur));
        when(niveauRepository.findById(niveauSuperieur.getId())).thenReturn(Optional.of(niveauSuperieur));
        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(Optional.of(inscriptionActuelle));
        when(eleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(decisionFinAnneeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resultat = decisionFinAnneeService.valider(decision.getId(), administrateur.getId(), new ChoixConseilDto(niveauSuperieur.getId(), null, null, null, null, false));

        assertThat(resultat.getStatut()).isEqualTo(StatutDecision.VALIDEE);
    }

    @Test
    void valider_devraitEchouer_siLEleveEstDejaSorti() {
        eleve.setStatutScolarite(StatutScolarite.SORTI);
        DecisionFinAnnee decision = DecisionFinAnnee.builder()
                .id(UUID.randomUUID())
                .eleve(eleve)
                .anneeScolaire(anneeScolaire)
                .typeDecision(TypeDecision.PASSAGE)
                .statut(StatutDecision.EN_ATTENTE)
                .dateProposition(LocalDate.now())
                .build();

        when(decisionFinAnneeRepository.findById(decision.getId())).thenReturn(Optional.of(decision));
        when(utilisateurRepository.findById(administrateur.getId())).thenReturn(Optional.of(administrateur));

        assertThatThrownBy(() -> decisionFinAnneeService.valider(decision.getId(), administrateur.getId(), new ChoixConseilDto(niveauSuperieur.getId(), null, null, null, null, false)))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("a déjà quitté l'établissement");
    }

    @Test
    void valider_devraitCreerAutomatiquementLeDossierDeReinscription_siUneClasseEstDisponible() {
        AnneeScolaire anneeSuivante = AnneeScolaire.builder().id(UUID.randomUUID()).build();
        Classe classeDisponible = Classe.builder().id(UUID.randomUUID()).nom("2nde A")
                .niveau(niveauSuperieur).anneeScolaire(anneeSuivante).effectifMax(30).build();

        DecisionFinAnnee decision = DecisionFinAnnee.builder()
                .id(UUID.randomUUID())
                .eleve(eleve)
                .anneeScolaire(anneeScolaire)
                .typeDecision(TypeDecision.PASSAGE)
                .statut(StatutDecision.EN_ATTENTE)
                .dateProposition(LocalDate.now())
                .build();

        when(decisionFinAnneeRepository.findById(decision.getId())).thenReturn(Optional.of(decision));
        when(utilisateurRepository.findById(administrateur.getId())).thenReturn(Optional.of(administrateur));
        when(niveauRepository.findById(niveauSuperieur.getId())).thenReturn(Optional.of(niveauSuperieur));
        when(eleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(decisionFinAnneeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(anneeScolaireRepository.findByStatutAndEtablissementId(eq(StatutAnneeScolaire.ACTIVE), any()))
                .thenReturn(Optional.of(anneeSuivante));
        when(inscriptionRepository.existsByEleveIdAndAnneeScolaireId(eleve.getId(), anneeSuivante.getId())).thenReturn(false);
        when(classeRepository.findByNiveauIdAndAnneeScolaireId(niveauSuperieur.getId(), anneeSuivante.getId()))
                .thenReturn(List.of(classeDisponible));
        when(inscriptionRepository.countByClasseIdAndEleveStatutScolariteNot(classeDisponible.getId(), StatutScolarite.SORTI)).thenReturn(5L);

        decisionFinAnneeService.valider(decision.getId(), administrateur.getId(), new ChoixConseilDto(niveauSuperieur.getId(), null, null, null, null, false));

        verify(inscriptionService).inscrire(eleve, classeDisponible, TypeInscription.REINSCRIPTION);
    }

    @Test
    void valider_neDevraitPasCreerDeDossier_siAucuneClasseDisponiblePourLeNiveau() {
        AnneeScolaire anneeSuivante = AnneeScolaire.builder().id(UUID.randomUUID()).build();

        DecisionFinAnnee decision = DecisionFinAnnee.builder()
                .id(UUID.randomUUID())
                .eleve(eleve)
                .anneeScolaire(anneeScolaire)
                .typeDecision(TypeDecision.PASSAGE)
                .statut(StatutDecision.EN_ATTENTE)
                .dateProposition(LocalDate.now())
                .build();

        when(decisionFinAnneeRepository.findById(decision.getId())).thenReturn(Optional.of(decision));
        when(utilisateurRepository.findById(administrateur.getId())).thenReturn(Optional.of(administrateur));
        when(niveauRepository.findById(niveauSuperieur.getId())).thenReturn(Optional.of(niveauSuperieur));
        when(eleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(decisionFinAnneeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(anneeScolaireRepository.findByStatutAndEtablissementId(eq(StatutAnneeScolaire.ACTIVE), any()))
                .thenReturn(Optional.of(anneeSuivante));
        when(inscriptionRepository.existsByEleveIdAndAnneeScolaireId(eleve.getId(), anneeSuivante.getId())).thenReturn(false);
        when(classeRepository.findByNiveauIdAndAnneeScolaireId(niveauSuperieur.getId(), anneeSuivante.getId()))
                .thenReturn(List.of());

        decisionFinAnneeService.valider(decision.getId(), administrateur.getId(), new ChoixConseilDto(niveauSuperieur.getId(), null, null, null, null, false));

        verify(inscriptionService, never()).inscrire(any(), any(), any());
    }

    @Test
    void valider_devraitEchouer_siNiveauValideIdManquant_pourPassageOuRedoublement() {
        DecisionFinAnnee decision = DecisionFinAnnee.builder()
                .id(UUID.randomUUID())
                .eleve(eleve)
                .anneeScolaire(anneeScolaire)
                .typeDecision(TypeDecision.PASSAGE)
                .statut(StatutDecision.EN_ATTENTE)
                .dateProposition(LocalDate.now())
                .build();

        when(decisionFinAnneeRepository.findById(decision.getId())).thenReturn(Optional.of(decision));
        when(utilisateurRepository.findById(administrateur.getId())).thenReturn(Optional.of(administrateur));

        assertThatThrownBy(() -> decisionFinAnneeService.valider(decision.getId(), administrateur.getId(), new ChoixConseilDto(null, null, null, null, null, false)))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("niveau validé");
    }

    @Test
    void valider_devraitChercherLAnneeActive_scopeeALEtablissementDeLaDecision() {
        UUID etablissementId = UUID.randomUUID();
        AnneeScolaire anneeSuivante = AnneeScolaire.builder().id(UUID.randomUUID()).build();

        DecisionFinAnnee decision = DecisionFinAnnee.builder()
                .id(UUID.randomUUID())
                .eleve(eleve)
                .anneeScolaire(anneeScolaire)
                .typeDecision(TypeDecision.PASSAGE)
                .statut(StatutDecision.EN_ATTENTE)
                .dateProposition(LocalDate.now())
                .build();
        decision.setEtablissementId(etablissementId);

        when(decisionFinAnneeRepository.findById(decision.getId())).thenReturn(Optional.of(decision));
        when(utilisateurRepository.findById(administrateur.getId())).thenReturn(Optional.of(administrateur));
        when(niveauRepository.findById(niveauSuperieur.getId())).thenReturn(Optional.of(niveauSuperieur));
        when(eleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(decisionFinAnneeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(anneeScolaireRepository.findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, etablissementId))
                .thenReturn(Optional.of(anneeSuivante));
        when(inscriptionRepository.existsByEleveIdAndAnneeScolaireId(eleve.getId(), anneeSuivante.getId())).thenReturn(false);
        when(classeRepository.findByNiveauIdAndAnneeScolaireId(niveauSuperieur.getId(), anneeSuivante.getId()))
                .thenReturn(List.of());

        decisionFinAnneeService.valider(decision.getId(), administrateur.getId(), new ChoixConseilDto(niveauSuperieur.getId(), null, null, null, null, false));

        verify(anneeScolaireRepository).findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, etablissementId);
    }

    @Test
    void valider_devraitEchouer_siDecisionDejaValidee() {
        DecisionFinAnnee decisionDejaValidee = DecisionFinAnnee.builder()
                .id(UUID.randomUUID())
                .eleve(eleve)
                .statut(StatutDecision.VALIDEE)
                .typeDecision(TypeDecision.PASSAGE)
                .build();

        when(decisionFinAnneeRepository.findById(decisionDejaValidee.getId())).thenReturn(Optional.of(decisionDejaValidee));

        assertThatThrownBy(() -> decisionFinAnneeService.valider(decisionDejaValidee.getId(), administrateur.getId(), new ChoixConseilDto(niveauSuperieur.getId(), null, null, null, null, false)))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà été validée");
    }
}
