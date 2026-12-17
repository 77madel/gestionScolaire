package com.gestionscolaire.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.JourSemaine;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.CreneauEdtRepository;
import com.gestionscolaire.service.impl.CreneauEdtServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Vérifie que la création d'un créneau est refusée en cas de conflit enseignant/salle/classe - cf. EDT-02. */
@ExtendWith(MockitoExtension.class)
class CreneauEdtServiceImplTest {

    @Mock
    private CreneauEdtRepository creneauEdtRepository;

    @Mock
    private AffectationEnseignantRepository affectationEnseignantRepository;

    @InjectMocks
    private CreneauEdtServiceImpl creneauEdtService;

    private CreneauEdt nouveauCreneau;

    @BeforeEach
    void setUp() {
        AnneeScolaire annee = AnneeScolaire.builder().id(UUID.randomUUID()).build();
        Classe classe = Classe.builder().id(UUID.randomUUID()).build();
        Enseignant enseignant = Enseignant.builder().id(UUID.randomUUID()).build();
        Salle salle = Salle.builder().id(UUID.randomUUID()).build();
        Matiere matiere = Matiere.builder().id(UUID.randomUUID()).build();

        nouveauCreneau = CreneauEdt.builder()
                .classe(classe)
                .matiere(matiere)
                .enseignant(enseignant)
                .salle(salle)
                .anneeScolaire(annee)
                .jourSemaine(JourSemaine.LUNDI)
                .heureDebut(LocalTime.of(8, 0))
                .heureFin(LocalTime.of(10, 0))
                .build();
    }

    /** Simule qu'une affectation existe déjà pour (enseignant, classe, matière, année) - sinon la création est refusée d'office. */
    private void simulerEnseignantAffecte() {
        when(affectationEnseignantRepository.findByEnseignantIdAndClasseIdAndMatiereIdAndAnneeScolaireId(any(), any(), any(), any()))
                .thenReturn(List.of(new AffectationEnseignant()));
    }

    @Test
    void creer_devraitReussir_siAucunConflit() {
        simulerEnseignantAffecte();
        when(creneauEdtRepository.findConflitsEnseignant(any(), any(), any(), any(), any(), any())).thenReturn(List.of());
        when(creneauEdtRepository.findConflitsSalle(any(), any(), any(), any(), any(), any())).thenReturn(List.of());
        when(creneauEdtRepository.findConflitsClasse(any(), any(), any(), any(), any(), any())).thenReturn(List.of());
        when(creneauEdtRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resultat = creneauEdtService.creer(nouveauCreneau);

        assertThat(resultat).isEqualTo(nouveauCreneau);
    }

    @Test
    void creer_devraitEchouer_siEnseignantNonAffecteACetteMatierePourCetteClasse() {
        when(affectationEnseignantRepository.findByEnseignantIdAndClasseIdAndMatiereIdAndAnneeScolaireId(any(), any(), any(), any()))
                .thenReturn(List.of());

        assertThatThrownBy(() -> creneauEdtService.creer(nouveauCreneau))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("n'est pas affecté à cette matière");
    }

    @Test
    void creer_devraitEchouer_siConflitEnseignant() {
        simulerEnseignantAffecte();
        when(creneauEdtRepository.findConflitsEnseignant(any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of(new CreneauEdt()));

        assertThatThrownBy(() -> creneauEdtService.creer(nouveauCreneau))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("enseignant a déjà cours");
    }

    @Test
    void creer_devraitEchouer_siConflitSalle() {
        simulerEnseignantAffecte();
        when(creneauEdtRepository.findConflitsEnseignant(any(), any(), any(), any(), any(), any())).thenReturn(List.of());
        when(creneauEdtRepository.findConflitsSalle(any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of(new CreneauEdt()));

        assertThatThrownBy(() -> creneauEdtService.creer(nouveauCreneau))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("salle est déjà occupée");
    }
}
