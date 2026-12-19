package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.ProfilEtablissement;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.gestionscolaire.model.enums.Cycle.*;
import static org.assertj.core.api.Assertions.assertThat;

@Tag("etape-1")
class ProfilEtablissementTest {

    @Test
    void universiteNeSeCombineAvecAucunAutreCycle() {
        assertThat(ProfilEtablissement.UNIVERSITE.cyclesAutorises()).containsExactly(UNIVERSITE);
        for (ProfilEtablissement profil : ProfilEtablissement.values()) {
            if (profil != ProfilEtablissement.UNIVERSITE) {
                assertThat(profil.autorise(UNIVERSITE)).as(profil.name()).isFalse();
            }
        }
    }

    @Test
    void groupeScolaireAutoriseFondamentalEtSecondaire() {
        assertThat(ProfilEtablissement.FONDAMENTAL_SECONDAIRE.cyclesAutorises())
                .containsExactlyInAnyOrder(FONDAMENTAL_1, FONDAMENTAL_2, SECONDAIRE);
    }

    @Test
    void fondamentalCouvreLesDeuxCyclesDuFondamentalSeulement() {
        assertThat(ProfilEtablissement.FONDAMENTAL.cyclesAutorises()).containsExactlyInAnyOrder(FONDAMENTAL_1, FONDAMENTAL_2);
        assertThat(ProfilEtablissement.SECONDAIRE.cyclesAutorises()).containsExactly(SECONDAIRE);
    }

    @Test
    void chaqueCycleEstOuvertParAuMoinsUnProfil() {
        for (Cycle cycle : Cycle.values()) {
            boolean couvert = false;
            for (ProfilEtablissement profil : ProfilEtablissement.values()) {
                couvert |= profil.autorise(cycle);
            }
            assertThat(couvert).as(cycle.name()).isTrue();
        }
    }

    @Test
    void unCycleAbsentNEstJamaisAutorise() {
        assertThat(ProfilEtablissement.FONDAMENTAL_SECONDAIRE.autorise(null)).isFalse();
    }

    @org.junit.jupiter.api.Tag("etape-2")
    @Test
    void lesModulesSuiventLeProfil() {
        assertThat(ProfilEtablissement.FONDAMENTAL.moduleActif(com.gestionscolaire.model.enums.Module.EXAMEN_DEF)).isTrue();
        assertThat(ProfilEtablissement.FONDAMENTAL.moduleActif(com.gestionscolaire.model.enums.Module.EXAMEN_BAC)).isFalse();
        assertThat(ProfilEtablissement.SECONDAIRE.moduleActif(com.gestionscolaire.model.enums.Module.EXAMEN_DEF)).isFalse();
        assertThat(ProfilEtablissement.FONDAMENTAL_SECONDAIRE.modulesActifs())
                .contains(com.gestionscolaire.model.enums.Module.EXAMEN_DEF, com.gestionscolaire.model.enums.Module.EXAMEN_BAC);
        assertThat(ProfilEtablissement.UNIVERSITE.modulesActifs()).containsExactly(com.gestionscolaire.model.enums.Module.LMD);
        for (ProfilEtablissement profil : ProfilEtablissement.values()) {
            if (profil != ProfilEtablissement.UNIVERSITE) {
                assertThat(profil.moduleActif(com.gestionscolaire.model.enums.Module.LMD)).as(profil.name()).isFalse();
            }
        }
    }
}
