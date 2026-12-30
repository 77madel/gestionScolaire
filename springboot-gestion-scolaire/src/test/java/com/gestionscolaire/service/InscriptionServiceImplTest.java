package com.gestionscolaire.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeInscription;
import com.gestionscolaire.repository.DecisionFinAnneeRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.InscriptionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Vérifie la règle de gestion centrale : un élève ne peut avoir qu'une seule
 * inscription active par année scolaire. Vérifie aussi qu'un passage/redoublement
 * ne devient effectif (statut final de l'élève) qu'à la validation de la réinscription.
 */
@ExtendWith(MockitoExtension.class)
class InscriptionServiceImplTest {

    @Mock
    private InscriptionRepository inscriptionRepository;
    @Mock
    private DecisionFinAnneeRepository decisionFinAnneeRepository;
    @Mock
    private SecurityService securityService;

    @Mock
    private AuteurCourant auteurCourant;

    @InjectMocks
    private InscriptionServiceImpl inscriptionService;

    private Eleve eleve;
    private Classe classe;
    private AnneeScolaire anneeScolaire;

    @BeforeEach
    void setUp() {
        anneeScolaire = AnneeScolaire.builder().id(UUID.randomUUID()).libelle("2025-2026").build();
        eleve = Eleve.builder().id(UUID.randomUUID()).matricule("2026-00001").build();
        classe = Classe.builder().id(UUID.randomUUID()).anneeScolaire(anneeScolaire).build();
    }

    @Test
    void inscrire_devraitReussir_siAucuneInscriptionExistanteCetteAnnee() {
        when(inscriptionRepository.existsByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(false);
        when(inscriptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resultat = inscriptionService.inscrire(eleve, classe, TypeInscription.NOUVELLE);

        assertThat(resultat).isNotNull();
        assertThat(resultat.getEleve()).isEqualTo(eleve);
        assertThat(resultat.getClasse()).isEqualTo(classe);
    }

    @Test
    void inscrire_devraitEchouer_siInscriptionDejaExistanteCetteAnnee() {
        when(inscriptionRepository.existsByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(true);

        assertThatThrownBy(() -> inscriptionService.inscrire(eleve, classe, TypeInscription.REINSCRIPTION))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà une inscription active");
    }

    @Test
    void inscrire_devraitEchouer_siRedoublementSansAucunHistoriqueDinscription() {
        when(inscriptionRepository.existsByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(false);
        when(inscriptionRepository.existsByEleveId(eleve.getId())).thenReturn(false);

        assertThatThrownBy(() -> inscriptionService.inscrire(eleve, classe, TypeInscription.REDOUBLEMENT))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("aucun historique d'inscription");
    }

    @Test
    void inscrire_devraitReussir_siRedoublementAvecHistoriqueDinscription() {
        when(inscriptionRepository.existsByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaire.getId()))
                .thenReturn(false);
        when(inscriptionRepository.existsByEleveId(eleve.getId())).thenReturn(true);
        when(decisionFinAnneeRepository.findTopByEleveIdAndStatutOrderByDateValidationDesc(eq(eleve.getId()), any()))
                .thenReturn(Optional.empty());
        when(inscriptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resultat = inscriptionService.inscrire(eleve, classe, TypeInscription.REDOUBLEMENT);

        assertThat(resultat.getType()).isEqualTo(TypeInscription.REDOUBLEMENT);
    }

    @Test
    void validerInscription_devraitRendreEleveActif_siTypeNonRedoublement() {
        Inscription inscription = Inscription.builder().id(UUID.randomUUID()).eleve(eleve).classe(classe)
                .type(TypeInscription.REINSCRIPTION).statut(StatutDossier.EN_ATTENTE).build();
        when(inscriptionRepository.findById(inscription.getId())).thenReturn(Optional.of(inscription));
        when(inscriptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resultat = inscriptionService.validerInscription(inscription.getId());

        assertThat(resultat.getStatut()).isEqualTo(StatutDossier.VALIDE);
        assertThat(eleve.getStatutScolarite()).isEqualTo(StatutScolarite.ACTIF);
    }

    @Test
    void validerInscription_devraitRendreEleveRedoublant_siTypeRedoublement() {
        Inscription inscription = Inscription.builder().id(UUID.randomUUID()).eleve(eleve).classe(classe)
                .type(TypeInscription.REDOUBLEMENT).statut(StatutDossier.EN_ATTENTE).build();
        when(inscriptionRepository.findById(inscription.getId())).thenReturn(Optional.of(inscription));
        when(inscriptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        inscriptionService.validerInscription(inscription.getId());

        assertThat(eleve.getStatutScolarite()).isEqualTo(StatutScolarite.REDOUBLANT);
    }
}
