import { AuthService } from '../service/auth.service';

/** Ce que l'appareil garde pour travailler sans internet : jamais partagé d'un compte à l'autre. */
export class MemoireAppareil {
  constructor(private auth: AuthService, private espace: string) {}

  lire<T>(nom: string): T | null {
    const texte = localStorage.getItem(this.cle(nom));
    return texte ? (JSON.parse(texte) as T) : null;
  }

  ecrire(nom: string, valeur: unknown): void {
    localStorage.setItem(this.cle(nom), JSON.stringify(valeur));
  }

  effacer(nom: string): void {
    localStorage.removeItem(this.cle(nom));
  }

  noms(prefixe: string): string[] {
    const debut = this.cle('');
    return Object.keys(localStorage).filter((c) => c.startsWith(debut + prefixe)).map((c) => c.slice(debut.length));
  }

  private cle(nom: string): string {
    return `doniso.ecole.${this.espace}.${this.auth.sessionValue?.userId}.${nom}`;
  }
}

/** Heure locale sans fuseau, comme celles du serveur. */
export const maintenant = (): string => {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 19);
};
