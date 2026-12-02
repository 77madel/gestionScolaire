package com.gestionscolaire.service;

import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.EnseignantServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Year;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Le formulaire de création n'a plus de champ matricule (cf. docs/BUGS.md) - create() doit
 * toujours en générer un, jamais échouer faute de matricule fourni par le client.
 */
@ExtendWith(MockitoExtension.class)
class EnseignantServiceImplTest {

    @Mock
    private EnseignantRepository enseignantRepository;

    @Mock
    private SecurityService securityService;

    @InjectMocks
    private EnseignantServiceImpl enseignantService;

    @Test
    void create_devraitGenererUnMatricule_siAucunFourni() {
        Enseignant enseignant = new Enseignant();
        enseignant.setNom("Diallo");
        enseignant.setPrenom("Awa");
        when(enseignantRepository.count()).thenReturn(0L);
        when(enseignantRepository.existsByMatriculeEnseignant(any())).thenReturn(false);
        when(enseignantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Enseignant cree = enseignantService.create(enseignant);

        assertThat(cree.getMatriculeEnseignant()).isEqualTo("ENS-" + Year.now().getValue() + "-001");
    }

    @Test
    void create_neDevraitPasEcraser_unMatriculeDejaFourni() {
        Enseignant enseignant = new Enseignant();
        enseignant.setMatriculeEnseignant("ENS-PERSONNALISE");
        when(enseignantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Enseignant cree = enseignantService.create(enseignant);

        assertThat(cree.getMatriculeEnseignant()).isEqualTo("ENS-PERSONNALISE");
    }

    @Test
    void genererMatricule_devraitReessayer_siLeCandidatExisteDeja() {
        when(enseignantRepository.count()).thenReturn(0L);
        when(enseignantRepository.existsByMatriculeEnseignant(any())).thenReturn(true, false);

        String matricule = enseignantService.genererMatricule();

        assertThat(matricule).isEqualTo("ENS-" + Year.now().getValue() + "-001");
    }
}
