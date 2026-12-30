/** Texte tel qu'il part par SMS : sans accent, pour tenir dans un seul message. */
export function sansAccent(texte: string): string {
  return texte.normalize('NFD').replace(/\p{M}/gu, '').replace(/’/g, "'").replace(/[«»]/g, '"').replace(/°/g, 'o').replace(/œ/g, 'oe');
}

/** Nombre de SMS comptés par l'opérateur (même calcul que le serveur, TexteSms). */
export function nombreDeSms(texte: string): number {
  const envoye = sansAccent(texte);
  // eslint-disable-next-line no-control-regex
  const [seul, coupe] = /^[\x00-\x7f]*$/.test(envoye) ? [160, 153] : [70, 67];
  return envoye.length <= seul ? 1 : Math.ceil(envoye.length / coupe);
}
