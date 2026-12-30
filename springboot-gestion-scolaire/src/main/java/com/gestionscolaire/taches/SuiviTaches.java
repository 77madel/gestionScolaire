package com.gestionscolaire.taches;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import com.gestionscolaire.taches.TachesDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Quelles tâches travaillent dans l'école, et ce qu'elles ont donné (cahier V2, § 5.1). */
@Service
@RequiredArgsConstructor
@Transactional
public class SuiviTaches {

    /** Essais ratés de suite avant de prévenir la direction. */
    public static final int ESSAIS = 3;
    private static final int JOURS_GARDES = 90, JOURS_MONTRES = 30;
    /** Une tâche qui repasse chaque minute n'écrit pas chaque minute. */
    private static final int MINUTES_ENTRE_ECRITURES = 10;

    private final JdbcClient base;
    private final AuteurCourant auteur;
    private final NotificationInterneService notifications;

    /** Ce qui est arrêté dans toutes les écoles : une seule lecture par passage. */
    @Transactional(readOnly = true)
    public Set<UUID> ecolesSans(TacheAuto tache) {
        return new HashSet<>(base.sql("SELECT etablissement_id FROM tache_arretee WHERE code = ?").param(tache.name()).query(UUID.class).list());
    }

    public void reussite(TacheAuto tache) {
        LocalDateTime maintenant = LocalDateTime.now();
        base.sql("""
                INSERT INTO execution_tache AS e (etablissement_id, code, jour, derniere_le, reussie) VALUES (:ecole, :code, :jour, :le, TRUE)
                ON CONFLICT (etablissement_id, code, jour) DO UPDATE SET derniere_le = :le, reussie = TRUE WHERE NOT e.reussie OR e.derniere_le < :avant""")
                .param("ecole", TenantContext.get()).param("code", tache.name()).param("jour", maintenant.toLocalDate()).param("le", maintenant).param("avant", maintenant.minusMinutes(MINUTES_ENTRE_ECRITURES)).update();
    }

    /** essai : le combientième échec de suite. */
    public void echec(TacheAuto tache, RuntimeException erreur, int essai) {
        LocalDateTime maintenant = LocalDateTime.now();
        String texte = erreur instanceof RegleGestionException ? erreur.getMessage() : "Erreur technique (" + erreur.getClass().getSimpleName() + ")";
        base.sql("""
                INSERT INTO execution_tache AS e (etablissement_id, code, jour, derniere_le, reussie, echecs, erreur) VALUES (:ecole, :code, :jour, :le, FALSE, 1, :erreur)
                ON CONFLICT (etablissement_id, code, jour) DO UPDATE SET derniere_le = :le, reussie = FALSE, echecs = e.echecs + 1, erreur = :erreur""")
                .param("ecole", TenantContext.get()).param("code", tache.name()).param("jour", maintenant.toLocalDate()).param("le", maintenant)
                .param("erreur", texte.length() > 300 ? texte.substring(0, 300) : texte).update();
        if (essai == ESSAIS) {
            notifications.signalerALaDirection("Tâche automatique en échec", "« " + tache.getLibelle() + " » n'a pas réussi après " + ESSAIS + " essais. Voyez la page des tâches automatiques.", "/ecole/automatismes");
        }
    }

    /** La trace ne se garde pas sans fin. */
    public void nettoyer() {
        base.sql("DELETE FROM execution_tache WHERE jour < ?").param(LocalDate.now().minusDays(JOURS_GARDES)).update();
    }

    private record Arret(TacheAuto code, LocalDateTime le, String par) {
    }

    private record Jour(TacheAuto code, LocalDate jour, LocalDateTime le, boolean reussie, int echecs, String erreur) {
    }

    @Transactional(readOnly = true)
    public List<TacheDto> lister() {
        UUID ecole = TenantContext.get();
        Map<TacheAuto, Arret> arrets = base.sql("SELECT t.code, t.arretee_le, u.prenom || ' ' || u.nom AS par FROM tache_arretee t LEFT JOIN utilisateur u ON u.id = t.arretee_par_id WHERE t.etablissement_id = ?").param(ecole)
                .query((r, n) -> new Arret(TacheAuto.valueOf(r.getString("code")), r.getObject("arretee_le", LocalDateTime.class), r.getString("par"))).list().stream().collect(Collectors.toMap(Arret::code, a -> a));
        Map<TacheAuto, List<Jour>> jours = base.sql("SELECT * FROM execution_tache WHERE etablissement_id = ? ORDER BY jour DESC").param(ecole)
                .query((r, n) -> new Jour(TacheAuto.valueOf(r.getString("code")), r.getObject("jour", LocalDate.class), r.getObject("derniere_le", LocalDateTime.class), r.getBoolean("reussie"), r.getInt("echecs"), r.getString("erreur")))
                .list().stream().collect(Collectors.groupingBy(Jour::code));
        LocalDate debut = LocalDate.now().minusDays(JOURS_MONTRES);
        return Arrays.stream(TacheAuto.values()).map(t -> {
            Arret arret = arrets.get(t);
            List<Jour> siens = jours.getOrDefault(t, List.of());
            Jour dernier = siens.isEmpty() ? null : siens.get(0);
            return new TacheDto(t, t.getGroupe(), t.getLibelle(), t.getDescription(), t.getQuand(), t.getLien(), arret == null, arret == null ? null : arret.le(), arret == null ? null : arret.par(),
                    dernier == null ? null : dernier.le(), dernier == null ? null : dernier.reussie(), dernier == null || dernier.reussie() ? null : dernier.erreur(),
                    siens.stream().filter(j -> j.echecs() > 0 && !j.jour().isBefore(debut)).map(j -> new EchecDto(j.jour(), j.echecs(), j.reussie(), j.erreur())).toList());
        }).toList();
    }

    public void regler(TacheAuto tache, boolean active) {
        UUID ecole = TenantContext.get();
        int change = active ? base.sql("DELETE FROM tache_arretee WHERE etablissement_id = ? AND code = ?").params(ecole, tache.name()).update()
                : base.sql("INSERT INTO tache_arretee (etablissement_id, code, arretee_le, arretee_par_id) VALUES (:ecole, :code, now(), :par) ON CONFLICT DO NOTHING").param("ecole", ecole).param("code", tache.name()).param("par", auteur.id()).update();
        if (change > 0) {
            auteur.tracer(active ? "TACHE_ACTIVEE" : "TACHE_ARRETEE", "TacheAutomatique", ecole, null, tache.getLibelle());
        }
    }
}
