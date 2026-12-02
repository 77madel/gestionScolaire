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

## Lot 1 : Organisation pédagogique (fait)

Isolation appliquée pour `Niveau`, `Filiere`, `Matiere`, `Salle`, `Enseignant`, `Classe`,
`AffectationEnseignant`, `CreneauEdt`, `MatiereNiveau` :

- Les listes "sans filtre" (`findAll`, `rechercherParNom`) ne renvoient plus que les lignes de
  l'établissement courant (`findByEtablissementId` ajouté à chaque repository concerné).
- `findById` de chaque service appelle désormais `securityService.verifierMemeEtablissement(...)`,
  ce qui protège par la même occasion `update`/`deleteById` (qui appellent tous `findById` en
  premier) - un seul point de contrôle par entité suffit.

Vérifié avec un second établissement réel : lecture/modification/suppression d'un niveau ou
d'une salle d'un autre établissement → 403 ; listes correctement filtrées ; aucune régression
sur les données/l'établissement existants ; suite de tests existante toujours verte.

**Limite assumée pour ce lot** (`etablissement_id` non ajouté aux requêtes qui filtrent déjà par
un id parent) : `Classe.findByAnneeScolaire(id)`, `AffectationEnseignant.findByEnseignant/findByClasse`,
tous les `CreneauEdt.find...` (emploi du temps par classe/enseignant/salle), `MatiereNiveau.findByNiveau/
findByMatiere/findApplicables`, et `Niveau.niveauSuivant`. Dans l'usage normal, l'id parent transmis
appartient déjà à l'établissement de l'appelant (résolu via son année scolaire active) ; le gap
résiduel est : un appelant qui transmettrait délibérément un id appartenant à un *autre*
établissement obtiendrait quand même les données liées à cet id. À fermer si besoin en ajoutant
`etablissementId` à ces requêtes dérivées (ex. `findByClasseIdAndAnneeScolaireIdAndEtablissementId`).

## Prochains lots

2. Élèves, tuteurs, inscriptions, scolarité
3. Évaluations, notes, bulletins
4. Communication, notifications, cartes élèves, sorties

Même méthode : filtrer les listes "sans filtre" par `etablissement_id`, appeler
`verifierMemeEtablissement` dans `findById` de chaque service.

`SecurityService.verifierAffectationClasseMatiere` utilise encore
`etablissementRepository.findAll().stream().findFirst()` (hérité d'avant le multi-établissement) :
à corriger pour utiliser `TenantContext` lors du passage du module Évaluations.
