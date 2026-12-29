package com.gestionscolaire.service;

import com.gestionscolaire.dto.BulletinGenerationNiveauResultatDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypeDecision;
import com.gestionscolaire.model.enums.TypeEvaluation;
import com.gestionscolaire.model.enums.TypeMessageFamille;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.BulletinServiceImpl;
import com.gestionscolaire.storage.StorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

/**
 * Vérifie que l'appréciation générale n'est saisissable que par le professeur principal, bulletin
 * non publié (NOT-04), ainsi que le détail des notes par matière et la reprise de la décision
 * de fin d'année sur le bulletin de la période finale (NOT-07).
 */
@ExtendWith(MockitoExtension.class)
class BulletinServiceImplTest {

    @Mock
    private BulletinRepository bulletinRepository;

    @Mock
    private BulletinMatiereRepository bulletinMatiereRepository;

    @Mock
    private ClasseRepository classeRepository;

    @Mock
    private EleveRepository eleveRepository;

    @Mock
    private PeriodeRepository periodeRepository;

    @Mock
    private MatiereNiveauRepository matiereNiveauRepository;

    @Mock
    private InscriptionRepository inscriptionRepository;

    @Mock
    private CreneauEdtRepository creneauEdtRepository;

    @Mock
    private NoteService noteService;

    @Mock
    private AbsenceService absenceService;

    @Mock
    private com.gestionscolaire.service.IncidentDisciplineService incidentDisciplineService;

    @Mock
    private EtablissementRepository etablissementRepository;

    @Mock
    private StorageService storageService;

    @Mock
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Mock
    private SecurityService securityService;

    @Mock
    private DecisionFinAnneeRepository decisionFinAnneeRepository;

    @Mock
    private com.gestionscolaire.messages.MessagesFamilles messagesFamilles;

    @Mock
    private com.gestionscolaire.repository.TuteurRepository tuteurRepository;

    /** Vraies règles par cycle (pas de mock) : le calcul testé est celui de production. */
    @org.mockito.Spy
    private com.gestionscolaire.regles.ReglesCycleResolver reglesCycleResolver = com.gestionscolaire.regles.ReglesCycleResolver.parDefaut();

    @InjectMocks
    private BulletinServiceImpl bulletinService;

    @AfterEach
    void nettoyerTenantContext() {
        TenantContext.clear();
    }

    private Bulletin construireBulletin(StatutBulletin statut) {
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        Bulletin bulletin = Bulletin.builder().classe(classe).statut(statut).build();
        bulletin.setId(UUID.randomUUID());
        return bulletin;
    }

