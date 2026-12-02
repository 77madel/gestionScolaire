package com.gestionscolaire.service;

import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.EnseignantServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Year;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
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
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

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

    @Test
    void creerAvecCompte_devraitCreerLeCompteEtLierLaFiche() {
        Enseignant enseignant = new Enseignant();
        enseignant.setNom("Diallo");
        enseignant.setPrenom("Awa");
        enseignant.setEmail("awa.diallo@test.fr");
        when(utilisateurRepository.existsByLogin("awa.diallo")).thenReturn(false);
        when(passwordEncoder.encode("Password123!")).thenReturn("hash");
        when(utilisateurRepository.save(any())).thenAnswer(inv -> {
            Utilisateur u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(enseignantRepository.count()).thenReturn(0L);
        when(enseignantRepository.existsByMatriculeEnseignant(any())).thenReturn(false);
        when(enseignantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Enseignant cree = enseignantService.creerAvecCompte(enseignant, "awa.diallo", "Password123!");

        assertThat(cree.getUtilisateur()).isNotNull();
        assertThat(cree.getUtilisateur().getRole()).isEqualTo(Role.ENSEIGNANT);
        assertThat(cree.getMatriculeEnseignant()).isEqualTo("ENS-" + Year.now().getValue() + "-001");
        verify(utilisateurRepository).save(any());
    }

    @Test
    void creerAvecCompte_devraitRefuser_siLoginDejaUtilise() {
        when(utilisateurRepository.existsByLogin("awa.diallo")).thenReturn(true);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> enseignantService.creerAvecCompte(new Enseignant(), "awa.diallo", "Password123!"))
                .isInstanceOf(com.gestionscolaire.exception.RegleGestionException.class);
    }

    @Test
    void update_neDevraitPasDelier_leCompteExistant_quandLeFormulaireNeLEnvoiePas() {
        UUID id = UUID.randomUUID();
        Utilisateur compteLie = new Utilisateur();
        compteLie.setId(UUID.randomUUID());
        Enseignant existant = new Enseignant();
        existant.setId(id);
        existant.setUtilisateur(compteLie);
        when(enseignantRepository.findById(id)).thenReturn(Optional.of(existant));
        when(enseignantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Enseignant miseAJour = new Enseignant();
        miseAJour.setNom("Diallo");
        miseAJour.setSpecialite("Physique-Chimie");

        Enseignant resultat = enseignantService.update(id, miseAJour);

        assertThat(resultat.getUtilisateur()).isEqualTo(compteLie);
    }
}
