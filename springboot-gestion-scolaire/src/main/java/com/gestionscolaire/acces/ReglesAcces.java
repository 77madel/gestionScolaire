package com.gestionscolaire.acces;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutScolarite;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Ce qui change d'un type d'établissement à l'autre dans la sécurité ; le reste est commun (SecuriteConnexion). */
public interface ReglesAcces {

    boolean concerne(Etablissement etablissement);

    /** Mot employé dans les messages : « l'école », « l'université ». */
    String nom();

    /** Longueur minimale du mot de passe du personnel ; 0 pour garder la règle du socle. */
    int longueurMotDePasse();

    /** Comptes soumis à la double authentification quel que soit leur rôle, quand la direction l'a demandé. */
    Set<UUID> comptesSensibles(UUID etablissementId);

    /** Droit du compte connecté sur une adresse ; vide si les règles habituelles de SecurityConfig décident. */
    Optional<Boolean> autorise(String login, String methode, String chemin);

    /** Rôles créés par la direction, dans l'ordre de leur nom. */
    List<RoleCree> rolesCrees(UUID etablissementId);

    /** Par compte, le rôle créé qui remplace les droits de son type de compte. */
    Map<UUID, RoleCree> rolesPrincipaux(UUID etablissementId);

    /** Donne ce rôle au compte à la place du précédent ; null pour revenir aux droits de son type de compte. */
    void donnerRole(Utilisateur utilisateur, UUID roleId);

    /** Élèves que voit un compte limité à une partie de l'établissement ; vide s'il les voit tous. */
    default Optional<Page<Eleve>> elevesVisibles(StatutScolarite statut, String motCle, Pageable pageable) {
        return Optional.empty();
    }

    /** Vrai si ce compte ne doit voir d'un élève que son nom, sa photo et sa classe. */
    default boolean identiteSeule(Utilisateur utilisateur) {
        return false;
    }
}
