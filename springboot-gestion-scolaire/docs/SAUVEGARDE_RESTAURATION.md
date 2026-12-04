# Sauvegarde & reprise

## Sauvegarde automatique

Chaque jour à **1h du matin**, le backend exécute automatiquement une sauvegarde complète :
la base de données PostgreSQL (`pg_dump`, format `custom`, compressé) **et** les fichiers générés
(`app.storage.dir` : photos d'élèves, cartes PDF, logos, maquettes de bulletin), sous forme d'une
archive zip. Les deux parties partagent le même horodatage.

- Code : `com.gestionscolaire.backup.BackupService` (déclenché par
  `com.gestionscolaire.scheduler.SauvegardeSchedulerJob`).
- Fichiers produits, dans le répertoire de sauvegarde (`app.backup.dir`, par défaut `./backups` —
  configurable via `BACKUP_DIR`) :
  - `gestion_scolaire_AAAA-MM-JJ_HHmmss.dump` (base de données)
  - `gestion_scolaire_AAAA-MM-JJ_HHmmss_fichiers.zip` (contenu de `storage/`, absent si ce
    dossier est vide ou si l'archivage a échoué - n'empêche jamais la sauvegarde de la base)
- Rétention : les sauvegardes (base et fichiers) de plus de **30 jours**
  (`app.backup.retention-jours` / `BACKUP_RETENTION_JOURS`) sont automatiquement supprimées à
  chaque exécution réussie.
- Le mot de passe de connexion n'est jamais passé en argument de commande : il est transmis
  au sous-processus `pg_dump`/`pg_restore` via la variable d'environnement `PGPASSWORD`.
- En cas d'échec (binaire introuvable, base inaccessible, délai de 10 minutes dépassé...),
  l'erreur est journalisée (niveau `ERROR`) et le fichier partiel est supprimé ; l'application
  continue de fonctionner normalement (aucun impact sur le service en ligne).
- Les sauvegardes créées avant l'introduction de l'archive de fichiers (ou si l'archivage a
  échoué) n'ont que la base - c'est un état normal, signalé dans la liste de l'écran
  d'administration (`fichiersDisponibles=false`), pas une erreur.

### Variables d'environnement

| Variable                      | Rôle                                          | Défaut                  |
|--------------------------------|------------------------------------------------|--------------------------|
| `BACKUP_DIR`                   | Répertoire de stockage des sauvegardes          | `./backups`              |
| `BACKUP_RETENTION_JOURS`       | Nombre de jours de rétention                    | `30`                     |
| `PG_DUMP_PATH`                 | Chemin de l'exécutable `pg_dump`                | `pg_dump` (sur le PATH)   |
| `PG_RESTORE_PATH`              | Chemin de l'exécutable `pg_restore`             | `pg_restore` (sur le PATH) |
| `BACKUP_RESTART_AFTER_RESTORE` | Arrêt volontaire de l'appli après restauration  | `true`                   |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Connexion à la base (déjà utilisées par `spring.datasource`) | voir `application.yml` |

En déploiement Docker (`docker-compose.yml`), `pg_dump`/`pg_restore` (version 16, identique au
service `db`) sont installés dans l'image via le dépôt officiel PGDG (cf. `Dockerfile`), et
`app.backup.dir`/`app.storage.dir` sont montés sur des volumes nommés (`backup_data`,
`storage_data`) pour survivre à une recréation du conteneur, pas seulement à un `restart`.

### Déclencher une sauvegarde manuellement

Depuis l'écran d'administration (SUPER_ADMIN, `/ecole/sauvegardes`), bouton "Sauvegarder
maintenant" - équivalent à `POST /api/sauvegardes`. Recommandé avant toute opération risquée
(migration, montée de version, maintenance).

## Restauration

⚠️ La restauration **remplace les données existantes de tous les établissements** (la base est
partagée - cf. `docs/MULTI_ETABLISSEMENT.md`) et redémarre l'application.

### Procédure automatisée (recommandée)

Depuis l'écran d'administration (SUPER_ADMIN), menu "⋮" d'une sauvegarde → "Restaurer...". La
confirmation exige de taper exactement `RESTAURER`. Déroulé (`BackupService.restaurer`) :

1. **Snapshot de sécurité automatique** de l'état actuel (base + fichiers), pris avant toute
   écriture - son horodatage est renvoyé dans la réponse. S'il faut annuler une restauration
   faite par erreur, c'est ce snapshot qu'il faut restaurer (ou, si l'application ne redémarre
   plus du tout, via la procédure manuelle ci-dessous).
2. Fermeture du pool de connexions de l'application (évite que des connexions ouvertes ne
   bloquent les `DROP TABLE` du `pg_restore --clean --if-exists` qui suit).
