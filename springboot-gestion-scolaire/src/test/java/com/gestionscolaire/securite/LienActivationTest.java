package com.gestionscolaire.securite;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.dto.ReinitialisationMotDePasseDto;
import com.gestionscolaire.support.BaseIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Étape 7 : le lien d'activation (ou de réinitialisation) déjà utilisé ou expiré répond 410 Gone,
 * un lien qui n'a jamais existé reste un 409.
 */
@Tag("etape-7")
@Sql(scripts = "/donnees/etablissement-b.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class LienActivationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void unLienExpireOuDejaUtiliseRepond410() throws Exception {
        String expire = jeton("now() - interval '1 minute'", false);
        String utilise = jeton("now() + interval '48 hours'", true);

        envoyer(expire).andExpect(status().isGone()).andExpect(jsonPath("$.statut").value(410));
        envoyer(utilise).andExpect(status().isGone());
        envoyer(UUID.randomUUID().toString()).andExpect(status().isConflict());
    }

    private String jeton(String expiration, boolean utilise) {
        String valeur = UUID.randomUUID().toString();
        jdbcTemplate.update("INSERT INTO token_reinitialisation_mot_de_passe "
                + "(id, utilisateur_id, token, date_expiration, utilise, date_creation, etablissement_id) "
                + "SELECT gen_random_uuid(), u.id, ?, " + expiration + ", ?, now(), u.etablissement_id "
                + "FROM utilisateur u WHERE u.login = 'admin.lyceeb'", com.gestionscolaire.security.Empreinte.de(valeur), utilise);
        return valeur;
    }

    private org.springframework.test.web.servlet.ResultActions envoyer(String jeton) throws Exception {
        return mockMvc.perform(post("/api/auth/reinitialiser-mot-de-passe").contentType("application/json")
                .content(objectMapper.writeValueAsString(new ReinitialisationMotDePasseDto(jeton, "NouveauMotDePasse1!"))));
    }
}
