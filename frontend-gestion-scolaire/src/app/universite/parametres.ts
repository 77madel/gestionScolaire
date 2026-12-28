/** Paramètres d'adresse : un filtre vide n'est pas envoyé, le serveur garde alors tout. */
export function parametres(valeurs: Record<string, string | number | string[] | null>): Record<string, string | number | string[]> {
  return Object.fromEntries(Object.entries(valeurs).filter(([, v]) => v !== null && v !== '')) as Record<string, string | number | string[]>;
}
