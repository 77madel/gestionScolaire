package com.gestionscolaire.donnees;

import com.gestionscolaire.dto.DonneesEcoleDtos.DureeDto;
import com.gestionscolaire.model.enums.TypeDonneeConservee;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.PreinscriptionService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** Durée de conservation choisie par l'école, et effacement de ce qui l'a dépassée (DCP-06). Rien d'autre que ces cinq sortes de données ne s'efface seul. */
@Service
@RequiredArgsConstructor
@Transactional
public class ConservationDonnees {

    /** La durée des justificatifs part de la fin de l'année scolaire de l'absence, ou de l'absence elle-même hors de toute année. */
    private static final String JUSTIFICATIFS = """
            FROM absence a WHERE a.etablissement_id = :ecole AND a.eleve_id IS NOT NULL AND a.document_justificatif IS NOT NULL AND a.date < :limite
            AND NOT EXISTS (SELECT 1 FROM annee_scolaire s WHERE s.etablissement_id = a.etablissement_id AND a.date BETWEEN s.date_debut AND s.date_fin AND s.date_fin >= :limite)""";
    private static final String MESSAGES = "FROM message_famille WHERE etablissement_id = :ecole AND cree_le < :limite";
    private static final String MESSAGES_ABSENCE = "FROM message_absence WHERE etablissement_id = :ecole AND date_absence < :limite";
    private static final String POINTAGES = "FROM pointage_entree WHERE etablissement_id = :ecole AND jour < :limite";
    /** Élèves partis dont il reste une photo ou des informations de santé. */
    private static final String ANCIENS = """
            FROM eleve e JOIN sortie_eleve s ON s.eleve_id = e.id WHERE e.etablissement_id = :ecole AND e.statut_scolarite = 'SORTI' AND s.date_sortie < :limite
            AND (e.photo IS NOT NULL OR EXISTS (SELECT 1 FROM sante_eleve x WHERE x.eleve_id = e.id))""";

    private final JdbcClient base;
    private final PreinscriptionService preinscriptions;
    private final StorageService fichiers;
    private final AuteurCourant auteur;

    /** Seulement ce qui s'efface, avec sa durée en mois. */
    @Transactional(readOnly = true)
    public Map<TypeDonneeConservee, Integer> actives() {
        Map<TypeDonneeConservee, Integer> durees = new EnumMap<>(TypeDonneeConservee.class);
        for (TypeDonneeConservee type : TypeDonneeConservee.values()) {
            if (type.isParDefaut()) {
                durees.put(type, type.getMoisProposes());
            }
        }
        base.sql("SELECT type, mois FROM duree_conservation WHERE etablissement_id = ?").param(TenantContext.get()).query((r, n) -> {
            TypeDonneeConservee type = TypeDonneeConservee.valueOf(r.getString("type"));
            Integer mois = r.getObject("mois", Integer.class);
            return mois == null ? durees.remove(type) : durees.put(type, mois);
        }).list();
        return durees;
    }

    @Transactional(readOnly = true)
    public List<DureeDto> lister() {
        Map<TypeDonneeConservee, Integer> actives = actives();
        return Arrays.stream(TypeDonneeConservee.values()).map(t -> new DureeDto(t, actives.get(t), t.getMoisProposes(), actives.containsKey(t) ? compter(t, actives.get(t)) : 0)).toList();
    }

    /** Ce que cette durée effacerait aujourd'hui. */
    @Transactional(readOnly = true)
    public long compter(TypeDonneeConservee type, int mois) {
        return switch (type) {
            case PREINSCRIPTIONS -> nombre("FROM preinscription WHERE etablissement_id = :ecole AND statut <> 'ACCEPTEE' AND deposee_le < :limite", mois);
            case JUSTIFICATIFS -> nombre(JUSTIFICATIFS, mois);
            case MESSAGES -> nombre(MESSAGES, mois) + nombre(MESSAGES_ABSENCE, mois);
            case ANCIENS_ELEVES -> nombre(ANCIENS, mois);
            case POINTAGES -> nombre(POINTAGES, mois);
        };
    }

