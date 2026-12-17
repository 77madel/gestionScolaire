package com.gestionscolaire.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Matiere;
import com.gestionscolaire.model.MatiereNiveau;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.MatiereNiveauRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.AffectationEnseignantServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Le contrôle "déjà affecté" ne porte que sur le couple (enseignant, classe, matière) : deux
 * enseignants différents pouvaient donc chacun être affectés à la même classe/matière sans qu'aucun
 * garde-fou ne plafonne le volume horaire total au volume prévu (MatiereNiveau.volumeHoraireHebdo).
 */
@ExtendWith(MockitoExtension.class)
class AffectationEnseignantServiceImplTest {

    @Mock
    private AffectationEnseignantRepository affectationEnseignantRepository;

    @Mock
    private ClasseRepository classeRepository;

    @Mock
    private MatiereNiveauRepository matiereNiveauRepository;

    @Mock
    private SecurityService securityService;

    @InjectMocks
    private AffectationEnseignantServiceImpl affectationEnseignantService;

    private Classe classeAvecNiveau(UUID classeId, UUID niveauId) {
        Niveau niveau = new Niveau();
        niveau.setId(niveauId);
        Classe classe = new Classe();
        classe.setId(classeId);
        classe.setNiveau(niveau);
        return classe;
    }

    private AffectationEnseignant nouvelleAffectation(UUID classeId, UUID matiereId, UUID anneeScolaireId,
                                                        UUID enseignantId, BigDecimal volumeHoraire) {
        Classe classe = new Classe();
        classe.setId(classeId);
        Matiere matiere = new Matiere();
        matiere.setId(matiereId);
        AnneeScolaire anneeScolaire = new AnneeScolaire();
        anneeScolaire.setId(anneeScolaireId);
        Enseignant enseignant = new Enseignant();
        enseignant.setId(enseignantId);

        AffectationEnseignant affectation = new AffectationEnseignant();
        affectation.setClasse(classe);
        affectation.setMatiere(matiere);
        affectation.setAnneeScolaire(anneeScolaire);
        affectation.setEnseignant(enseignant);
        affectation.setVolumeHoraire(volumeHoraire);
        return affectation;
    }

    @Test
    void affecter_devraitRejeter_siLeVolumeHoraireTotalDepasseLeVolumePrevuPourUnAutreEnseignant() {
        UUID classeId = UUID.randomUUID();
        UUID matiereId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        UUID niveauId = UUID.randomUUID();

        AffectationEnseignant nouvelle = nouvelleAffectation(classeId, matiereId, anneeScolaireId, UUID.randomUUID(), new BigDecimal("2.0"));
        AffectationEnseignant existante = nouvelleAffectation(classeId, matiereId, anneeScolaireId, UUID.randomUUID(), new BigDecimal("5.0"));

        MatiereNiveau matiereNiveau = new MatiereNiveau();
        matiereNiveau.setVolumeHoraireHebdo(new BigDecimal("5.0"));

        when(affectationEnseignantRepository.findByEnseignantIdAndClasseIdAndMatiereIdAndAnneeScolaireId(any(), any(), any(), any()))
                .thenReturn(List.of());
        when(classeRepository.findById(classeId)).thenReturn(Optional.of(classeAvecNiveau(classeId, niveauId)));
        when(matiereNiveauRepository.findByMatiereIdAndNiveauIdAndFiliereId(matiereId, niveauId, null))
                .thenReturn(Optional.of(matiereNiveau));
        when(affectationEnseignantRepository.findByClasseIdAndMatiereIdAndAnneeScolaireId(classeId, matiereId, anneeScolaireId))
                .thenReturn(List.of(existante));

        assertThatThrownBy(() -> affectationEnseignantService.affecter(nouvelle))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("7.0")
                .hasMessageContaining("5.0");
    }

    @Test
    void affecter_devraitAccepter_siLeVolumeHoraireTotalResteDansLaLimitePrevue() {
        UUID classeId = UUID.randomUUID();
        UUID matiereId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        UUID niveauId = UUID.randomUUID();

        AffectationEnseignant nouvelle = nouvelleAffectation(classeId, matiereId, anneeScolaireId, UUID.randomUUID(), new BigDecimal("2.0"));
        AffectationEnseignant existante = nouvelleAffectation(classeId, matiereId, anneeScolaireId, UUID.randomUUID(), new BigDecimal("2.0"));

        MatiereNiveau matiereNiveau = new MatiereNiveau();
        matiereNiveau.setVolumeHoraireHebdo(new BigDecimal("5.0"));

        when(affectationEnseignantRepository.findByEnseignantIdAndClasseIdAndMatiereIdAndAnneeScolaireId(any(), any(), any(), any()))
                .thenReturn(List.of());
        when(classeRepository.findById(classeId)).thenReturn(Optional.of(classeAvecNiveau(classeId, niveauId)));
        when(matiereNiveauRepository.findByMatiereIdAndNiveauIdAndFiliereId(matiereId, niveauId, null))
                .thenReturn(Optional.of(matiereNiveau));
        when(affectationEnseignantRepository.findByClasseIdAndMatiereIdAndAnneeScolaireId(classeId, matiereId, anneeScolaireId))
                .thenReturn(List.of(existante));
        when(affectationEnseignantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AffectationEnseignant resultat = affectationEnseignantService.affecter(nouvelle);

        assertThat(resultat).isSameAs(nouvelle);
    }
}
