// Utilisé par le build de production (`ng build`, configuration "production" -
// pas de fileReplacements dessus dans angular.json, donc ce fichier est utilisé tel quel).
// À adapter à l'URL réelle du backend en production (reverse proxy, domaine, etc.).
export const environment = {
  production: true,
  apiUrl: 'https://gestionscolaire-yq3u.onrender.com/api',
};