    private long nombre(String depuis, int mois) {
        return requete("SELECT COUNT(*) " + depuis, mois).query(Long.class).single();
    }

    private JdbcClient.StatementSpec requete(String sql, int mois) {
        return base.sql(sql).param("ecole", TenantContext.get()).param("limite", LocalDate.now().minusMonths(mois));
    }

    public void regler(TypeDonneeConservee type, Integer mois) {
        UUID ecole = TenantContext.get();
        Integer avant = actives().get(type);
        base.sql("INSERT INTO duree_conservation (etablissement_id, type, mois) VALUES (:ecole, :type, :mois) ON CONFLICT (etablissement_id, type) DO UPDATE SET mois = :mois")
                .param("ecole", ecole).param("type", type.name()).param("mois", mois, java.sql.Types.INTEGER).update();
        if (!Objects.equals(avant, mois)) {
            auteur.tracer("DUREE_CONSERVATION", "Etablissement", ecole, type + " : " + texte(avant), type + " : " + texte(mois));
        }
    }

    private static String texte(Integer mois) {
        return mois == null ? "sans limite" : mois + " mois";
    }

    /** Chaque nuit. Le journal garde le nombre, jamais le contenu. */
    public void effacer() {
        actives().forEach((type, mois) -> {
            int efface = effacer(type, mois);
            if (efface > 0) {
                auteur.tracer("DONNEES_EFFACEES", "Etablissement", TenantContext.get(), null, type + " : " + efface + ", après " + mois + " mois");
            }
        });
    }

    private int effacer(TypeDonneeConservee type, int mois) {
        return switch (type) {
            case PREINSCRIPTIONS -> preinscriptions.effacerAnciennes(mois);
            case JUSTIFICATIFS -> justificatifs(mois);
            case MESSAGES -> requete("DELETE " + MESSAGES, mois).update() + requete("DELETE " + MESSAGES_ABSENCE, mois).update();
            case ANCIENS_ELEVES -> anciens(mois);
            case POINTAGES -> requete("DELETE " + POINTAGES, mois).update();
        };
    }

    /** L'absence et la décision restent ; le document s'en va. */
    private int justificatifs(int mois) {
        record Ligne(UUID id, String chemin) {
        }
        List<Ligne> lignes = requete("SELECT a.id, a.document_justificatif " + JUSTIFICATIFS, mois).query((r, n) -> new Ligne(r.getObject(1, UUID.class), r.getString(2))).list();
        for (Ligne l : lignes) {
            base.sql("UPDATE absence SET document_justificatif = NULL, nom_fichier_justificatif = NULL WHERE id = ?").param(l.id()).update();
        }
        // Un même document peut couvrir plusieurs cours : il part avec le dernier.
        lignes.stream().map(Ligne::chemin).distinct().filter(c -> base.sql("SELECT COUNT(*) FROM absence WHERE document_justificatif = ?").param(c).query(Long.class).single() == 0).forEach(fichiers::effacer);
        return lignes.size();
    }

    /** Photo, santé, et cartes imprimées, qui portent la photo. Le dossier scolaire et les bulletins restent. */
    private int anciens(int mois) {
        List<UUID> partis = requete("SELECT e.id " + ANCIENS, mois).query(UUID.class).list();
        for (UUID eleve : partis) {
            List<String> chemins = base.sql("SELECT photo FROM eleve WHERE id = :e AND photo IS NOT NULL UNION SELECT fichier_pdf FROM carte_eleve WHERE eleve_id = :e AND fichier_pdf IS NOT NULL").param("e", eleve).query(String.class).list();
            base.sql("DELETE FROM sante_eleve WHERE eleve_id = ?").param(eleve).update();
            base.sql("UPDATE eleve SET photo = NULL WHERE id = ?").param(eleve).update();
            base.sql("UPDATE carte_eleve SET fichier_pdf = NULL WHERE eleve_id = ?").param(eleve).update();
            chemins.stream().filter(c -> !c.isBlank()).forEach(fichiers::effacer);
        }
        return partis.size();
    }
}
