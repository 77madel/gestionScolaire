package com.gestionscolaire.service;

import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Matiere;
import com.gestionscolaire.model.BulletinMatiere;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.repository.BulletinMatiereRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.BulletinMatiereServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

/** Vérifie que l'appréciation de matière n'est saisissable que par l'enseignant affecté, bulletin non publié - cf. NOT-04. */
@ExtendWith(MockitoExtension.class)
class BulletinMatiereServiceImplTest {

    @Mock
    private BulletinMatiereRepository bulletinMatiereRepository;

    @Mock
    private SecurityService securityService;

    @InjectMocks
    private BulletinMatiereServiceImpl bulletinMatiereService;

    private BulletinMatiere construireLigne(StatutBulletin statut) {
        Classe classe = new Classe();
        classe.setId(UUID.randomUUID());
        Matiere matiere = new Matiere();
        matiere.setId(UUID.randomUUID());
        Bulletin bulletin = Bulletin.builder().classe(classe).statut(statut).build();
        BulletinMatiere ligne = BulletinMatiere.builder().bulletin(bulletin).matiere(matiere).build();
        ligne.setId(UUID.randomUUID());
        return ligne;
    }

    @Test
    void saisirAppreciation_devraitEchouer_siBulletinDejaPublie() {
        BulletinMatiere ligne = construireLigne(StatutBulletin.PUBLIE);
        when(bulletinMatiereRepository.findById(ligne.getId())).thenReturn(Optional.of(ligne));

        assertThatThrownBy(() -> bulletinMatiereService.saisirAppreciation(ligne.getId(), "Bon trimestre"))
                .hasMessageContaining("déjà publié");
    }

    @Test
    void saisirAppreciation_devraitEchouer_siEnseignantNonAffecte() {
        BulletinMatiere ligne = construireLigne(StatutBulletin.BROUILLON);
        when(bulletinMatiereRepository.findById(ligne.getId())).thenReturn(Optional.of(ligne));
        doThrow(new AccessDeniedException("non affecté")).when(securityService)
                .verifierEnseignantAffecte(eq(ligne.getBulletin().getClasse().getId()), eq(ligne.getMatiere().getId()));

        assertThatThrownBy(() -> bulletinMatiereService.saisirAppreciation(ligne.getId(), "Bon trimestre"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void saisirAppreciation_devraitReussir_siEnseignantAffecteEtBulletinEnBrouillon() {
        BulletinMatiere ligne = construireLigne(StatutBulletin.BROUILLON);
        when(bulletinMatiereRepository.findById(ligne.getId())).thenReturn(Optional.of(ligne));
        when(bulletinMatiereRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        BulletinMatiere resultat = bulletinMatiereService.saisirAppreciation(ligne.getId(), "Bon trimestre");

        assertThat(resultat.getAppreciationMatiere()).isEqualTo("Bon trimestre");
    }
}
