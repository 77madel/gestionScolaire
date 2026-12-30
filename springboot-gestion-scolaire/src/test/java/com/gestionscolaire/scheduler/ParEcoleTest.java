package com.gestionscolaire.scheduler;

import com.fasterxml.jackson.databind.JsonNode;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.support.EcoleNeuveTest;
import com.gestionscolaire.taches.TacheAuto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.*;

/** Tâches automatiques : trace, reprise, arrêt par la direction (cahier V2, § 5.1). */
class ParEcoleTest extends EcoleNeuveTest {

    private static final String A = "/api/automatismes";

    @Autowired private ParEcole parEcole;

    private int passages;
    private boolean panne;

    /** Seule l'école de l'essai compte ; les autres ne font rien. */
    private void action() {
        if (ecole.equals(TenantContext.get().toString())) {
            passages++;
            if (panne) {
                throw new RegleGestionException("Le réseau ne répond pas.");
            }
        }
    }

    private JsonNode tache(TacheAuto code) throws Exception {
        return StreamSupport.stream(corps(200, GET, A, direction, null).spliterator(), false).filter(t -> t.get("code").asText().equals(code.name())).findFirst().orElseThrow();
    }

    @Test
    void unEchecEstReprisPuisSignale() throws Exception {
        assertThat(tache(TacheAuto.CONTRATS).get("derniereLe").isNull()).isTrue();
        panne = true;
        parEcole.executer(TacheAuto.CONTRATS, this::action);
        JsonNode t = tache(TacheAuto.CONTRATS);
        assertThat(t.get("reussie").asBoolean()).isFalse();
        assertThat(t.get("erreur").asText()).isEqualTo("Le réseau ne répond pas.");
        parEcole.reprendre();
        assertThat(messages(direction)).isEmpty();
        parEcole.reprendre();
        assertThat(messages(direction)).singleElement().asString().contains("Rappeler les contrats à renouveler", "3 essais");
        parEcole.reprendre();
        assertThat(passages).as("pas de quatrième essai").isEqualTo(3);

        parEcole.executer(TacheAuto.CONTRATS, this::action);
        panne = false;
        parEcole.reprendre();
        parEcole.reprendre();
        assertThat(passages).isEqualTo(5);
        t = tache(TacheAuto.CONTRATS);
        assertThat(t.get("reussie").asBoolean()).isTrue();
        assertThat(t.get("erreur").isNull()).isTrue();
        assertThat(t.get("echecs").get(0).get("nombre").asInt()).isEqualTo(4);
        assertThat(t.get("echecs").get(0).get("repriseReussie").asBoolean()).isTrue();
    }

    @Test
    void uneTacheArreteeNePassePlus() throws Exception {
        texte(204, PUT, A + "/PIECES_MANQUANTES", direction, Map.of("active", false));
        parEcole.executer(TacheAuto.PIECES_MANQUANTES, this::action);
        assertThat(passages).isZero();
        JsonNode t = tache(TacheAuto.PIECES_MANQUANTES);
        assertThat(t.get("active").asBoolean()).isFalse();
        assertThat(t.get("arreteePar").asText()).isEqualTo("Awa Sidibé");
        texte(204, PUT, A + "/PIECES_MANQUANTES", direction, Map.of("active", true));
        parEcole.executer(TacheAuto.PIECES_MANQUANTES, this::action);
        assertThat(passages).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM journal_audit WHERE id_entite = ?::uuid AND action LIKE 'TACHE_%'", Long.class, ecole)).isEqualTo(2);
    }

    @Test
    void uneTacheArreteeEntreDeuxEssaisNEstPasReprise() throws Exception {
        panne = true;
        parEcole.executer(TacheAuto.CLASSES_PLEINES, this::action);
        texte(204, PUT, A + "/CLASSES_PLEINES", direction, Map.of("active", false));
        parEcole.reprendre();
        assertThat(passages).isEqualTo(1);
    }

    @Test
    void uneTacheFrequenteNEcritPasAChaqueMinute() throws Exception {
        parEcole.executer(TacheAuto.MESSAGES_ABSENCE, this::action);
        String premiere = tache(TacheAuto.MESSAGES_ABSENCE).get("derniereLe").asText();
        parEcole.executer(TacheAuto.MESSAGES_ABSENCE, this::action);
        assertThat(tache(TacheAuto.MESSAGES_ABSENCE).get("derniereLe").asText()).isEqualTo(premiere);
        panne = true;
        for (int i = 0; i < 4; i++) {
            parEcole.executer(TacheAuto.MESSAGES_ABSENCE, this::action);
        }
        assertThat(messages(direction)).hasSize(1);
        assertThat(tache(TacheAuto.MESSAGES_ABSENCE).get("reussie").asBoolean()).isFalse();
    }

    @Test
    void seuleLaDirectionYEntre() throws Exception {
        for (String autre : List.of(compte("SECRETARIAT", "Mariam", "Ba"), compte("RESPONSABLE_PEDAGOGIQUE", "Ali", "Keïta"), loginDe(enseignant("Moussa", "Diarra")))) {
            texte(403, GET, A, autre, null);
            texte(403, PUT, A + "/CONTRATS", autre, Map.of("active", false));
        }
        texte(400, PUT, A + "/INCONNUE", direction, Map.of("active", false));
    }
}
