# Observabilité

## Endpoints de santé/info (Actuator)

Le backend expose `GET /actuator/health` et `GET /actuator/info` sur le port applicatif normal
(8080), **sans authentification** (`permitAll` dans `SecurityConfig`) :

- `/actuator/health` - statut global (`UP`/`DOWN`) et détail par composant, dont la connexion à
  la base de données (`DataSourceHealthIndicator`, auto-configuré) et l'espace disque
  (`DiskSpaceHealthIndicator`, auto-configuré) - rien à écrire pour ça, fourni par Actuator dès
  que la dépendance `spring-boot-starter-actuator` est présente (`pom.xml`).
- `/actuator/info` - nom, version du build (`META-INF/build-info.properties`, généré par
  l'exécution `build-info` du `spring-boot-maven-plugin`, cf. `pom.xml`).

**Pourquoi public** : un healthcheck Docker (`docker-compose.yml`) ou une sonde d'orchestrateur
n'a pas de jeton JWT à présenter - ces deux endpoints ne contiennent aucune donnée sensible
(juste un statut UP/DOWN et un numéro de version), c'est une pratique standard de les laisser
ouverts. Le reste d'Actuator (`env`, `beans`, `metrics`, qui peuvent exposer des détails internes)
n'est même pas activé (`management.endpoints.web.exposure.include: health,info` dans
`application.yml`) : même en cas d'erreur future dans les règles de sécurité, il n'y a rien de
plus à exposer par erreur, puisque rien d'autre ne tourne.

> Une première version de ce chantier tentait d'isoler Actuator sur un port de gestion séparé
> (`management.server.port`), en misant sur le fait qu'il ne serait pas publié dans
> `docker-compose.yml`. En testant réellement la configuration, ce port s'est révélé joignable
> avec la **même** chaîne de sécurité que le port principal (Spring Boot ne crée un contexte de
> gestion vraiment isolé, avec sa propre sécurité par défaut, que lorsqu'aucun `SecurityFilterChain`
> personnalisé n'est déjà défini - ce qui n'est pas le cas ici). Approche abandonnée au profit de
> la solution ci-dessus, plus simple et dont le comportement a été vérifié en conditions réelles.

## Logs enrichis par établissement et utilisateur (MDC)

Chaque requête authentifiée est tracée dans les logs avec l'établissement et l'utilisateur
courants, posés dans le MDC (`org.slf4j.MDC`) par `JwtAuthenticationFilter`, au même endroit et
avec la même rigueur de nettoyage que `TenantContext` (les threads du pool Tomcat sont réutilisés
entre requêtes - une fuite attribuerait les données d'une requête à la suivante sur ce thread) :

- `etablissementId` - UUID de l'établissement de la requête (déjà extrait du jeton pour
  `TenantContext`, réutilisé ici).
- `login` - identifiant de connexion de l'utilisateur authentifié.

Format de ligne (`logback-spring.xml`, reprend le pattern par défaut de Spring Boot en y
ajoutant ces deux champs) :

```
2026-01-15 10:32:04.123  INFO [etab=4b5ce4ff-...-e13f8cc7db1a|user=intec.ju]  12345 --- [nio-8080-exec-3] c.g.service.impl.BulletinServiceImpl    : ...
```

Absents pour une requête non authentifiée (ex. `/api/auth/login`) : le pattern affiche `-` à la
place, pas d'erreur.

**Usage pratique** : si un seul établissement signale une erreur, filtrer les logs sur son
`etablissementId` (visible dans le jeton JWT côté frontend, ou en base
`SELECT id FROM etablissement WHERE nom = '...'`) isole immédiatement les lignes concernées,
sans avoir à deviner lesquelles lui appartiennent parmi celles de tous les établissements
partageant la même base.
