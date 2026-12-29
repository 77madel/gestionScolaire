package com.gestionscolaire.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.TuteurServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Le compte parent (rôle PARENT) n'est créé que si un e-mail est fourni, et les identifiants ne
 * doivent être envoyés qu'une fois le Tuteur lui-même sauvegardé avec succès - sinon un échec de
 * cette sauvegarde annule le compte déjà créé alors que le parent a déjà reçu des identifiants
 * pour un compte qui, finalement, n'existe pas (cf. règle de gestion sur l'ordre des opérations).
 */
@ExtendWith(MockitoExtension.class)
class TuteurServiceImplTest {

    @Mock
    private TuteurRepository tuteurRepository;

    @Mock
    private EleveRepository eleveRepository;

    @Mock
    private SecurityService securityService;

    @Mock
    private UtilisateurService utilisateurService;

    @Mock
    private com.gestionscolaire.repository.UtilisateurRepository utilisateurRepository;

    @InjectMocks
    private TuteurServiceImpl tuteurService;

    private Tuteur tuteurAvecEmail() {
        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).build();
        return Tuteur.builder()
                .eleve(eleve).nom("Diallo").prenom("Fatou").lienParente("Mère")
                .telephone("0102030405").email("fatou.diallo@test.fr").build();
    }

    @Test
    void create_devraitEnvoyerLesIdentifiants_siToutReussit() {
        Tuteur tuteur = tuteurAvecEmail();
        when(utilisateurService.genererLoginUnique(any(), any())).thenReturn("fdiallo");
        when(utilisateurService.genererCompteSansEnvoi(any())).thenAnswer(inv -> {
            Utilisateur u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            u.setRole(Role.PARENT);
            return new CompteGenere(u);
        });
        when(tuteurRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        Tuteur cree = tuteurService.create(tuteur);

        assertThat(cree.getUtilisateur()).isNotNull();
        assertThat(cree.getUtilisateur().getRole()).isEqualTo(Role.PARENT);
        verify(utilisateurService).envoyerIdentifiants(cree.getUtilisateur());
    }

    @Test
    void create_neDevraitPasCreerDeCompte_siAucunEmailFourni() {
        Tuteur tuteur = tuteurAvecEmail();
        tuteur.setEmail(null);
        when(tuteurRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        Tuteur cree = tuteurService.create(tuteur);

        assertThat(cree.getUtilisateur()).isNull();
        verify(utilisateurService, never()).genererCompteSansEnvoi(any());
        verify(utilisateurService, never()).envoyerIdentifiants(any());
    }

    @Test
    void create_neDevraitJamaisEnvoyerLesIdentifiants_siLaSauvegardeDuTuteurEchoue() {
        Tuteur tuteur = tuteurAvecEmail();
        when(utilisateurService.genererLoginUnique(any(), any())).thenReturn("fdiallo");
        when(utilisateurService.genererCompteSansEnvoi(any())).thenAnswer(inv -> {
            Utilisateur u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            u.setRole(Role.PARENT);
            return new CompteGenere(u);
        });
        when(tuteurRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("contrainte violée"));

        assertThatThrownBy(() -> tuteurService.create(tuteur))
                .isInstanceOf(DataIntegrityViolationException.class);

        verify(utilisateurService, never()).envoyerIdentifiants(any());
    }
}