3. `pg_restore` de la base depuis le `.dump` ciblé.
4. Si une archive de fichiers existe pour cette sauvegarde : le `storage/` actuel est **déplacé**
   (jamais supprimé) vers `storage/_avant_restauration_<horodatage>/`, puis l'archive est extraite
   à sa place.
5. L'application s'arrête volontairement (`System.exit`) pour repartir sur un état propre (pool
   de connexions, cache Hibernate, revalidation du schéma par Flyway) :
   - En Docker (`restart: unless-stopped`), le conteneur redémarre automatiquement en quelques
     secondes - recharger la page suffit.
   - En exécution directe (`mvn spring-boot:run`, sans superviseur), il faut la relancer
     manuellement - la réponse de l'API l'indique explicitement (`redemarrageAutomatique: false`).
   - Ce comportement est désactivable (`BACKUP_RESTART_AFTER_RESTORE=false`), par exemple pour
     les tests automatisés.

En cas d'échec à l'une des étapes 2-4, la réponse indique clairement l'échec et rappelle
l'horodatage du snapshot de sécurité de l'étape 1, à utiliser avec la procédure manuelle
ci-dessous si besoin.

### Procédure manuelle (filet de secours, si l'application ne démarre plus du tout)

Si l'application elle-même est inaccessible (base corrompue au point de ne plus démarrer,
restauration automatisée elle-même en échec), restaurer directement en ligne de commande sur le
serveur hébergeant la base :

```bash
PGPASSWORD="<mot_de_passe>" pg_restore \
  --host=<DB_HOST> --port=<DB_PORT> --username=<DB_USER> \
  --dbname=<DB_NAME> \
  --clean --if-exists \
  gestion_scolaire_AAAA-MM-JJ_HHmmss.dump
```

- `--clean --if-exists` : supprime les objets existants avant de les recréer, pour que la
  base retrouve exactement l'état de la sauvegarde (pas de résidus de données plus récentes).
- Si la commande affiche des erreurs du type « n'existe pas » pendant le `--clean`, c'est
  normal (objets absents de la base cible) et n'empêche pas la restauration de continuer.
- Pour les fichiers : décompresser `gestion_scolaire_AAAA-MM-JJ_HHmmss_fichiers.zip` à la place
  du répertoire `app.storage.dir` (le sauvegarder/renommer avant, par précaution).
- Redémarrer ensuite `springboot-gestion-scolaire` manuellement. Flyway vérifie au démarrage que
  le schéma restauré correspond aux migrations connues (`flyway_schema_history`) ; si la
  sauvegarde est antérieure à une migration déjà appliquée, relancer les migrations manquantes
  avant de redémarrer (`mvn flyway:migrate` ou démarrage normal, qui les applique automatiquement).

### Restaurer dans une base neuve (vérifier une sauvegarde sans risque)

```bash
createdb --host=<DB_HOST> --port=<DB_PORT> --username=<DB_USER> gestion_scolaire_verif
PGPASSWORD="<mot_de_passe>" pg_restore \
  --host=<DB_HOST> --port=<DB_PORT> --username=<DB_USER> \
  --dbname=gestion_scolaire_verif \
  gestion_scolaire_AAAA-MM-JJ_HHmmss.dump
```

Permet de vérifier qu'une sauvegarde est valide et complète sans toucher à la base de
production. Pointer temporairement `DB_NAME=gestion_scolaire_verif` pour inspecter les
données, puis supprimer la base de vérification (`dropdb gestion_scolaire_verif`).

### Vérifier le contenu d'une sauvegarde sans la restaurer

```bash
pg_restore --list gestion_scolaire_AAAA-MM-JJ_HHmmss.dump
```

Affiche la table des matières (tables, séquences, contraintes...) sans rien modifier en base.