    /** Prépare les mocks communs à genererBulletin, avec une seule matière et aucune donnée annexe. */
    private Matiere genererBulletinCommun(UUID eleveId, UUID classeId, UUID periodeId, boolean periodeFinale) {
        Eleve eleve = Eleve.builder().id(eleveId).matricule("E001").nom("Dupont").prenom("Jean").build();
        AnneeScolaire anneeScolaire = AnneeScolaire.builder().id(UUID.randomUUID()).build();
        Niveau niveau = Niveau.builder().id(UUID.randomUUID()).libelle("6e").ordre(1).build();
        Classe classe = Classe.builder().id(classeId).nom("6eA").niveau(niveau).anneeScolaire(anneeScolaire).build();
        Periode periode = Periode.builder().id(periodeId).libelle("Trimestre 1")
                .anneeScolaire(anneeScolaire).dateDebut(LocalDate.now().minusMonths(3)).dateFin(LocalDate.now())
                .dateLimiteSaisieNotes(LocalDate.now().plusDays(10)).periodeFinale(periodeFinale).build();
        Matiere matiere = Matiere.builder().id(UUID.randomUUID()).libelle("Mathématiques").build();
        MatiereNiveau matiereNiveau = MatiereNiveau.builder().id(UUID.randomUUID()).matiere(matiere).niveau(niveau)
                .coefficient(BigDecimal.ONE).build();

        when(eleveRepository.findById(eleveId)).thenReturn(Optional.of(eleve));
        when(classeRepository.findById(classeId)).thenReturn(Optional.of(classe));
        when(periodeRepository.findById(periodeId)).thenReturn(Optional.of(periode));
        when(etablissementRepository.findById(any())).thenReturn(Optional.empty());
        when(matiereNiveauRepository.findByNiveauIdAndFiliereIsNullAndEtablissementId(eq(niveau.getId()), any()))
                .thenReturn(List.of(matiereNiveau));
        when(absenceService.tauxAssiduiteSurPeriode(eq(eleveId), any(), any(), any(), any())).thenReturn(100.0);
        when(absenceService.compterNonJustifiees(eq(eleveId), any(), any())).thenReturn(0L);
        when(incidentDisciplineService.compterSurPeriode(eq(eleveId), eq(periodeId))).thenReturn(0L);
        org.mockito.Mockito.lenient().when(inscriptionRepository.findAdmis(eq(classeId), any()))
                .thenReturn(List.of());
        when(bulletinRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(storageService.sauvegarder(any(), any(), any())).thenReturn("bulletins/test.pdf");

        return matiere;
    }

    @Test
    void genererBulletin_devraitRemplirNotesDetail_avecLeDetailDesNotesIndividuelles() {
        UUID eleveId = UUID.randomUUID();
        UUID classeId = UUID.randomUUID();
        UUID periodeId = UUID.randomUUID();
        Matiere matiere = genererBulletinCommun(eleveId, classeId, periodeId, false);

        Evaluation devoir = Evaluation.builder().id(UUID.randomUUID()).typeEvaluation(TypeEvaluation.DEVOIR)
                .bareme(new BigDecimal("20.00")).coefficient(BigDecimal.ONE).build();
        Evaluation composition = Evaluation.builder().id(UUID.randomUUID()).typeEvaluation(TypeEvaluation.COMPOSITION)
                .bareme(new BigDecimal("20.00")).coefficient(BigDecimal.ONE).build();
        Note noteDevoir = Note.builder().id(UUID.randomUUID()).evaluation(devoir).valeur(new BigDecimal("15")).build();
        Note noteComposition = Note.builder().id(UUID.randomUUID()).evaluation(composition).valeur(new BigDecimal("17")).build();

        when(noteService.findByEleveMatierePeriode(eleveId, matiere.getId(), periodeId))
                .thenReturn(List.of(noteDevoir, noteComposition));
        when(noteService.moyenneMatiere(eleveId, matiere.getId(), periodeId)).thenReturn(new BigDecimal("16.00"));
        when(bulletinMatiereRepository.findByBulletinId(any())).thenReturn(List.of());

        bulletinService.genererBulletin(eleveId, classeId, periodeId);

        org.mockito.ArgumentCaptor<BulletinMatiere> captor = org.mockito.ArgumentCaptor.forClass(BulletinMatiere.class);
        org.mockito.Mockito.verify(bulletinMatiereRepository).save(captor.capture());
        assertThat(captor.getValue().getNotesDetail()).isEqualTo("Devoir : 15, Composition : 17");
    }

    @Test
    void genererBulletin_devraitRemplirDecisionConseilFinale_siPeriodeFinaleEtDecisionValidee() {
        UUID eleveId = UUID.randomUUID();
        UUID classeId = UUID.randomUUID();
        UUID periodeId = UUID.randomUUID();
        Matiere matiere = genererBulletinCommun(eleveId, classeId, periodeId, true);

        when(noteService.findByEleveMatierePeriode(eleveId, matiere.getId(), periodeId)).thenReturn(List.of());
        when(noteService.moyenneMatiere(eleveId, matiere.getId(), periodeId)).thenReturn(null);
        when(bulletinMatiereRepository.findByBulletinId(any())).thenReturn(List.of());

        Niveau niveauSuperieur = Niveau.builder().id(UUID.randomUUID()).libelle("5e").ordre(2).build();
        DecisionFinAnnee decision = DecisionFinAnnee.builder().id(UUID.randomUUID())
                .typeDecision(TypeDecision.PASSAGE).niveauValide(niveauSuperieur).statut(StatutDecision.VALIDEE).build();
        when(decisionFinAnneeRepository.findByEleveIdAndAnneeScolaireId(eq(eleveId), any()))
                .thenReturn(Optional.of(decision));

        Bulletin resultat = bulletinService.genererBulletin(eleveId, classeId, periodeId);

        assertThat(resultat.getDecisionConseilFinale()).isEqualTo("Passage en classe supérieure (5e)");
    }

    @Test
    void genererBulletin_neDevraitPasRemplirDecisionConseilFinale_siDecisionEncoreEnAttente() {
        UUID eleveId = UUID.randomUUID();
        UUID classeId = UUID.randomUUID();
        UUID periodeId = UUID.randomUUID();
        Matiere matiere = genererBulletinCommun(eleveId, classeId, periodeId, true);

        when(noteService.findByEleveMatierePeriode(eleveId, matiere.getId(), periodeId)).thenReturn(List.of());
        when(noteService.moyenneMatiere(eleveId, matiere.getId(), periodeId)).thenReturn(null);
        when(bulletinMatiereRepository.findByBulletinId(any())).thenReturn(List.of());

        DecisionFinAnnee decision = DecisionFinAnnee.builder().id(UUID.randomUUID())
                .typeDecision(TypeDecision.PASSAGE).statut(StatutDecision.EN_ATTENTE).build();
        when(decisionFinAnneeRepository.findByEleveIdAndAnneeScolaireId(eq(eleveId), any()))
                .thenReturn(Optional.of(decision));

        Bulletin resultat = bulletinService.genererBulletin(eleveId, classeId, periodeId);

        assertThat(resultat.getDecisionConseilFinale()).isNull();
        // Aucune note : la conduite seule ne donne ni moyenne ni rang.
        assertThat(resultat.getMoyenneGenerale()).isNull();
        assertThat(resultat.getRang()).isNull();
    }

    @Test
    void genererPourNiveau_devraitIsolerLesEchecsParClasse_sansArreterLesAutres() {
        UUID niveauId = UUID.randomUUID();
        UUID periodeId = UUID.randomUUID();
        AnneeScolaire anneeScolaire = AnneeScolaire.builder().id(UUID.randomUUID()).build();
        Periode periode = Periode.builder().id(periodeId).libelle("Trimestre 1").anneeScolaire(anneeScolaire)
                .dateDebut(LocalDate.now().minusMonths(1)).dateFin(LocalDate.now())
                .dateLimiteSaisieNotes(LocalDate.now().plusDays(5)).build();
        Classe classeOk = Classe.builder().id(UUID.randomUUID()).nom("6eA").anneeScolaire(anneeScolaire).build();
        Classe classeEnEchec = Classe.builder().id(UUID.randomUUID()).nom("6eB").anneeScolaire(anneeScolaire).build();

        when(periodeRepository.findById(periodeId)).thenReturn(Optional.of(periode));
        when(classeRepository.findByNiveauIdAndAnneeScolaireIdAndEtablissementId(eq(niveauId), eq(anneeScolaire.getId()), any()))
                .thenReturn(List.of(classeOk, classeEnEchec));
        when(inscriptionRepository.findAdmis(eq(classeOk.getId()), any()))
                .thenReturn(List.of());
        when(inscriptionRepository.findAdmis(eq(classeEnEchec.getId()), any()))
                .thenThrow(new RuntimeException("erreur simulée"));

        List<BulletinGenerationNiveauResultatDto> resultats = bulletinService.genererPourNiveau(niveauId, periodeId);

        assertThat(resultats).hasSize(2);
        assertThat(resultats.get(0).classeNom()).isEqualTo("6eA");
        assertThat(resultats.get(0).nombreGeneres()).isZero();
        assertThat(resultats.get(0).erreur()).isNull();
        assertThat(resultats.get(1).classeNom()).isEqualTo("6eB");
        assertThat(resultats.get(1).erreur()).isEqualTo("erreur simulée");
    }

    @Test
    void publier_devraitNotifierLesTuteurs_etPasserLeStatutAPublie() {
        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).nom("Dupont").prenom("Jean").matricule("E001").build();
        Periode periode = Periode.builder().id(UUID.randomUUID()).libelle("Trimestre 1").build();
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        Bulletin bulletin = Bulletin.builder().classe(classe).eleve(eleve).periode(periode).statut(StatutBulletin.BROUILLON).build();
        bulletin.setId(UUID.randomUUID());

        when(bulletinRepository.findById(bulletin.getId())).thenReturn(Optional.of(bulletin));
        when(bulletinRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Tuteur parent = Tuteur.builder().id(UUID.randomUUID()).build();
        when(tuteurRepository.findPourBulletins(eleve.getId())).thenReturn(List.of(parent));

        Bulletin resultat = bulletinService.publier(bulletin.getId());

        assertThat(resultat.getStatut()).isEqualTo(StatutBulletin.PUBLIE);
        org.mockito.Mockito.verify(messagesFamilles).envoyer(org.mockito.ArgumentMatchers.<com.gestionscolaire.messages.MessagesFamilles.Message>argThat(
                m -> m.type() == TypeMessageFamille.BULLETIN && m.tuteur() == parent && "Trimestre 1".equals(m.valeurs().get("periode"))));
    }

    @Test
    void findByElevePublies_devraitInterrogerLeRepositoryAvecLeStatutPublie() {
        UUID eleveId = UUID.randomUUID();
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 20);
        org.springframework.data.domain.Page<Bulletin> pageAttendue = org.springframework.data.domain.Page.empty();
        when(bulletinRepository.findDernieresVersionsPubliees(eq(eleveId), eq(StatutBulletin.PUBLIE), any(), eq(pageable)))
                .thenReturn(pageAttendue);

        org.springframework.data.domain.Page<Bulletin> resultat = bulletinService.findByElevePublies(eleveId, pageable);

        assertThat(resultat).isSameAs(pageAttendue);
    }

