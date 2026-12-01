# Sauvegarde & reprise

## Sauvegarde automatique

Chaque jour à **1h du matin**, le backend exécute automatiquement une sauvegarde complète
de la base de données PostgreSQL via `pg_dump` (format `custom`, compressé).

- Code : `com.gestionscolaire.backup.BackupService` (déclenché par
  `com.gestionscolaire.scheduler.SauvegardeSchedulerJob`).
- Fichiers produits : `gestion_scolaire_AAAA-MM-JJ_HHmmss.dump` dans le répertoire de
  sauvegarde (`app.backup.dir`, par défaut `./backups` — configurable via la variable
  d'environnement `BACKUP_DIR`).
- Rétention : les sauvegardes de plus de **30 jours** (`app.backup.retention-jours` /
  `BACKUP_RETENTION_JOURS`) sont automatiquement supprimées à chaque exécution réussie.
- Le mot de passe de connexion n'est jamais passé en argument de commande : il est transmis
  au sous-processus `pg_dump` via la variable d'environnement `PGPASSWORD`.
- En cas d'échec (binaire `pg_dump` introuvable, base inaccessible, délai de 10 minutes
  dépassé...), l'erreur est journalisée (niveau `ERROR`) et le fichier partiel est supprimé ;
  l'application continue de fonctionner normalement (aucun impact sur le service en ligne).

### Variables d'environnement

| Variable                 | Rôle                                         | Défaut              |
|---------------------------|-----------------------------------------------|----------------------|
| `BACKUP_DIR`               | Répertoire de stockage des sauvegardes        | `./backups`          |
| `BACKUP_RETENTION_JOURS`   | Nombre de jours de rétention                  | `30`                 |
| `PG_DUMP_PATH`             | Chemin de l'exécutable `pg_dump`              | `pg_dump` (sur le PATH) |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Connexion à la base (déjà utilisées par `spring.datasource`) | voir `application.yml` |

### Déclencher une sauvegarde manuellement

Avant une opération risquée (migration, montée de version, maintenance), on peut lancer la
même commande que celle exécutée automatiquement, directement en ligne de commande sur le
serveur hébergeant la base :

```bash
PGPASSWORD="<mot_de_passe>" pg_dump \
  --host=<DB_HOST> --port=<DB_PORT> --username=<DB_USER> \
  --format=custom \
  --file=gestion_scolaire_manuel_$(date +%Y-%m-%d_%H%M%S).dump \
  <DB_NAME>
```

## Procédure de restauration

⚠️ La restauration **remplace les données existantes**. À n'exécuter qu'après avoir confirmé
qu'il s'agit bien de la bonne base cible et, si possible, après avoir arrêté l'application
(`springboot-gestion-scolaire`) pour éviter toute écriture concurrente pendant la restauration.

### 1. Identifier la sauvegarde à restaurer

Les fichiers sont nommés `gestion_scolaire_AAAA-MM-JJ_HHmmss.dump` dans le répertoire
`app.backup.dir` (`./backups` par défaut). Choisir le fichier correspondant à la date voulue.

### 2. Restaurer dans une base existante (écrase les données actuelles)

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

### 3. Restaurer dans une base neuve (recommandé pour vérifier une sauvegarde sans risque)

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

### 4. Redémarrer l'application

Une fois la restauration terminée, redémarrer `springboot-gestion-scolaire`. Flyway vérifie
au démarrage que le schéma restauré correspond aux migrations connues (`flyway_schema_history`) ;
si la sauvegarde est antérieure à une migration déjà appliquée en production, relancer les
migrations manquantes avant de redémarrer l'application (`mvn flyway:migrate` ou démarrage
normal, qui les applique automatiquement).

### Vérifier le contenu d'une sauvegarde sans la restaurer

```bash
pg_restore --list gestion_scolaire_AAAA-MM-JJ_HHmmss.dump
```

Affiche la table des matières (tables, séquences, contraintes...) sans rien modifier en base.
