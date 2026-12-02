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

## Lot 4 : Communication, discipline, cours en ligne, comptes (fait)

Isolation appliquée pour `Notification`, `Utilisateur`, `IncidentDiscipline`,
`LettreAvertissement`, `Cours`, `Chapitre`, `Support`, `Devoir`, `DevoirSoumission` :
`findById` de chaque service vérifie désormais `verifierMemeEtablissement`.

- **`Utilisateur`** (le plus sensible - écran admin "Gestion des comptes") : `findAll()`,
  `findByRole()` (avec et sans pagination) ne renvoient plus que les comptes de l'établissement
  courant (`findByEtablissementId`/`findByRoleAndEtablissementId` ajoutés au repository).
  `findById` ET `findByLogin` (utilisé par `GET /api/utilisateurs/login/{login}`, un endpoint
  admin distinct du chemin d'authentification qui interroge le repository directement sans
  passer par ce service) refusent désormais l'accès à un compte d'un autre établissement.
  `MonCompteController` (consultation/modification de son propre profil) n'est pas affecté : il
  résout toujours l'utilisateur connecté via son propre login, donc toujours le même établissement.
- Derniers `etablissementRepository.findAll().stream().findFirst()` hérités d'avant le
  multi-établissement, dans `LettreAvertissementServiceImpl.genererApercu`/`generer` (résolution
  du modèle de lettre et de l'année scolaire active pour la classe de l'élève), remplacés par
  `etablissementRepository.findById(TenantContext.get())`.
- `Cours`/`Chapitre`/`Support`/`Devoir`/`DevoirSoumission` (espace "Cours en ligne") avaient déjà
  `SecurityService` injecté pour restreindre un enseignant à ses propres cours/devoirs
  (`verifierProprietaireCours`/`verifierProprietaireDevoir`) - ce contrôle reste inchangé et
  complète (il ne remplace pas) le nouveau contrôle d'établissement sur `findById`, qui lui
  s'applique à tout rôle (y compris un élève consultant un cours).
- `NotificationInterne` (messagerie interne élève/enseignant) : déjà sans risque avant ce lot -
  toujours résolue via l'id du destinataire connecté côté serveur, avec un contrôle de
  propriétaire explicite dans `marquerLue`. Aucune modification nécessaire.
- `RefreshToken` : aucune action nécessaire (recherché par jeton aléatoire, pas de liste).

Vérifié avec un second établissement réel : liste `/api/utilisateurs` correctement filtrée dans
les deux sens (6 comptes préexistants de l'établissement A restent visibles et inchangés,
l'établissement B n'en voit qu'un, le sien) ; 403 confirmé sur `Utilisateur` (`findById` et
`findByLogin`), `Notification` et `IncidentDiscipline` d'un autre établissement ; suite de tests
verte (60 tests, aucune régression, les 2 échecs restants sont les tests Testcontainers déjà
connus en l'absence de Docker).

**Limite assumée** (même gap résiduel que les lots précédents - requêtes déjà paramétrées par un
id parent, non filtrées en plus par établissement) : `Cours.findByEnseignant`,
`Devoir.findByClasseIdAndAnneeScolaireId`, `Support.findByChapitre`, `IncidentDiscipline.findByEleve`.

**Gap non fermé par ce lot, documenté pour référence future** : `NotificationService.envoyerAnnonce`
et `findAnnonces` (diffusion groupée, table `Annonce`) n'ont pas de contrôle d'établissement - il
n'existe aujourd'hui aucun contrôleur dédié qui les expose indépendamment de `NotificationServiceImpl`
(la portée ETABLISSEMENT résout déjà ses destinataires via `anneeScolaireId`, qui doit appartenir
à l'établissement de l'appelant). `JournalAudit` reste, comme annoncé, dans la catégorie
"requêtes déjà paramétrées par un id parent" (`findByUtilisateur`, `findByEntite`), non traité.

## Bilan

Les 4 lots couvrent la totalité des ~39 entités métier identifiées. Le déploiement module par
module de l'isolation applicative (`SecurityService.verifierMemeEtablissement` sur chaque
`findById`, plus `findByEtablissementId` sur chaque liste "sans filtre") est terminé. Les seules
limites restantes sont celles documentées lot par lot ci-dessus : des requêtes déjà paramétrées
par un id parent (classe, élève, période...) qui ne vérifient pas en plus que cet id parent
appartient bien à l'établissement de l'appelant - un gap résiduel, pas une fuite immédiatement
exploitable par un utilisateur normal de l'application.

## Sauvegarde : rôle plateforme SUPER_ADMIN

