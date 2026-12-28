#!/usr/bin/env bash
# Porte de validation d'une étape du plan "profils d'établissement".
#
#   ./scripts/verifier-etape.sh            -> étape lue dans ETAPE_COURANTE
#   ./scripts/verifier-etape.sh 2          -> étape 2
#
# Lance TOUTE la suite backend et frontend (non-régression des étapes 0..N comprise), puis vérifie
# que l'étape N et chacune des précédentes ont bien au moins un test tagué (etape-K côté Java,
# @etape-K côté Angular). On ne commence pas l'étape N+1 tant que cette porte n'est pas verte.
#
# Prérequis : Java 17+, Maven, Node 20+, Chrome (tests Angular en headless), et soit Docker
# (Testcontainers), soit une base PostgreSQL vide désignée par TEST_DB_URL, par exemple :
#   TEST_DB_URL=jdbc:postgresql://localhost:5432/gs_test ./scripts/verifier-etape.sh
# Sous Windows : à lancer depuis Git Bash.
set -euo pipefail

RACINE="$(cd "$(dirname "$0")/.." && pwd)"
N="${1:-$(tr -d '[:space:]' < "$RACINE/ETAPE_COURANTE")}"
[[ "$N" =~ ^[0-9]+$ ]] || { echo "Numéro d'étape invalide : '$N'" >&2; exit 2; }

echo "== Tests tagués des étapes 0 à $N =="
for K in $(seq 0 "$N"); do
  if ! grep -rqE "@Tag\(\"etape-$K\"\)" "$RACINE/springboot-gestion-scolaire/src/test" \
     && ! grep -rqE "@etape-$K\b" "$RACINE/frontend-gestion-scolaire/src"; then
    echo "Aucun test tagué etape-$K : la porte $N ne peut pas être verte." >&2
    exit 1
  fi
  echo "  etape-$K : présent"
done

if (( N >= 3 )); then
  echo "== Étape 3 : aucun vocabulaire universitaire codé en dur dans l'interface =="
  # Les textes propres à un profil vivent dans core/libelles (et core/profil) ou, pour l'espace
  # université, dans app/universite ; ailleurs, ils
  # viennent de ProfilService. Exclus aussi : les routes (commentaires et adresses) et l'apparence de
  # la carte, dont l'espace université réutilise l'écran avec ses propres mots. Les specs, qui vérifient justement ce vocabulaire, sont exclues.
  if grep -rnE "Unité d'enseignement|crédits? ECTS|\bECTS\b|Licence|Master\b|\bDUT\b|[ÉéEe]tudiants?\b" \
       "$RACINE/frontend-gestion-scolaire/src/app" --include=*.html --include=*.ts \
     | grep -v "/core/libelles/\|/core/profil/\|/app/universite/\|/app/app\.routes\.ts:\|/parametrage/carte-eleve-parametrage\.component\.\|\.spec\.ts:"; then
    echo "Vocabulaire universitaire codé en dur ci-dessus : passer par core/libelles." >&2
    exit 1
  fi
  echo "  aucun"
fi

echo "== Backend : suite complète =="
(cd "$RACINE/springboot-gestion-scolaire" && mvn -B -q verify)

echo "== Frontend : tests unitaires =="
(cd "$RACINE/frontend-gestion-scolaire" && npx ng test --watch=false --browsers=ChromeHeadless)

echo "== Frontend : build de production =="
(cd "$RACINE/frontend-gestion-scolaire" && npx ng build)

echo "Porte de l'étape $N : VERTE"
