package com.gestionscolaire.examens;

import com.gestionscolaire.dto.PassageDtos.ChoixConseilDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResultatExamenManquantException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.ResultatExamenNational;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.ExamenNational;
import com.gestionscolaire.model.enums.MotifSortie;
import com.gestionscolaire.model.enums.ResultatExamen;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeDecision;
import com.gestionscolaire.regles.ExamensFinDeCycle;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.BulletinRepository;
import com.gestionscolaire.repository.CandidatureExamenRepository;
import com.gestionscolaire.repository.FiliereRepository;
import com.gestionscolaire.repository.ReglagePassageRepository;
import com.gestionscolaire.repository.SortieEleveRepository;
import com.gestionscolaire.service.SortieEleveService;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.DecisionFinAnneeRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.repository.ResultatExamenNationalRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.InscriptionService;
import com.gestionscolaire.service.impl.DecisionFinAnneeServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Étape 5 : en 9e et en Terminale, la décision de fin d'année suit le résultat au DEF ou au BAC.
 * Les règles et la détection de la classe d'examen sont les vraies ; seuls les dépôts sont simulés.
 */
@Tag("etape-5")
class FinAnneeExamenTest {

    private static final UUID ETABLISSEMENT = UUID.randomUUID();

    private final NiveauRepository niveauRepository = mock(NiveauRepository.class);
    private final InscriptionRepository inscriptionRepository = mock(InscriptionRepository.class);
    private final AnneeScolaireRepository anneeScolaireRepository = mock(AnneeScolaireRepository.class);
    private final DecisionFinAnneeRepository decisionRepository = mock(DecisionFinAnneeRepository.class);
    private final UtilisateurRepository utilisateurRepository = mock(UtilisateurRepository.class);
    private final ResultatExamenNationalRepository resultatRepository = mock(ResultatExamenNationalRepository.class);
    private final ReglesCycleResolver resolver = ReglesCycleResolver.parDefaut();

    private final DecisionFinAnneeServiceImpl service = new DecisionFinAnneeServiceImpl(decisionRepository, niveauRepository,
            mock(EleveRepository.class), anneeScolaireRepository, utilisateurRepository, inscriptionRepository,
            mock(PeriodeRepository.class), mock(BulletinRepository.class), mock(EtablissementRepository.class),
            mock(ClasseRepository.class), mock(InscriptionService.class), mock(SecurityService.class), resolver,
            new ExamensFinDeCycle(resolver, niveauRepository), resultatRepository,
            mock(CandidatureExamenRepository.class), mock(ReglagePassageRepository.class), mock(FiliereRepository.class), mock(SortieEleveService.class), mock(SortieEleveRepository.class));

    private final AnneeScolaire annee = AnneeScolaire.builder().id(UUID.randomUUID()).build();
    private final Niveau neuvieme = Niveau.builder().id(UUID.randomUUID()).libelle("9e année").ordre(9).cycle(Cycle.FONDAMENTAL_2).build();
    private final Niveau dixieme = Niveau.builder().id(UUID.randomUUID()).libelle("10e année").ordre(10).cycle(Cycle.SECONDAIRE).build();
    private final Niveau terminale = Niveau.builder().id(UUID.randomUUID()).libelle("Terminale").ordre(12).cycle(Cycle.SECONDAIRE).build();
    private Eleve eleve;

