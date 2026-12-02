# Multi-établissement

## Décisions prises

- **Une seule base partagée**, pas une base (ni un schéma) par établissement. Chaque table
  métier porte une colonne `etablissement_id` (approche "colonne de partition").
- **Login reste unique globalement** (pas de "code établissement" à saisir à la connexion).
  Deux établissements ne peuvent donc pas avoir chacun un compte avec le même login.
- **Création d'établissement = opération interne**, pas d'inscription publique pour le moment.
  `POST /api/etablissement/creer-avec-admin` (réservé à ADMINISTRATEUR) crée l'établissement et
  son tout premier compte administrateur en une seule opération atomique.
- **Isolation appliquée côté application**, pas par un mécanisme Hibernate automatique
  (`@TenantId`/multi-tenancy). Raison : `Utilisateur` doit rester interrogeable par login
  *avant* qu'on sache à quel établissement il appartient (connexion), ce qui est incompatible
  avec un filtre automatique appliqué à toutes les requêtes de cette entité.

## Ce qui est en place (fondation)

- `V32__multi_etablissement.sql` : ajoute `etablissement_id` (NOT NULL, FK vers `etablissement`)
  à toutes les tables métier, rattachant les données existantes à l'unique établissement actuel.
  Rend composites les contraintes d'unicité qui devaient le devenir (code matière, libellé
  niveau, matricule élève/enseignant, numéro de reçu...).
- `EntiteEtablissement` (`@MappedSuperclass`) : toute entité métier en hérite. Son champ
  `etablissementId` est renseigné automatiquement à la création (`@PrePersist`) à partir de
  `TenantContext`, sans qu'aucun service n'ait besoin de le faire explicitement.
- `TenantContext` : `ThreadLocal<UUID>` portant l'établissement de la requête HTTP en cours.
  Posé par `JwtAuthenticationFilter` à partir du jeton (claim `etablissementId`, renseigné à la
  connexion), nettoyé dans un `finally` après chaque requête.
- `SecurityService.verifierMemeEtablissement(UUID)` : à appeler avant toute lecture/modification
  d'une ressource par id, pour refuser l'accès si elle appartient à un autre établissement.
- Cas de bootstrap (aucun `TenantContext` ne peut exister) traités explicitement :
  - `EtablissementServiceImpl.creerAvecPremierAdmin` : l'`etablissementId` du premier admin est
    celui de l'établissement qu'on vient tout juste de créer.
  - `RefreshTokenService.creer` : à la connexion, l'`etablissementId` du jeton de rafraîchissement
    est celui de l'utilisateur qui se connecte (pas du `TenantContext`, qui n'existe pas encore).
  - `BulletinSchedulerJob` (tâche planifiée, hors requête HTTP) : itère sur tous les
    établissements et pose lui-même `TenantContext` pour chacun avant de générer ses bulletins.
- `EtablissementServiceImpl.getConfiguration()` résout désormais l'établissement de la requête
  en cours (`TenantContext`), plus "le premier trouvé en base".

## Ce qui N'EST PAS encore fait

**Aucun module n'applique encore l'isolation en lecture.** Concrètement : aujourd'hui, un
administrateur de l'établissement A peut toujours lire/modifier une ressource (élève, classe,
note...) de l'établissement B s'il en connaît l'id, car aucun repository/contrôleur n'appelle
encore `verifierMemeEtablissement`. Tant qu'il n'existe qu'un seul établissement en pratique,
cela ne change rien d'observable. Dès qu'un deuxième établissement existe réellement, cette
isolation doit être ajoutée module par module (lots, à l'image du travail de traduction) :

1. Organisation pédagogique (classes, niveaux, filières, matières, salles, enseignants,
   affectations, emploi du temps)
2. Élèves, tuteurs, inscriptions, scolarité
3. Évaluations, notes, bulletins
4. Communication, notifications, cartes élèves, sorties

Pour chaque module : filtrer les listes par `etablissement_id` (ajouter `AndEtablissementId` aux
requêtes dérivées Spring Data concernées) et appeler `verifierMemeEtablissement` dans les
contrôleurs sur les accès par id.

`SecurityService.verifierAffectationClasseMatiere` utilise encore
`etablissementRepository.findAll().stream().findFirst()` (hérité d'avant le multi-établissement) :
à corriger pour utiliser `TenantContext` lors du passage du module Évaluations.
