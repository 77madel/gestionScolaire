package com.gestionscolaire.service;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Campus;
import com.gestionscolaire.model.MembreEquipeVitrine;
import com.gestionscolaire.repository.CampusRepository;
import com.gestionscolaire.repository.ChiffreCleVitrineRepository;
import com.gestionscolaire.repository.MembreEquipeVitrineRepository;
import com.gestionscolaire.repository.PartenaireVitrineRepository;
import com.gestionscolaire.repository.TemoignageVitrineRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.VitrineServiceImpl;
import com.gestionscolaire.storage.StorageService;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pattern CRUD identique à NiveauServiceImpl (cf. plan "site vitrine éditable") : les tests
 * couvrent un représentant (Campus) pour le CRUD + la vérification d'appartenance à
 * l'établissement, et un cas spécifique (MembreEquipeVitrine) pour la préservation de la photo
 * lors d'une mise à jour qui ne la concerne pas.
 */
@ExtendWith(MockitoExtension.class)
class VitrineServiceImplTest {

    @Mock
    private CampusRepository campusRepository;
    @Mock
    private ChiffreCleVitrineRepository chiffreCleVitrineRepository;
    @Mock
    private MembreEquipeVitrineRepository membreEquipeVitrineRepository;
    @Mock
    private TemoignageVitrineRepository temoignageVitrineRepository;
    @Mock
    private PartenaireVitrineRepository partenaireVitrineRepository;
    @Mock
    private SecurityService securityService;
    @Mock
    private StorageService storageService;

    @InjectMocks
    private VitrineServiceImpl vitrineService;

    @Test
    void updateCampus_devraitVerifierLAppartenanceAvantDeSauvegarder() {
        UUID id = UUID.randomUUID();
        UUID etablissementId = UUID.randomUUID();
        Campus existant = Campus.builder().id(id).nom("Campus A").ordre(1).build();
        existant.setEtablissementId(etablissementId);
        when(campusRepository.findById(id)).thenReturn(Optional.of(existant));
        doThrow(new AccessDeniedException("Cette ressource n'appartient pas à votre établissement."))
                .when(securityService).verifierMemeEtablissement(etablissementId);

        Campus modification = Campus.builder().nom("Campus A modifié").ordre(1).build();

        assertThatThrownBy(() -> vitrineService.updateCampus(id, modification))
                .isInstanceOf(AccessDeniedException.class);
        verify(campusRepository, org.mockito.Mockito.never()).save(any());
    }

    @Test
    void updateCampus_devraitConserverLEtablissementIdExistant() {
        UUID id = UUID.randomUUID();
        UUID etablissementId = UUID.randomUUID();
        Campus existant = Campus.builder().id(id).nom("Campus A").ordre(1).build();
        existant.setEtablissementId(etablissementId);
        when(campusRepository.findById(id)).thenReturn(Optional.of(existant));
        when(campusRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Campus modification = Campus.builder().nom("Campus A modifié").ordre(2).build();
        Campus resultat = vitrineService.updateCampus(id, modification);

        assertThat(resultat.getEtablissementId()).isEqualTo(etablissementId);
        assertThat(resultat.getNom()).isEqualTo("Campus A modifié");
    }

    @Test
    void deleteCampus_devraitEchouer_siCampusInconnu() {
        UUID id = UUID.randomUUID();
        when(campusRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vitrineService.deleteCampus(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateMembreEquipe_neDevraitPasEffacer_laPhotoExistante() {
        UUID id = UUID.randomUUID();
        UUID etablissementId = UUID.randomUUID();
        MembreEquipeVitrine existant = MembreEquipeVitrine.builder()
                .id(id).nom("Jean Dupont").fonction("Directeur").photo("photos-equipe/" + id + ".jpg").ordre(1).build();
        existant.setEtablissementId(etablissementId);
        when(membreEquipeVitrineRepository.findById(id)).thenReturn(Optional.of(existant));
        when(membreEquipeVitrineRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Le formulaire de l'écran de gestion ne transporte jamais le chemin de la photo (upload
        // séparé, cf. uploaderPhotoMembreEquipe) - sans report explicite, cette mise à jour
        // effacerait silencieusement la photo déjà en place.
        MembreEquipeVitrine modification = MembreEquipeVitrine.builder()
                .nom("Jean Dupont").fonction("Directeur général").ordre(1).build();

        MembreEquipeVitrine resultat = vitrineService.updateMembreEquipe(id, modification);

        assertThat(resultat.getPhoto()).isEqualTo("photos-equipe/" + id + ".jpg");
        assertThat(resultat.getFonction()).isEqualTo("Directeur général");
    }
}
