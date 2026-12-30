import Swal, { SweetAlertOptions } from 'sweetalert2';

const SIGNES: Record<string, string> = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };

/** Un texte écrit par quelqu'un s'affiche tel quel, jamais comme du code de la page. */
export const enTexte = (texte: string): string => texte.replace(/[&<>"']/g, (s) => SIGNES[s]);

const TEXTES = ['title', 'confirmButtonText', 'denyButtonText', 'cancelButtonText', 'inputLabel', 'footer'] as const;

/** SweetAlert lit ces textes comme du HTML : un nom d'élève piégé s'y exécuterait. Seul « html », écrit par nous, reste libre. */
export function optionsSures(options: SweetAlertOptions): SweetAlertOptions {
  const sures = { ...options } as Record<string, unknown>;
  for (const cle of TEXTES) if (typeof sures[cle] === 'string') sures[cle] = enTexte(sures[cle] as string);
  if (options.input === 'select' && options.inputPlaceholder) sures['inputPlaceholder'] = enTexte(options.inputPlaceholder);
  const choix = options.inputOptions;
  if (choix instanceof Map) sures['inputOptions'] = new Map([...choix].map(([cle, texte]) => [cle, enTexte(String(texte))]));
  else if (choix && !('then' in choix)) sures['inputOptions'] = Object.fromEntries(Object.entries(choix).map(([cle, texte]) => [cle, enTexte(String(texte))]));
  return sures as SweetAlertOptions;
}

/** À appeler une fois, au démarrage : toutes les fenêtres de l'application en profitent. */
export function protegerLesFenetres(): void {
  const fenetres = Swal as unknown as { fire: (...options: unknown[]) => unknown };
  const ouvrir = fenetres.fire;
  fenetres.fire = function (this: unknown, ...options: unknown[]) {
    return ouvrir.apply(this, options.map((o) => (o && typeof o === 'object' ? optionsSures(o as SweetAlertOptions) : typeof o === 'string' ? enTexte(o) : o)));
  };
}
