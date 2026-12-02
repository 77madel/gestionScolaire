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

## Lot 2 : Élèves, tuteurs, inscriptions, scolarité (fait)

Isolation appliquée pour `AnneeScolaire`, `Eleve`, `Tuteur`, `Inscription`, `CarteEleve`,
`Absence`, `DecisionFinAnnee`, `SortieEleve`, `PaiementScolarite`, `PieceJustificative` :

- Même méthode que le lot 1 (listes sans filtre → `findByEtablissementId` ; `findById` →
  `verifierMemeEtablissement`).
- **Correctif important** : `AnneeScolaireServiceImpl.findActive()` utilisait
  `findByStatut(ACTIVE)` sans filtre établissement - avec un deuxième établissement, ça pouvait
  renvoyer l'année active d'un *autre* établissement (comportement non déterministe dès que deux
  établissements ont chacun une année ACTIVE). Corrigé en `findByStatutAndEtablissementId`.
  `activer()` n'archive désormais que l'ancienne année active du même établissement.
- Tous les usages de `etablissementRepository.findAll().stream().findFirst()` dans
  `CarteEleveServiceImpl`, `AbsenceServiceImpl`, `DecisionFinAnneeServiceImpl` (logo de la carte,
  seuils d'alerte d'assiduité, seuil de passage) remplacés par
  `etablissementRepository.findById(TenantContext.get())`.
- `Tuteur.rechercher` (recherche globale tous élèves confondus) filtré par établissement.

Vérifié avec un second établissement réel : **l'année scolaire active de l'établissement A reste
inchangée même après création d'une année ACTIVE chez l'établissement B** (le bug qu'aurait
laissé `findByStatut` seul) ; 403 sur élève/tuteur/année scolaire d'un autre établissement ;
listes et recherche correctement filtrées ; suite de tests existante verte (2 tests ont dû être
mis à jour pour mocker `SecurityService`, sans changer ce qu'ils vérifient).

**Limite assumée** : pas de filtre établissement sur les requêtes déjà paramétrées par un id
parent (`Inscription.findByClasse`, `Absence` par créneau/élève, génération du récapitulatif
d'assiduité par classe...) - même gap résiduel que le lot 1. `Eleve.genererMatricule()` numérote
sa séquence sur `count()` global (tous établissements confondus) : un nouvel établissement ne
repart pas de 1 - cosmétique, pas un problème d'isolation (le matricule est unique par
établissement grâce à la contrainte composite).

## Lot 3 : Évaluations, notes, bulletins (fait)

Isolation appliquée pour `Evaluation`, `Note`, `Bulletin`, `BulletinMatiere`,
`ParametrageEvaluation`, `Periode` : `findById` de chaque service vérifie désormais
`verifierMemeEtablissement` (protège aussi `update`/`deleteById`). Ce module n'a pas de liste
"sans filtre" à corriger (toutes les listes existantes sont déjà paramétrées par classe/période/
élève) - cf. limite assumée ci-dessous.

Remplace les derniers `etablissementRepository.findAll().stream().findFirst()` hérités
d'avant le multi-établissement : `NoteServiceImpl.moyenneMatiere` (poids devoir/examen),
`BulletinServiceImpl.genererBulletin` (décimales, seuils de mention, maquette PDF, logo) et
`SecurityService.verifierAffectationClasseMatiere` (résolution de l'année scolaire active pour
vérifier qu'un enseignant est bien affecté à une classe/matière). Sans ce dernier correctif, un
enseignant de l'établissement B aurait pu être jugé "affecté" ou "non affecté" sur la base de
l'année scolaire active d'un *autre* établissement.

Vérifié avec un second établissement réel : 403 sur le paramétrage d'évaluation d'un autre
établissement ; aucune régression sur les évaluations/notes/bulletins/périodes existants (admin
et enseignant) ; suite de tests verte (2 tests mis à jour pour mocker `SecurityService` ou
adapter le stub `etablissementRepository.findById` à la place de `findAll`, sans changer ce
qu'ils vérifient).

**Limite assumée** (même gap résiduel que les lots précédents) : pas de filtre établissement sur
les requêtes déjà paramétrées par un id parent (`Evaluation.findByClasseEtPeriode`,
`Note.findByEleve`, `Bulletin.findByEleve`/`classementClasse`...).

## Prochain lot

4. Communication, notifications, cartes élèves, sorties

Même méthode : filtrer les listes "sans filtre" par `etablissement_id`, appeler
`verifierMemeEtablissement` dans `findById` de chaque service.
