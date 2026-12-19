package com.gestionscolaire.service;

import com.gestionscolaire.dto.PremierAdminDto;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.exception.CycleNonAutoriseException;
import com.gestionscolaire.exception.ProfilVerrouilleException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.ProfilEtablissement;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.EtablissementServiceImpl;
import com.gestionscolaire.storage.StorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Etablissement n'a pas de colonne etablissementId propre (son id EST l'id de l'établissement,
 * cf. V32__multi_etablissement.sql) - findById doit donc vérifier l'appartenance via
 * SecurityService.verifierMemeEtablissementOuSuperAdmin, et update/activer/désactiver/supprimer
 * en héritent en passant tous par findById. Vérifie aussi que statutActif/dateCreation (V34, pour
 * l'écran plateforme SUPER_ADMIN) ne sont jamais écrasés par un update de configuration classique.
 */
@ExtendWith(MockitoExtension.class)
class EtablissementServiceImplTest {

    @Mock
    private EtablissementRepository etablissementRepository;

    @Mock
    private UtilisateurService utilisateurService;

    @Mock
    private StorageService storageService;

    @Mock
    private SecurityService securityService;

    @Mock
    private InscriptionRepository inscriptionRepository;

    @Mock
    private NiveauRepository niveauRepository;

    @InjectMocks
    private EtablissementServiceImpl etablissementService;

    @Test
    void findById_devraitDeleguerLaVerificationDAppartenance_aSecurityService() {
        UUID id = UUID.randomUUID();
        Etablissement etablissement = Etablissement.builder().id(id).nom("INTEC SUP").build();
        when(etablissementRepository.findById(id)).thenReturn(Optional.of(etablissement));

        etablissementService.findById(id);

        verify(securityService).verifierMemeEtablissementOuSuperAdmin(id);
    }

    @Test
    void create_devraitActiverEtHorodater_unNouvelEtablissement() {
        Etablissement nouveau = new Etablissement();
        nouveau.setNom("Lycée Test");
        nouveau.setProfil(ProfilEtablissement.SECONDAIRE);
        when(etablissementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Etablissement cree = etablissementService.create(nouveau);

        assertThat(cree.isStatutActif()).isTrue();
        assertThat(cree.getDateCreation()).isNotNull();
    }

    @Test
    void creerAvecPremierAdmin_devraitActiverEtablissement_etRattacherLAdminAuBonEtablissement() {
        Etablissement nouveau = new Etablissement();
        nouveau.setNom("Lycée Test");
        nouveau.setProfil(ProfilEtablissement.SECONDAIRE);
        PremierAdminDto premierAdmin = new PremierAdminDto(
                "Diallo", "Ibrahim", "admin.test", "admin@test.fr", null);

        when(etablissementRepository.save(any())).thenAnswer(inv -> {
            Etablissement e = inv.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });
        when(utilisateurService.creerAvecMotDePasseGenere(any())).thenAnswer(inv -> inv.getArgument(0));

        Etablissement etablissementCree = etablissementService.creerAvecPremierAdmin(nouveau, premierAdmin);

        assertThat(etablissementCree.isStatutActif()).isTrue();
        assertThat(etablissementCree.getDateCreation()).isNotNull();

        ArgumentCaptor<Utilisateur> captureur = ArgumentCaptor.forClass(Utilisateur.class);
        verify(utilisateurService).creerAvecMotDePasseGenere(captureur.capture());
        Utilisateur admin = captureur.getValue();
        assertThat(admin.getRole()).isEqualTo(Role.ADMINISTRATEUR);
        assertThat(admin.getEtablissementId()).isEqualTo(etablissementCree.getId());
    }

    @Test
    void update_devraitPreserverStatutActifEtDateCreation_delExistant() {
        UUID id = UUID.randomUUID();
        LocalDateTime dateCreationOriginale = LocalDateTime.of(2025, 1, 1, 0, 0);
        Etablissement existant = Etablissement.builder()
                .id(id).nom("INTEC SUP").statutActif(true).dateCreation(dateCreationOriginale).build();
        when(etablissementRepository.findById(id)).thenReturn(Optional.of(existant));
        when(etablissementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Entité construite par le mapper du contrôleur à partir du DTO de configuration (sans
        // statutActif/dateCreation, qui n'en font pas partie) - les champs partent donc à leurs
        // valeurs par défaut Java (false/null) avant que update() ne les restaure.
        Etablissement miseAJour = new Etablissement();
        miseAJour.setNom("INTEC SUP - renommé");

        Etablissement resultat = etablissementService.update(id, miseAJour);

        assertThat(resultat.isStatutActif()).isTrue();
        assertThat(resultat.getDateCreation()).isEqualTo(dateCreationOriginale);
        assertThat(resultat.getNom()).isEqualTo("INTEC SUP - renommé");
    }

    @Test
    void update_devraitPreserverLeContenuVitrine_delExistant() {
        UUID id = UUID.randomUUID();
        Etablissement existant = Etablissement.builder()
                .id(id).nom("INTEC SUP").vitrineSlogan("Excellence depuis 1998").vitrineActive(true).build();
        when(etablissementRepository.findById(id)).thenReturn(Optional.of(existant));
        when(etablissementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Entité construite par le mapper du contrôleur à partir du DTO de configuration carte/
        // bulletin - jamais à partir de l'écran "site vitrine" (cf. mettreAJourVitrine ci-dessous).
        Etablissement miseAJour = new Etablissement();
        miseAJour.setNom("INTEC SUP");

        Etablissement resultat = etablissementService.update(id, miseAJour);

        assertThat(resultat.getVitrineSlogan()).isEqualTo("Excellence depuis 1998");
        assertThat(resultat.isVitrineActive()).isTrue();
    }

    @Test
    void mettreAJourVitrine_devraitModifierUniquementLesChampsVitrine() {
        UUID id = UUID.randomUUID();
        Etablissement existant = Etablissement.builder()
                .id(id).nom("INTEC SUP").carteCouleurPrimaire("#111111").build();
        when(etablissementRepository.findById(id)).thenReturn(Optional.of(existant));
        when(etablissementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        com.gestionscolaire.dto.VitrineConfigDto dto = new com.gestionscolaire.dto.VitrineConfigDto(
                "Notre excellence, votre avenir", "Lundi-Vendredi 8h-18h",
                "https://facebook.com/intec", null, null, null, null, true,
                null, null, null, null, null);

        Etablissement resultat = etablissementService.mettreAJourVitrine(id, dto);

        assertThat(resultat.getVitrineSlogan()).isEqualTo("Notre excellence, votre avenir");
        assertThat(resultat.getVitrineHoraires()).isEqualTo("Lundi-Vendredi 8h-18h");
        assertThat(resultat.getVitrineFacebook()).isEqualTo("https://facebook.com/intec");
        assertThat(resultat.isVitrineActive()).isTrue();
        // Jamais altéré par cet endpoint - réservé au PUT général ADMIN/SUPER_ADMIN.
        assertThat(resultat.getNom()).isEqualTo("INTEC SUP");
        assertThat(resultat.getCarteCouleurPrimaire()).isEqualTo("#111111");
    }

    @Test
    void activer_devraitPasserStatutActifATrue() {
        UUID id = UUID.randomUUID();
        Etablissement desactive = Etablissement.builder().id(id).nom("x").statutActif(false).build();
        when(etablissementRepository.findById(id)).thenReturn(Optional.of(desactive));
        when(etablissementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Etablissement resultat = etablissementService.activer(id);

        assertThat(resultat.isStatutActif()).isTrue();
    }

    @Test
    void desactiver_devraitPasserStatutActifAFalse() {
        UUID id = UUID.randomUUID();
        Etablissement actif = Etablissement.builder().id(id).nom("x").statutActif(true).build();
        when(etablissementRepository.findById(id)).thenReturn(Optional.of(actif));
        when(etablissementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Etablissement resultat = etablissementService.desactiver(id);

        assertThat(resultat.isStatutActif()).isFalse();
    }

    // ---- Étape 1 : profil d'établissement ----

    @org.junit.jupiter.api.Tag("etape-1")
    @Test
    void creerAvecPremierAdmin_devraitRefuserUnEtablissementSansProfil() {
        Etablissement sansProfil = Etablissement.builder().nom("Sans profil").build();
        PremierAdminDto premierAdmin = new PremierAdminDto("Diallo", "Ibrahim", "admin.x", "x@test.fr", null);

        assertThatThrownBy(() -> etablissementService.creerAvecPremierAdmin(sansProfil, premierAdmin))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("profil");
        verify(etablissementRepository, never()).save(any());
    }

    @org.junit.jupiter.api.Tag("etape-1")
    @Test
    void changerProfil_devraitEtreRefuse_desQuUneInscriptionExiste() {
        UUID id = UUID.randomUUID();
        when(etablissementRepository.findById(id)).thenReturn(Optional.of(
                Etablissement.builder().id(id).profil(ProfilEtablissement.FONDAMENTAL).build()));
        when(inscriptionRepository.existsByEtablissementId(id)).thenReturn(true);

        assertThatThrownBy(() -> etablissementService.changerProfil(id, ProfilEtablissement.SECONDAIRE))
                .isInstanceOf(ProfilVerrouilleException.class);
        verify(etablissementRepository, never()).save(any());
    }

    @org.junit.jupiter.api.Tag("etape-1")
    @Test
    void changerProfil_devraitEtreRefuse_siUnNiveauExistantSortDuNouveauProfil() {
        UUID id = UUID.randomUUID();
        when(etablissementRepository.findById(id)).thenReturn(Optional.of(
                Etablissement.builder().id(id).profil(ProfilEtablissement.FONDAMENTAL_SECONDAIRE).build()));
        when(niveauRepository.findByEtablissementId(id)).thenReturn(List.of(
                Niveau.builder().libelle("7e année").cycle(Cycle.FONDAMENTAL_2).build(),
                Niveau.builder().libelle("10e année").cycle(Cycle.SECONDAIRE).build()));

        assertThatThrownBy(() -> etablissementService.changerProfil(id, ProfilEtablissement.SECONDAIRE))
                .isInstanceOf(CycleNonAutoriseException.class)
                .hasMessageContaining("7e année");
    }

    @org.junit.jupiter.api.Tag("etape-1")
    @Test
    void changerProfil_devraitReussir_sansInscriptionEtAvecDesNiveauxCompatibles() {
        UUID id = UUID.randomUUID();
        when(etablissementRepository.findById(id)).thenReturn(Optional.of(
                Etablissement.builder().id(id).profil(ProfilEtablissement.SECONDAIRE).build()));
        when(niveauRepository.findByEtablissementId(id)).thenReturn(List.of(
                Niveau.builder().libelle("10e année").cycle(Cycle.SECONDAIRE).build()));
        when(etablissementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Etablissement modifie = etablissementService.changerProfil(id, ProfilEtablissement.FONDAMENTAL_SECONDAIRE);

        assertThat(modifie.getProfil()).isEqualTo(ProfilEtablissement.FONDAMENTAL_SECONDAIRE);
    }

    @org.junit.jupiter.api.Tag("etape-1")
    @Test
    void update_neDevraitJamaisModifierLeProfil() {
        UUID id = UUID.randomUUID();
        when(etablissementRepository.findById(id)).thenReturn(Optional.of(
                Etablissement.builder().id(id).profil(ProfilEtablissement.FONDAMENTAL).build()));
        when(etablissementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Etablissement depuisLEcranParametres = Etablissement.builder().nom("X").profil(ProfilEtablissement.UNIVERSITE).build();

        assertThat(etablissementService.update(id, depuisLEcranParametres).getProfil()).isEqualTo(ProfilEtablissement.FONDAMENTAL);
    }
}
