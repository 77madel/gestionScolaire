package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.Role;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Compte de connexion à l'application (tous profils confondus).
 */
@Entity
@Table(name = "utilisateur")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@SQLDelete(sql = "UPDATE utilisateur SET supprime = true, date_suppression = now() WHERE id = ?")
@SQLRestriction("supprime = false")
// SUPER_ADMIN est un rôle plateforme, pas rattaché à un établissement en particulier (cf.
// UtilisateurServiceImpl) : contrairement à toute autre entité EntiteEtablissement, ce lien peut
// donc être absent pour ce seul rôle - cf. V41__utilisateur_etablissement_nullable.sql.
@AttributeOverride(name = "etablissementId", column = @Column(name = "etablissement_id", nullable = true, updatable = false))
public class Utilisateur extends EntiteSupprimable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(nullable = false, unique = true, length = 100)
    private String login;

    @Column(name = "mot_de_passe_hash", nullable = false, length = 255)
    private String motDePasseHash;

    @Column(unique = true, length = 150)
    private String email;

    @Column(length = 20)
    private String telephone;

    /** Chemin relatif (cf. StorageService) de la photo de profil - optionnelle, modifiable depuis Mon compte. */
    @Column(length = 255)
    private String photo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Role role;

    @Column(name = "statut_actif", nullable = false)
    @Builder.Default
    private Boolean statutActif = Boolean.TRUE;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation;

    @Column(name = "derniere_connexion")
    private LocalDateTime derniereConnexion;

    /** Session active (un seul appareil connecté à la fois) : renouvelée à chaque connexion, elle
     * invalide immédiatement les jetons des autres appareils - cf. AuthController.login et
     * JwtAuthenticationFilter. */
    @Column(name = "session_id")
    private UUID sessionId;

    /** Compte créé avec un mot de passe généré automatiquement : doit en choisir un nouveau avant
     * de pouvoir faire autre chose - cf. JwtAuthenticationFilter/UtilisateurServiceImpl.creerAvecMotDePasseGenere. */
    @Column(name = "mot_de_passe_a_changer", nullable = false)
    @Builder.Default
    private boolean motDePasseAChanger = false;

    /** Dernier jour d'accès, connu d'avance (fin de contrat, départ) ; null : pas de fin. */
    @Column(name = "fin_acces")
    private LocalDate finAcces;

    /** Un code provisoire reçu par SMS ne sert plus après cette date ; null une fois le mot de passe choisi. */
    @Column(name = "code_provisoire_expire_le")
    private LocalDateTime codeProvisoireExpireLe;

    /** Protection contre le brute force (cf. TentativeConnexionListener) : remis à zéro à chaque
     * connexion réussie. N'est jamais exposé au client, uniquement consulté/modifié côté serveur. */
    @Column(name = "tentatives_echouees_connexion", nullable = false)
    @Builder.Default
    private int tentativesEchoueesConnexion = 0;

    /** Non null tant que le compte est temporairement verrouillé après trop d'échecs successifs -
     * cf. CustomUserDetailsService/CustomUserDetails.isAccountNonLocked(). */
    @Column(name = "verrouille_jusqua")
    private LocalDateTime verrouilleJusqua;

    /** Faux aussi quand le dernier jour d'accès est passé, sans attendre la tâche de nuit qui ferme le compte. */
    public boolean accesOuvert() {
        return Boolean.TRUE.equals(statutActif) && (finAcces == null || !finAcces.isBefore(LocalDate.now()));
    }

    /** La connexion cherche un compte sans connaître son établissement, et un transfert nomme les agents des deux. */
    @Override
    protected boolean partagee() {
        return true;
    }
}