La base étant partagée, une sauvegarde `pg_dump` complète contient les données de **tous** les
établissements - elle ne peut donc pas être confiée à l'administrateur d'un établissement
(`ADMINISTRATEUR`), qui verrait sinon les données de tous les autres établissements. Un rôle
plateforme `Role.SUPER_ADMIN`, au-dessus des établissements, a été introduit spécifiquement pour
ça (`V33__super_admin.sql`) :

- Seul `SUPER_ADMIN` peut accéder à `/api/sauvegardes/**` (`SecurityConfig`). Un `ADMINISTRATEUR`
  d'établissement y reçoit un 403.
- Ce compte doit bien exister en base (`etablissement_id` NOT NULL/FK depuis V32), mais son
  rattachement au premier établissement n'a aucun sens métier - c'est une contrainte technique,
  pas une appartenance. `SecurityConfig` le confirme en lui retirant l'accès en lecture aux
  données d'un établissement : la règle `GET /api/**`/`anyRequest()` catch-all n'autorise plus que
  les rôles d'établissement (`ADMINISTRATEUR`, `SECRETARIAT`, `RESPONSABLE_PEDAGOGIQUE`,
  `ENSEIGNANT`, `PARENT`, `ELEVE`), `SUPER_ADMIN` n'y figure pas. Seuls `/api/sauvegardes/**` et
  `/api/mon-compte/**` (son propre profil, pour changer son mot de passe) lui restent ouverts.
- `UtilisateurServiceImpl` interdit explicitement toute création/modification avec
  `role = SUPER_ADMIN` (`create`/`update`), et refuse de faire apparaître ce compte dans
  `findAll`/`findByRole`/`findById`/`findByLogin`, même pour l'administrateur de l'établissement
  auquel il est techniquement rattaché - sinon cet administrateur aurait pu le voir, le désactiver
  ou le supprimer depuis l'écran de gestion des utilisateurs.
- Identifiants de ce compte : login `super.admin` (mot de passe de test habituel). Créé une seule
  fois par la migration ; aucun flux applicatif ne permet d'en créer un second.

