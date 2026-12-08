package com.gestionscolaire.security;

import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.BulletinRepository;
import com.gestionscolaire.repository.CarteEleveRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Vérifie qu'un compte ÉLÈVE/PARENT ne peut jamais consulter un bulletin encore BROUILLON, même
 * le sien, et que le personnel n'est jamais restreint par cette règle - cf. COM-03.
 */
@ExtendWith(MockitoExtension.class)
class SecurityServiceTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private EleveRepository eleveRepository;

    @Mock
    private TuteurRepository tuteurRepository;

    @Mock
    private EnseignantRepository enseignantRepository;

    @Mock
    private AffectationEnseignantRepository affectationEnseignantRepository;

    @Mock
    private EtablissementRepository etablissementRepository;

    @Mock
    private AbsenceRepository absenceRepository;

    @Mock
    private BulletinRepository bulletinRepository;

    @Mock
    private PaiementScolariteRepository paiementScolariteRepository;

    @Mock
    private CarteEleveRepository carteEleveRepository;

    @InjectMocks
    private SecurityService securityService;

    private Authentication authentificationRole(String role) {
        Authentication authentication = mock(Authentication.class);
        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        doReturn(authorities).when(authentication).getAuthorities();
        return authentication;
    }

    /** verifierMemeEtablissement(Ouest)/verifierMemeEtablissementOuSuperAdmin lisent TenantContext
     * (ThreadLocal) et SecurityContextHolder (statique) - à nettoyer après chaque test pour ne
     * pas polluer les tests suivants exécutés sur le même thread. */
    @AfterEach
    void nettoyerEtatStatique() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void verifierMemeEtablissement_devraitRefuser_siAucunTenantContextResolu() {
        TenantContext.clear();

        assertThatThrownBy(() -> securityService.verifierMemeEtablissement(UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void verifierMemeEtablissement_devraitRefuser_siLaRessourceAppartientAUnAutreEtablissement() {
        TenantContext.set(UUID.randomUUID());

        assertThatThrownBy(() -> securityService.verifierMemeEtablissement(UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void verifierMemeEtablissement_devraitAutoriser_siLaRessourceAppartientAuMemeEtablissement() {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);

        assertThatCode(() -> securityService.verifierMemeEtablissement(etablissementId)).doesNotThrowAnyException();
    }

    @Test
    void verifierMemeEtablissementOuSuperAdmin_devraitAutoriser_siSuperAdmin_memeSiAucunTenantContextResolu() {
        TenantContext.clear();
        SecurityContextHolder.getContext().setAuthentication(authentificationRole("SUPER_ADMIN"));

        assertThatCode(() -> securityService.verifierMemeEtablissementOuSuperAdmin(UUID.randomUUID()))
                .doesNotThrowAnyException();
    }

    @Test
    void verifierMemeEtablissementOuSuperAdmin_devraitRefuser_siPasSuperAdminEtAutreEtablissement() {
        TenantContext.set(UUID.randomUUID());
        SecurityContextHolder.getContext().setAuthentication(authentificationRole("ADMINISTRATEUR"));

        assertThatThrownBy(() -> securityService.verifierMemeEtablissementOuSuperAdmin(UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void verifierMemeEtablissementOuSuperAdmin_devraitAutoriser_siPasSuperAdminMaisMemeEtablissement() {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        SecurityContextHolder.getContext().setAuthentication(authentificationRole("ADMINISTRATEUR"));

        assertThatCode(() -> securityService.verifierMemeEtablissementOuSuperAdmin(etablissementId))
                .doesNotThrowAnyException();
    }

    @Test
    void isSelfOrChildBulletin_devraitRefuser_siEleveEtBulletinEncoreBrouillon() {
        UUID eleveId = UUID.randomUUID();
        UUID bulletinId = UUID.randomUUID();
        Eleve eleve = Eleve.builder().id(eleveId).build();
        Bulletin bulletin = Bulletin.builder().id(bulletinId).eleve(eleve).statut(StatutBulletin.BROUILLON).build();
        when(bulletinRepository.findById(bulletinId)).thenReturn(Optional.of(bulletin));

        boolean autorise = securityService.isSelfOrChildBulletin(bulletinId, authentificationRole("ELEVE"));

        assertThat(autorise).isFalse();
    }

    @Test
    void isSelfOrChildBulletin_devraitAutoriser_siEleveEtBulletinPublie() {
        UUID eleveId = UUID.randomUUID();
        UUID bulletinId = UUID.randomUUID();
        Eleve eleve = Eleve.builder().id(eleveId).utilisateur(null).build();
        Bulletin bulletin = Bulletin.builder().id(bulletinId).eleve(eleve).statut(StatutBulletin.PUBLIE).build();
        when(bulletinRepository.findById(bulletinId)).thenReturn(Optional.of(bulletin));

        Authentication authentication = authentificationRole("ELEVE");
        when(authentication.getName()).thenReturn("eleve.test");
        com.gestionscolaire.model.Utilisateur compte = new com.gestionscolaire.model.Utilisateur();
        compte.setId(UUID.randomUUID());
        eleve.setUtilisateur(compte);
        when(utilisateurRepository.findByLogin("eleve.test")).thenReturn(Optional.of(compte));
        when(eleveRepository.findById(eleveId)).thenReturn(Optional.of(eleve));

        boolean autorise = securityService.isSelfOrChildBulletin(bulletinId, authentication);

        assertThat(autorise).isTrue();
    }

    @Test
    void isSelfOrChildBulletin_devraitAutoriserLePersonnel_memeSiBulletinBrouillon() {
        UUID bulletinId = UUID.randomUUID();
        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).build();
        Bulletin bulletin = Bulletin.builder().id(bulletinId).eleve(eleve).statut(StatutBulletin.BROUILLON).build();
        when(bulletinRepository.findById(bulletinId)).thenReturn(Optional.of(bulletin));

        boolean autorise = securityService.isSelfOrChildBulletin(bulletinId, authentificationRole("ENSEIGNANT"));

        assertThat(autorise).isTrue();
    }

    @Test
    void isSelfOrChildPaiement_devraitRefuser_siEleveConsulteLePaiementDUnAutreEleve() {
        UUID autreEleveId = UUID.randomUUID();
        UUID paiementId = UUID.randomUUID();
        Eleve autreEleve = Eleve.builder().id(autreEleveId).build();
        PaiementScolarite paiement = PaiementScolarite.builder().id(paiementId).eleve(autreEleve).build();
        when(paiementScolariteRepository.findById(paiementId)).thenReturn(Optional.of(paiement));

        Authentication authentication = authentificationRole("ELEVE");
        when(authentication.getName()).thenReturn("eleve.test");
        com.gestionscolaire.model.Utilisateur compte = new com.gestionscolaire.model.Utilisateur();
        compte.setId(UUID.randomUUID());
        when(utilisateurRepository.findByLogin("eleve.test")).thenReturn(Optional.of(compte));
        when(eleveRepository.findById(autreEleveId)).thenReturn(Optional.of(autreEleve));
        when(tuteurRepository.existsByEleveIdAndUtilisateurId(autreEleveId, compte.getId())).thenReturn(false);

        boolean autorise = securityService.isSelfOrChildPaiement(paiementId, authentication);

        assertThat(autorise).isFalse();
    }

    @Test
    void isSelfOrChildPaiement_devraitAutoriserLePersonnel_sansRestriction() {
        UUID paiementId = UUID.randomUUID();
        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).build();
        PaiementScolarite paiement = PaiementScolarite.builder().id(paiementId).eleve(eleve).build();
        when(paiementScolariteRepository.findById(paiementId)).thenReturn(Optional.of(paiement));

        boolean autorise = securityService.isSelfOrChildPaiement(paiementId, authentificationRole("SECRETARIAT"));

        assertThat(autorise).isTrue();
    }

    @Test
    void isSelfOrChildCarte_devraitRefuser_siEleveConsulteLaCarteDUnAutreEleve() {
        UUID autreEleveId = UUID.randomUUID();
        UUID carteId = UUID.randomUUID();
        Eleve autreEleve = Eleve.builder().id(autreEleveId).build();
        CarteEleve carte = CarteEleve.builder().id(carteId).eleve(autreEleve).build();
        when(carteEleveRepository.findById(carteId)).thenReturn(Optional.of(carte));

        Authentication authentication = authentificationRole("ELEVE");
        when(authentication.getName()).thenReturn("eleve.test");
        Utilisateur compte = new Utilisateur();
        compte.setId(UUID.randomUUID());
        when(utilisateurRepository.findByLogin("eleve.test")).thenReturn(Optional.of(compte));
        when(eleveRepository.findById(autreEleveId)).thenReturn(Optional.of(autreEleve));
        when(tuteurRepository.existsByEleveIdAndUtilisateurId(autreEleveId, compte.getId())).thenReturn(false);

        boolean autorise = securityService.isSelfOrChildCarte(carteId, authentication);

        assertThat(autorise).isFalse();
    }

    @Test
    void isSelfOrChildCarte_devraitAutoriserLePersonnel_sansRestriction() {
        UUID carteId = UUID.randomUUID();
        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).build();
        CarteEleve carte = CarteEleve.builder().id(carteId).eleve(eleve).build();
        when(carteEleveRepository.findById(carteId)).thenReturn(Optional.of(carte));

        boolean autorise = securityService.isSelfOrChildCarte(carteId, authentificationRole("SECRETARIAT"));

        assertThat(autorise).isTrue();
    }

    @Test
    void enseignantAffecteAEleve_devraitAutoriserLePersonnel_sansRestriction() {
        SecurityContextHolder.getContext().setAuthentication(authentificationRole("SECRETARIAT"));

        boolean autorise = securityService.enseignantAffecteAEleve(UUID.randomUUID());

        assertThat(autorise).isTrue();
    }

    @Test
    void enseignantAffecteAEleve_devraitRefuser_siEnseignantPasAffecteALaClasseDeLEleve() {
        UUID eleveId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        Authentication authentication = authentificationRole("ENSEIGNANT");
        when(authentication.getName()).thenReturn("ens.test");
        SecurityContextHolder.getContext().setAuthentication(authentication);
        Utilisateur compte = new Utilisateur();
        compte.setId(UUID.randomUUID());
        when(utilisateurRepository.findByLogin("ens.test")).thenReturn(Optional.of(compte));
        Enseignant enseignant = Enseignant.builder().id(UUID.randomUUID()).utilisateur(compte).build();
        when(enseignantRepository.findByUtilisateurId(compte.getId())).thenReturn(Optional.of(enseignant));
        AnneeScolaire anneeActive = AnneeScolaire.builder().id(anneeScolaireId).build();
        Etablissement etablissement = Etablissement.builder().anneeScolaireActive(anneeActive).build();
        TenantContext.set(UUID.randomUUID());
        when(etablissementRepository.findById(TenantContext.get())).thenReturn(Optional.of(etablissement));
        when(eleveRepository.existsInscritDansClasseEnseignant(eleveId, enseignant.getId(), anneeScolaireId)).thenReturn(false);

        boolean autorise = securityService.enseignantAffecteAEleve(eleveId);

        assertThat(autorise).isFalse();
    }

    @Test
    void enseignantAffecteAEleve_devraitAutoriser_siEnseignantAffecteALaClasseDeLEleve() {
        UUID eleveId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        Authentication authentication = authentificationRole("ENSEIGNANT");
        when(authentication.getName()).thenReturn("ens.test");
        SecurityContextHolder.getContext().setAuthentication(authentication);
        Utilisateur compte = new Utilisateur();
        compte.setId(UUID.randomUUID());
        when(utilisateurRepository.findByLogin("ens.test")).thenReturn(Optional.of(compte));
        Enseignant enseignant = Enseignant.builder().id(UUID.randomUUID()).utilisateur(compte).build();
        when(enseignantRepository.findByUtilisateurId(compte.getId())).thenReturn(Optional.of(enseignant));
        AnneeScolaire anneeActive = AnneeScolaire.builder().id(anneeScolaireId).build();
        Etablissement etablissement = Etablissement.builder().anneeScolaireActive(anneeActive).build();
        TenantContext.set(UUID.randomUUID());
        when(etablissementRepository.findById(TenantContext.get())).thenReturn(Optional.of(etablissement));
        when(eleveRepository.existsInscritDansClasseEnseignant(eleveId, enseignant.getId(), anneeScolaireId)).thenReturn(true);

        boolean autorise = securityService.enseignantAffecteAEleve(eleveId);

        assertThat(autorise).isTrue();
    }
}
