package com.gestionscolaire.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.EleveServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Création d'élève : un e-mail fourni crée son compte (rôle ELEVE) et lui envoie ses identifiants. */
@ExtendWith(MockitoExtension.class)
class EleveCompteTest {

    @Mock private EleveRepository eleveRepository;
    @Mock private UtilisateurRepository utilisateurRepository;
    @Mock private UtilisateurService utilisateurService;
    @Mock private SecurityService securityService;

    @InjectMocks
    private EleveServiceImpl service;

    private Eleve eleve() {
        Eleve e = new Eleve();
        e.setMatricule("E-001");
        e.setNom("Traoré");
        e.setPrenom("Awa");
        return e;
    }

    @Test
    void avecUnEmailLeCompteEstCreeEtLesIdentifiantsEnvoyesApresLEnregistrement() {
        when(utilisateurService.genererLoginUnique("Awa", "Traoré")).thenReturn("awa.traore");
        when(utilisateurService.genererCompteSansEnvoi(any())).thenAnswer(inv -> new CompteGenere(inv.getArgument(0), "Provisoire1!"));
        when(eleveRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        Eleve cree = service.create(eleve(), " awa@ecole.ml ");

        ArgumentCaptor<Utilisateur> compte = ArgumentCaptor.forClass(Utilisateur.class);
        verify(utilisateurService).genererCompteSansEnvoi(compte.capture());
        assertThat(compte.getValue().getRole()).isEqualTo(Role.ELEVE);
        assertThat(compte.getValue().getEmail()).isEqualTo("awa@ecole.ml");
        assertThat(compte.getValue().getLogin()).isEqualTo("awa.traore");
        assertThat(cree.getUtilisateur()).isSameAs(compte.getValue());
        InOrder ordre = inOrder(eleveRepository, utilisateurService);
        ordre.verify(eleveRepository).saveAndFlush(any());
        ordre.verify(utilisateurService).envoyerIdentifiants(compte.getValue(), "Provisoire1!");
    }

    @Test
    void sansEmailAucunCompteNEstCree() {
        when(eleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service.create(eleve(), "  ");
        verify(utilisateurService, never()).genererCompteSansEnvoi(any());
        verify(utilisateurService, never()).envoyerIdentifiants(any(), any());
    }

    @Test
    void modifierLaFicheNeDetachePasLElèveDeSonCompte() {
        UUID id = UUID.randomUUID();
        Utilisateur compte = Utilisateur.builder().id(UUID.randomUUID()).email("awa@ecole.ml").role(Role.ELEVE).build();
        Eleve existant = eleve();
        existant.setUtilisateur(compte);
        when(eleveRepository.findById(id)).thenReturn(Optional.of(existant));
        when(eleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Eleve modifie = service.update(id, eleve(), null);

        assertThat(modifie.getUtilisateur()).isSameAs(compte);
        verify(utilisateurService, never()).genererCompteSansEnvoi(any());
    }
}