Vérifié avec le compte réel : connexion OK, déclenchement/téléchargement d'une sauvegarde réelle
OK (200), 403 pour l'administrateur d'établissement sur `/api/sauvegardes`, 403 pour `SUPER_ADMIN`
sur `/api/eleves` (ne doit rien voir d'un établissement), compte absent de la liste
`/api/utilisateurs` de l'établissement auquel il est technique rattaché, 403 en consultation directe
par id/login depuis ce même établissement, 403 sur une tentative de création d'un second compte
`SUPER_ADMIN` via `/api/utilisateurs`. Suite de tests verte (60 tests, mêmes 2 échecs Docker
préexistants).

## Écran plateforme : inscription et pilotage des établissements (SUPER_ADMIN)

Écran dédié (`/plateforme/etablissements`, menu réduit à ce seul rôle) pour que `SUPER_ADMIN`
inscrive un nouvel établissement et pilote ceux existants - fonctionnalités qui nécessitaient
jusque-là `curl` à la main. Changements :

- **Inscription déplacée** : `POST /api/etablissement/creer-avec-admin` était réservé à
  `ADMINISTRATEUR` (choix fait avant l'existence de `SUPER_ADMIN`, cf. plus haut
  "Création d'établissement = opération interne"). Devenu réservé à `SUPER_ADMIN` uniquement -
  cohérent avec le rôle plateforme : un administrateur d'établissement ne doit pas pouvoir créer
  d'autres établissements.
- **Liste plateforme** : `GET /api/etablissement/tous` (`SUPER_ADMIN` uniquement) renvoie tous les
  établissements (nom, statut, date de création, nombre de comptes hors `SUPER_ADMIN`). Distinct de
  `GET /api/etablissement` (`getConfiguration`), qui reste la configuration de l'établissement de
  la requête en cours, pour l'administrateur de CET établissement.
- **Activation/désactivation** : `Etablissement.statutActif` (+ `dateCreation`, ajoutés en V34).
  `POST /api/etablissement/{id}/activer`/`desactiver` (`SUPER_ADMIN` uniquement).
  `CustomUserDetailsService` bloque désormais la connexion de TOUS les comptes d'un établissement
  désactivé (`SUPER_ADMIN` exempté - son rattachement à un établissement n'est que la contrainte
  technique de clé étrangère sur `utilisateur.etablissement_id`, pas une appartenance réelle).
- **Suppression** : `DELETE /api/etablissement/{id}` déplacé de `ADMINISTRATEUR` à `SUPER_ADMIN`
  uniquement. Supprimait auparavant la ligne `etablissement` seule, en échouant systématiquement
  (violation de clé étrangère - 409) dès que l'établissement avait la moindre donnée, ce qui est
  TOUJOURS le cas puisque `creer-avec-admin` crée au moins un compte administrateur avec. V35
  passe en `ON DELETE CASCADE` les 38 contraintes `fk_*_etablissement` posées en V32 : supprimer
  un établissement supprime désormais réellement toutes ses données en une seule opération.
- **Faille corrigée au passage** : `EtablissementServiceImpl.findById` (donc `update`,
  `uploaderLogo`, `uploaderMaquetteBulletin`, et les deux endpoints de téléchargement qui l'appellent)
  n'avait AUCUNE vérification d'appartenance - un administrateur de l'établissement A pouvait
  modifier, supprimer le logo de, ou remplacer la maquette de bulletin de n'importe quel AUTRE
  établissement en devinant son id. Fermé par `SecurityService.verifierMemeEtablissementOuSuperAdmin`
  (variante de `verifierMemeEtablissement` pour `Etablissement` lui-même, dont l'id de la ressource
  EST l'id de l'établissement - pas de colonne `etablissementId` séparée - avec un bypass pour
  `SUPER_ADMIN`, qui doit pouvoir gérer n'importe quel établissement).

Vérifié avec un second établissement réel créé via le nouvel écran : 403 pour un administrateur
d'établissement sur `creer-avec-admin`/`GET /tous`/activer/désactiver/suppression ; 200 pour
`SUPER_ADMIN` sur ces mêmes opérations ; 403 pour l'administrateur de l'établissement A sur un
`PUT` visant l'établissement B (faille ci-dessus), 200 sur le sien ; connexion de l'administrateur
de l'établissement B bloquée (401) immédiatement après désactivation, rétablie après réactivation ;
suppression réelle de l'établissement B (sa ligne et tout son admin ont disparu, vérifié par
re-connexion impossible) sans régression sur l'établissement A ; suite de tests verte (60 tests,
mêmes 2 échecs Docker préexistants).

## Couverture de tests de l'isolation et du rôle plateforme

Toute la logique ci-dessus (lots 1-4, `SUPER_ADMIN`, écran plateforme) n'avait été vérifiée qu'à la
main via `curl`, sans aucun test automatisé - un refactor ultérieur aurait pu rouvrir une fuite
cross-tenant sans que la suite de tests le détecte. Ajouté :

- `SecurityServiceTest` : `verifierMemeEtablissement` (refuse sans `TenantContext`, refuse entre
  deux établissements différents, autorise sur le même) et `verifierMemeEtablissementOuSuperAdmin`
  (le bypass `SUPER_ADMIN` fonctionne même sans `TenantContext` résolu ; un rôle normal retombe
  bien sur la vérification stricte).
- `UtilisateurServiceImplTest` (n'existait pas) : `create`/`update` refusent `role = SUPER_ADMIN` ;
  `findById`/`findByLogin` refusent dès que le compte trouvé est `SUPER_ADMIN`, sans même appeler
  `SecurityService` (le rejet est sur le rôle, pas sur l'établissement) ; `findByRole(SUPER_ADMIN)`
  refusé ; `findAll` délègue bien à `findByEtablissementIdAndRoleNot(etablissementCourant, SUPER_ADMIN)`.
- `EtablissementServiceImplTest` (n'existait pas) : `findById` délègue bien à
  `verifierMemeEtablissementOuSuperAdmin` ; `create`/`creerAvecPremierAdmin` activent et horodatent
  le nouvel établissement, et rattachent le premier admin au bon établissement avec le rôle
  `ADMINISTRATEUR` ; `update` préserve `statutActif`/`dateCreation` de l'existant même quand l'entité
  reçue du mapper ne les porte pas (sans ce test, un futur changement du DTO de configuration
  pourrait silencieusement réactiver/désactiver un établissement) ; `activer`/`desactiver` basculent
  bien `statutActif`.
- `CustomUserDetailsServiceTest` (n'existait pas) : connexion désactivée si le compte OU son
  établissement est désactivé, mais jamais pour `SUPER_ADMIN` même si son établissement technique
  de rattachement est désactivé ; `UsernameNotFoundException` si le login n'existe pas.

85 tests au total (60 + 25 nouveaux), 0 échec hors des 2 tests Testcontainers déjà connus
(absence de Docker dans cet environnement).

## Lot 5 : fermeture des gaps résiduels "requête déjà paramétrée par un id parent" (fait)

Chaque lot 1-4 documentait la même limite assumée : une liste filtrée par un id parent fourni par
l'appelant (`classeId`, `eleveId`, `enseignantId`, `creneauId`...) ne vérifiait pas en plus que cet
id appartient à l'établissement de l'appelant - un appelant qui transmettrait délibérément l'id
d'un *autre* établissement obtenait quand même les données liées à cet id. Tous les endpoints
GET concernés exposent ce paramètre directement (`@PathVariable`/`@RequestParam`), accessible à
tout rôle authentifié (la lecture est ouverte par défaut, cf. `SecurityConfig`) : le gap était
réellement exploitable, pas seulement théorique.

Fermé pour chaque méthode listée dans les lots 1-4, en ajoutant `etablissementId` à la requête
(nouvelle méthode de repository `...AndEtablissementId`, ou paramètre ajouté à la `@Query`
existante) et en faisant passer `TenantContext.get()` depuis le service :

- **Lot 1** : `Classe.findByAnneeScolaire`/`findByNiveauEtAnnee`, `AffectationEnseignant.findByEnseignant`/`findByClasse`,
  tous les `CreneauEdt.find...` consultés par l'écran EDT (classe/enseignant/salle/jour),
  `MatiereNiveau.findByNiveau`/`findByMatiere`/`findApplicables`, `Niveau.niveauSuivant`.
- **Lot 2** : `Inscription.findByClasse`, `Absence.historiqueEleve`/`findModificationsPonctuellesClasse`/
  `findAppelExistant`, le récapitulatif d'assiduité par classe (`genererRecapitulatifClasse`).
- **Lot 3** : `Evaluation.findByClasseEtPeriode`, `Note.findByEleve`, `Bulletin.findByEleve`/
  `findByElevePublies`/`classementClasse`.
- **Lot 4** : `Cours.findByEnseignant`, `Devoir.findByEnseignant`, `Support.findByChapitre`,
  `IncidentDiscipline.findByEleve`, `JournalAudit.findByUtilisateur`/`findByEntite`,
  `NotificationService.findAnnonces`/`envoyerAnnonce` (portée ETABLISSEMENT) - ce dernier était le
  "gap non fermé, documenté pour référence future" du lot 4, fermé ici.

**Corrigé au passage, catégorie différente** (écriture/génération, pas lecture) : plusieurs méthodes
résolvaient un id parent via le repository directement (`classeRepository.findById(...)`,
`periodeRepository.findById(...)`, `eleveRepository.findById(...)`) sans jamais appeler
`securityService.verifierMemeEtablissement(...)` dessus, contrairement au `findById` du service
correspondant qui lui l'appelle. Un utilisateur de l'établissement A aurait donc pu déclencher une
écriture (génération d'un créneau EDT, génération d'un bulletin) ciblant une classe/période/élève
d'un *autre* établissement. Fermé dans `CreneauEdtServiceImpl.genererPourClasse` et
`BulletinServiceImpl.genererBulletin`/`genererPourNiveau`/`genererRecapitulatifClassePdf` en
ajoutant l'appel manquant.

**Limite restante, volontairement non traitée** : la correction porte sur le filtrage des
*listes*. Un `findById` isolé sur une ressource dont l'id parent (ex. `Note.evaluation`,
`Bulletin.classe`) appartiendrait à un autre établissement reste protégé par le `verifierMemeEtablissement`
déjà posé sur l'entité elle-même (chaque entité a son propre `etablissementId`), donc aucun gap
de ce type ne subsiste - cette limite ne concernait que les listes.

Vérifié avec un second établissement réel : `JournalAudit.findByUtilisateur`/`findByEntite`
(aucune donnée annexe nécessaire, le compte admin du nouvel établissement suffit) et
`Classe.findByAnneeScolaire`/`Inscription.findByClasse`/`AffectationEnseignant.findByClasse`
(année scolaire/niveau/classe de test insérés directement) renvoient désormais une liste vide pour
l'établissement A sur les id de l'établissement B, et les bonnes données pour l'établissement B
sur ses propres id - sans régression sur les données existantes de l'établissement A. Les deux
patterns de requête utilisés dans ce lot (méthode dérivée Spring Data, `@Query` JPQL manuelle)
sont ainsi couverts ; le reste des méthodes suit mécaniquement le même motif déjà éprouvé dans les
lots précédents. Suite de tests verte (85 tests, mêmes 2 échecs Docker préexistants ; quelques
stubs de `BulletinServiceImplTest`/`NotificationServiceImplTest` adaptés aux nouvelles signatures
de repository, sans changer ce qu'ils vérifient).
