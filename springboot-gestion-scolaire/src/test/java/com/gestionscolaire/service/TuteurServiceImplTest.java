package com.gestionscolaire.service;

import com.gestionscolaire.dto.TuteurDto;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EleveTuteurRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.TuteurServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;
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
    private EleveTuteurRepository lienRepository;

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

    private TuteurDto tuteur(String email, StatutDossier dossier) {
        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).nom("Diallo").prenom("Awa").statutDossier(dossier).build();
        when(eleveRepository.findById(eleve.getId())).thenReturn(Optional.of(eleve));
        return new TuteurDto(null, eleve.getId(), "Diallo", "Fatou", "Mère", "0102030405", email, null, false,
                null, null, null, null, null, null, null, null, null, null, null);
    }

    private void compteGenere() {
        when(utilisateurService.genererLoginUnique(any(), any())).thenReturn("fdiallo");
        when(utilisateurService.genererCompteSansEnvoi(any())).thenAnswer(inv -> {
            Utilisateur u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return new CompteGenere(u);
        });
    }

    @Test
    void create_devraitEnvoyerLesIdentifiants_siLEleveEstAdmis() {
        TuteurDto tuteur = tuteur("fatou.diallo@test.fr", StatutDossier.VALIDE);
        compteGenere();
        when(tuteurRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(lienRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        tuteurService.create(tuteur);

        ArgumentCaptor<Utilisateur> compte = ArgumentCaptor.forClass(Utilisateur.class);
        verify(utilisateurService).envoyerIdentifiants(compte.capture());
        assertThat(compte.getValue().getRole()).isEqualTo(Role.PARENT);
    }

    @Test
    void create_neDevraitPasCreerDeCompte_tantQueLInscriptionNEstPasValidee() {
        TuteurDto tuteur = tuteur("fatou.diallo@test.fr", StatutDossier.EN_ATTENTE);
        when(tuteurRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(lienRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(tuteurService.create(tuteur).utilisateurId()).isNull();
        verify(utilisateurService, never()).genererCompteSansEnvoi(any());
    }

    @Test
    void create_neDevraitPasCreerDeCompte_siAucunEmailFourni() {
        TuteurDto tuteur = tuteur(null, StatutDossier.VALIDE);
        when(tuteurRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(lienRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(tuteurService.create(tuteur).utilisateurId()).isNull();
        verify(utilisateurService, never()).genererCompteSansEnvoi(any());
        verify(utilisateurService, never()).envoyerIdentifiants(any());
    }

    @Test
    void create_neDevraitJamaisEnvoyerLesIdentifiants_siLaSauvegardeDuTuteurEchoue() {
        TuteurDto tuteur = tuteur("fatou.diallo@test.fr", StatutDossier.VALIDE);
        compteGenere();
        when(tuteurRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("contrainte violée"));

        assertThatThrownBy(() -> tuteurService.create(tuteur))
                .isInstanceOf(DataIntegrityViolationException.class);

        verify(utilisateurService, never()).envoyerIdentifiants(any());
    }
}