    @BeforeEach
    void preparer() {
        TenantContext.set(ETABLISSEMENT);
        eleve = Eleve.builder().id(UUID.randomUUID()).matricule("MAT-1").statutScolarite(StatutScolarite.ACTIF).build();
        when(anneeScolaireRepository.findById(annee.getId())).thenReturn(Optional.of(annee));
        when(decisionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        // 9e et Terminale sont les derniers niveaux de leur cycle.
        when(niveauRepository.existsByCycleAndOrdreGreaterThanAndEtablissementId(any(), anyInt(), eq(ETABLISSEMENT))).thenReturn(false);
    }

    @AfterEach
    void nettoyer() {
        TenantContext.clear();
    }

    private void inscritEn(Niveau niveau) {
        Classe classe = Classe.builder().id(UUID.randomUUID()).nom(niveau.getLibelle() + " A").niveau(niveau).build();
        when(inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), annee.getId()))
                .thenReturn(Optional.of(Inscription.builder().eleve(eleve).classe(classe).anneeScolaire(annee).build()));
    }

    private void resultat(ExamenNational examen, ResultatExamen resultat) {
        when(resultatRepository.findByEleveIdAndAnneeScolaireIdAndExamen(eleve.getId(), annee.getId(), examen))
                .thenReturn(Optional.of(ResultatExamenNational.builder().examen(examen).resultat(resultat).build()));
    }

    private void niveauSuivant(Niveau niveau, Niveau suivant) {
        when(niveauRepository.findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(niveau.getOrdre(), ETABLISSEMENT))
                .thenReturn(Optional.ofNullable(suivant));
    }

    @Test
    void neuviemeSansResultatDefNePeutPasEtreProposee() {
        inscritEn(neuvieme);
        assertThatThrownBy(() -> service.proposer(eleve, annee.getId()))
                .isInstanceOf(ResultatExamenManquantException.class)
                .hasMessageContaining("DEF");
    }

    @Test
    void admisAuDefDansUnGroupeScolaireProposeLa10e() {
        inscritEn(neuvieme);
        resultat(ExamenNational.DEF, ResultatExamen.ADMIS);
        niveauSuivant(neuvieme, dixieme);
        DecisionFinAnnee decision = service.proposer(eleve, annee.getId());
        assertThat(decision.getTypeDecision()).isEqualTo(TypeDecision.PASSAGE);
        assertThat(decision.getNiveauPropose()).isEqualTo(dixieme);
    }

    @Test
    void admisAuDefDansUnFondamentalSeulDonneUneSortieOrienteeVersLeLycee() {
        inscritEn(neuvieme);
        resultat(ExamenNational.DEF, ResultatExamen.ADMIS);
        niveauSuivant(neuvieme, null);
        DecisionFinAnnee decision = service.proposer(eleve, annee.getId());
        assertThat(decision.getTypeDecision()).isEqualTo(TypeDecision.SORTIE);
        assertThat(decision.getMotifSortie()).isEqualTo(MotifSortie.ORIENTE_LYCEE);
    }

    @Test
    void ajourneAuDefRedoubleLa9e() {
        inscritEn(neuvieme);
        resultat(ExamenNational.DEF, ResultatExamen.AJOURNE);
        DecisionFinAnnee decision = service.proposer(eleve, annee.getId());
        assertThat(decision.getTypeDecision()).isEqualTo(TypeDecision.REDOUBLEMENT);
        assertThat(decision.getNiveauPropose()).isEqualTo(neuvieme);
    }

    @Test
    void admisAuBacDonneUneSortieDiplome() {
        inscritEn(terminale);
        resultat(ExamenNational.BAC, ResultatExamen.ADMIS);
        niveauSuivant(terminale, null);
        DecisionFinAnnee decision = service.proposer(eleve, annee.getId());
        assertThat(decision.getTypeDecision()).isEqualTo(TypeDecision.SORTIE);
        assertThat(decision.getMotifSortie()).isEqualTo(MotifSortie.DIPLOME);
    }

    @Test
    void unPassageDe9eEn10eNePeutPasEtreValideSansDef() {
        inscritEn(neuvieme);
        DecisionFinAnnee forcee = DecisionFinAnnee.builder().id(UUID.randomUUID()).eleve(eleve).anneeScolaire(annee)
                .typeDecision(TypeDecision.PASSAGE).niveauPropose(dixieme).statut(StatutDecision.EN_ATTENTE).build();
        when(decisionRepository.findById(forcee.getId())).thenReturn(Optional.of(forcee));
        UUID admin = UUID.randomUUID();
        when(utilisateurRepository.findById(admin)).thenReturn(Optional.of(new Utilisateur()));

        assertThatThrownBy(() -> service.valider(forcee.getId(), admin, new ChoixConseilDto(dixieme.getId(), null, null, null, null, false)))
                .isInstanceOf(ResultatExamenManquantException.class);

        resultat(ExamenNational.DEF, ResultatExamen.AJOURNE);
        assertThatThrownBy(() -> service.valider(forcee.getId(), admin, new ChoixConseilDto(dixieme.getId(), null, null, null, null, false)))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("ajourné au DEF");
    }

    @Test
    void uneClasseQuiNEstPasLaDerniereDuCycleNePasseAucunExamen() {
        when(niveauRepository.existsByCycleAndOrdreGreaterThanAndEtablissementId(Cycle.SECONDAIRE, 10, ETABLISSEMENT)).thenReturn(true);
        assertThat(new ExamensFinDeCycle(resolver, niveauRepository).examenPour(dixieme, ETABLISSEMENT)).isEmpty();
        assertThat(new ExamensFinDeCycle(resolver, niveauRepository).examenPour(terminale, ETABLISSEMENT)).contains(ExamenNational.BAC);
        Niveau sixieme = Niveau.builder().libelle("6e année").ordre(6).cycle(Cycle.FONDAMENTAL_1).build();
        assertThat(new ExamensFinDeCycle(resolver, niveauRepository).examenPour(sixieme, ETABLISSEMENT)).isEmpty();
    }
}
