package com.gestionscolaire.service;

import com.gestionscolaire.exception.CycleNonAutoriseException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.ProfilEtablissement;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.NiveauServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Étape 1 : un niveau n'est accepté que si son cycle appartient au profil de l'établissement. */
@Tag("etape-1")
@ExtendWith(MockitoExtension.class)
class NiveauServiceImplTest {

    private static final UUID ETABLISSEMENT_ID = UUID.randomUUID();

    @Mock private NiveauRepository niveauRepository;
    @Mock private SecurityService securityService;
    @Mock private EtablissementRepository etablissementRepository;

    @InjectMocks
    private NiveauServiceImpl niveauService;

    @BeforeEach
    void setUp() {
        TenantContext.set(ETABLISSEMENT_ID);
    }

    @AfterEach
    void nettoyer() {
        TenantContext.clear();
    }

    private void profil(ProfilEtablissement profil) {
        when(etablissementRepository.findById(ETABLISSEMENT_ID))
                .thenReturn(Optional.of(Etablissement.builder().id(ETABLISSEMENT_ID).profil(profil).build()));
    }

    @Test
    void refuseUnNiveauUniversitaireDansUnEtablissementFondamental() {
        profil(ProfilEtablissement.FONDAMENTAL);

        assertThatThrownBy(() -> niveauService.create(Niveau.builder().libelle("Licence 1").ordre(1).cycle(Cycle.UNIVERSITE).build()))
                .isInstanceOf(CycleNonAutoriseException.class)
                .hasMessage("Ce niveau n'appartient pas au profil de l'établissement");
        verify(niveauRepository, never()).save(any());
    }

    @Test
    void accepteUneClasseDe7eDansUnGroupeScolaire() {
        profil(ProfilEtablissement.FONDAMENTAL_SECONDAIRE);
        when(niveauRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Niveau cree = niveauService.create(Niveau.builder().libelle("7e année").ordre(7).cycle(Cycle.FONDAMENTAL_2).build());

        assertThat(cree.getCycle()).isEqualTo(Cycle.FONDAMENTAL_2);
    }

    @Test
    void refuseUnNiveauSansCycle() {
        assertThatThrownBy(() -> niveauService.create(Niveau.builder().libelle("?").ordre(1).build()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("obligatoire");
    }

    @Test
    void refuseDePasserUnNiveauExistantDansUnCycleHorsProfil() {
        UUID niveauId = UUID.randomUUID();
        Niveau existant = Niveau.builder().id(niveauId).libelle("10e").ordre(10).cycle(Cycle.SECONDAIRE).build();
        existant.setEtablissementId(ETABLISSEMENT_ID);
        when(niveauRepository.findById(niveauId)).thenReturn(Optional.of(existant));
        profil(ProfilEtablissement.SECONDAIRE);

        assertThatThrownBy(() -> niveauService.update(niveauId,
                Niveau.builder().libelle("10e").ordre(10).cycle(Cycle.FONDAMENTAL_2).build()))
                .isInstanceOf(CycleNonAutoriseException.class);
    }
}