    @Test
    void saisirAppreciationGenerale_devraitEchouer_siBulletinDejaPublie() {
        Bulletin bulletin = construireBulletin(StatutBulletin.PUBLIE);
        when(bulletinRepository.findById(bulletin.getId())).thenReturn(Optional.of(bulletin));

        assertThatThrownBy(() -> bulletinService.saisirAppreciationGenerale(bulletin.getId(), "Conseil satisfait"))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà publié");
    }

    @Test
    void saisirAppreciationGenerale_devraitEchouer_siPasProfesseurPrincipal() {
        Bulletin bulletin = construireBulletin(StatutBulletin.BROUILLON);
        when(bulletinRepository.findById(bulletin.getId())).thenReturn(Optional.of(bulletin));
        doThrow(new AccessDeniedException("pas professeur principal"))
                .when(securityService).verifierProfesseurPrincipal(bulletin.getClasse());

        assertThatThrownBy(() -> bulletinService.saisirAppreciationGenerale(bulletin.getId(), "Conseil satisfait"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void saisirAppreciationGenerale_devraitReussir_siProfesseurPrincipalEtBulletinEnBrouillon() {
        Bulletin bulletin = construireBulletin(StatutBulletin.BROUILLON);
        when(bulletinRepository.findById(bulletin.getId())).thenReturn(Optional.of(bulletin));
        when(bulletinRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Bulletin resultat = bulletinService.saisirAppreciationGenerale(bulletin.getId(), "Conseil satisfait");

        assertThat(resultat.getAppreciationGenerale()).isEqualTo("Conseil satisfait");
    }

    @Test
    void restaurer_devraitRendreLeBulletinDeNouveauVisible() {
        UUID etablissementId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        TenantContext.set(etablissementId);
        Bulletin bulletin = construireBulletin(StatutBulletin.BROUILLON);
        bulletin.setId(id);
        bulletin.setEtablissementId(etablissementId);
        when(bulletinRepository.restaurer(id, etablissementId)).thenReturn(1);
        when(bulletinRepository.findById(id)).thenReturn(Optional.of(bulletin));

        Bulletin restaure = bulletinService.restaurer(id);

        assertThat(restaure.getId()).isEqualTo(id);
    }

    @Test
    void restaurer_devraitEchouer_siAucunBulletinNAEteModifie() {
        UUID etablissementId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        TenantContext.set(etablissementId);
        when(bulletinRepository.restaurer(id, etablissementId)).thenReturn(0);

        assertThatThrownBy(() -> bulletinService.restaurer(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
