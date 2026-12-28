package com.gestionscolaire.transferts;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.LoginRequestDto;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.ProfilEtablissement;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.TypeDecision;
import com.gestionscolaire.repository.DecisionFinAnneeRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.service.CompatibiliteTransfert;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Étape 6 (S2) : les transferts tiennent compte du cycle. Seed : l'établissement "admin" est une
 * université depuis V56 ; le Lycée B (profil SECONDAIRE) a une élève en 10e année.
 */
@Tag("etape-6")
@Sql(scripts = "/donnees/etablissement-b.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class TransfertCycleTest extends BaseIntegrationTest {

    private static final String ELEVE_B_10E = "bbbb0000-0000-0000-0000-00000000e1e0";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Test
    void uneUniversiteNEstJamaisProposeePourUneEleveDe10e() throws Exception {
        String jeton = jeton("admin.lyceeb");
        JsonNode tous = lire(mockMvc.perform(get("/api/etablissement/annuaire").header("Authorization", "Bearer " + jeton)));
        JsonNode filtres = lire(mockMvc.perform(get("/api/etablissement/annuaire").param("eleveId", ELEVE_B_10E)
                .header("Authorization", "Bearer " + jeton)));
        String universite = idEtablissementDe("admin");
        assertThat(tous.findValuesAsText("id")).contains(universite);
        assertThat(filtres.findValuesAsText("id")).doesNotContain(universite);
    }

    @Test
    void unTransfertIncompatibleEnvoyeDirectementALApiEstRefuse() throws Exception {
        // Une seule connexion : une nouvelle connexion invalide les jetons précédents du compte.
        JsonNode session = objectMapper.readTree(connexion("admin.lyceeb"));
        String jeton = session.get("token").asText();
        String utilisateur = session.get("userId").asText();
        String universite = idEtablissementDe("admin");
        mockMvc.perform(post("/api/demandes-transfert/proposer").header("Authorization", "Bearer " + jeton)
                        .param("eleveId", ELEVE_B_10E)
                        .param("etablissementDestinationId", universite)
                        .param("utilisateurProposantId", utilisateur))
                .andExpect(status().isConflict());
    }

    /** Règle pure : niveau actuel et niveau validé pour l'année suivante. */
    @Nested
    @Tag("etape-6")
    class Regle {
        private final InscriptionRepository inscriptions = mock(InscriptionRepository.class);
        private final DecisionFinAnneeRepository decisions = mock(DecisionFinAnneeRepository.class);
        private final CompatibiliteTransfert regle = new CompatibiliteTransfert(inscriptions, decisions);
        private final Eleve eleve = Eleve.builder().id(UUID.randomUUID()).build();

        private Etablissement etablissement(ProfilEtablissement profil) {
            return Etablissement.builder().id(UUID.randomUUID()).nom(profil.name()).profil(profil).build();
        }

        private void inscriteEn(Cycle cycle) {
            AnneeScolaire annee = AnneeScolaire.builder().dateDebut(LocalDate.of(2025, 10, 1)).build();
            Classe classe = Classe.builder().niveau(Niveau.builder().cycle(cycle).build()).build();
            when(inscriptions.findByEleveIdOrderByAnneeScolaireIdDesc(eleve.getId()))
                    .thenReturn(List.of(Inscription.builder().anneeScolaire(annee).classe(classe).build()));
        }

        @Test
        void uneEleveDe7eNePeutAllerQueDansUnEtablissementDuFondamental() {
            inscriteEn(Cycle.FONDAMENTAL_2);
            assertThat(regle.accepte(etablissement(ProfilEtablissement.UNIVERSITE), eleve)).isFalse();
            assertThat(regle.accepte(etablissement(ProfilEtablissement.SECONDAIRE), eleve)).isFalse();
            assertThat(regle.accepte(etablissement(ProfilEtablissement.FONDAMENTAL), eleve)).isTrue();
            assertThat(regle.accepte(etablissement(ProfilEtablissement.FONDAMENTAL_SECONDAIRE), eleve)).isTrue();
        }

        @Test
        void unEleveDe10ePeutAllerVersUnAutreLycee() {
            inscriteEn(Cycle.SECONDAIRE);
            assertThat(regle.accepte(etablissement(ProfilEtablissement.SECONDAIRE), eleve)).isTrue();
        }

        @Test
        void admisEn10eApresLeDefIlPeutPartirVersUnLycee() {
            inscriteEn(Cycle.FONDAMENTAL_2);
            DecisionFinAnnee passage = DecisionFinAnnee.builder().typeDecision(TypeDecision.PASSAGE).statut(StatutDecision.VALIDEE)
                    .niveauValide(Niveau.builder().cycle(Cycle.SECONDAIRE).build()).build();
            when(decisions.findTopByEleveIdAndStatutOrderByDateValidationDesc(eleve.getId(), StatutDecision.VALIDEE))
                    .thenReturn(Optional.of(passage));
            assertThat(regle.accepte(etablissement(ProfilEtablissement.SECONDAIRE), eleve)).isTrue();
            assertThat(regle.accepte(etablissement(ProfilEtablissement.UNIVERSITE), eleve)).isFalse();
        }
    }

    /** Une université active de la base (celle du seed). */
    private String idEtablissementDe(String login) {
        return jdbcTemplate.queryForObject(
                "SELECT e.id::text FROM etablissement e JOIN utilisateur u ON u.etablissement_id = e.id WHERE u.login = ?",
                String.class, login);
    }

    private JsonNode lire(org.springframework.test.web.servlet.ResultActions actions) throws Exception {
        return objectMapper.readTree(actions.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private String connexion(String login) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new LoginRequestDto(login, "Password123!"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String jeton(String login) throws Exception {
        return objectMapper.readTree(connexion(login)).get("token").asText();
    }
}
