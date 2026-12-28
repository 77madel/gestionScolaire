import { Injectable } from '@angular/core';
import { EMPTY, Observable, Subject, catchError, concatMap, from, tap } from 'rxjs';
import { AuthService } from '@core';
import { estCoupure } from '../presences/presences.model';
import { NoteSaisie, NotesEnregistreesDto } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

const NOUVEL_ESSAI_MS = 20_000;

/** Note tapée que le serveur n'a pas encore acceptée ; refus : sa raison, jusqu'à ce que quelqu'un décide. */
export interface NoteEnAttente extends NoteSaisie {
  refus: string | null;
}

export interface FeuilleEnAttente {
  epreuveId: string;
  cours: string;
  notes: NoteEnAttente[];
}

/**
 * Garde chaque note sur l'appareil dès qu'elle est tapée, l'envoie, et ne l'oublie que quand le serveur l'a reçue : ni
 * une coupure, ni une page fermée ne la perdent (EF-EVA-05). Rien n'est partagé d'un compte à l'autre.
 */
@Injectable({ providedIn: 'root' })
export class NotesLocalesService {
  /** Réponses du serveur, pour la feuille ouverte. */
  readonly recues = new Subject<{ epreuveId: string; reponse: NotesEnregistreesDto }>();
  /** Vrai si le dernier envoi n'a pas atteint le serveur. */
  coupure = false;
  private envoiEnCours = false;
  private aRefaire = false;

  constructor(private service: EvaluationsService, private auth: AuthService) {
    window.addEventListener('online', () => this.envoyer());
    setInterval(() => this.envoyer(), NOUVEL_ESSAI_MS);
  }

  get feuilles(): FeuilleEnAttente[] {
    const debut = this.cle('');
    return Object.keys(localStorage).filter((c) => c.startsWith(debut)).map((c) => JSON.parse(localStorage.getItem(c) as string) as FeuilleEnAttente);
  }

  notes(epreuveId: string): NoteEnAttente[] {
    const texte = localStorage.getItem(this.cle(epreuveId));
    return texte ? (JSON.parse(texte) as FeuilleEnAttente).notes : [];
  }

  garder(epreuveId: string, cours: string, note: NoteSaisie): void {
    this.ecrire(epreuveId, cours, [...this.notes(epreuveId).filter((n) => n.inscriptionId !== note.inscriptionId), { ...note, refus: null }]);
  }

  oublier(epreuveId: string, inscriptionId: string): void {
    const feuille = this.feuilles.find((f) => f.epreuveId === epreuveId);
    if (feuille) this.ecrire(epreuveId, feuille.cours, feuille.notes.filter((n) => n.inscriptionId !== inscriptionId));
  }

  /** Envoie tout ce qui attend, une épreuve après l'autre. */
  envoyer(): void {
    const feuilles = this.auth.sessionValue ? this.feuilles.filter((f) => f.notes.some((n) => !n.refus)) : [];
    if (!feuilles.length) return;
    if (this.envoiEnCours) {
      this.aRefaire = true;
      return;
    }
    this.envoiEnCours = true;
    from(feuilles).pipe(concatMap((f) => this.transmettre(f).pipe(catchError(() => EMPTY)))).subscribe({
      complete: () => {
        this.envoiEnCours = false;
        if (this.aRefaire) {
          this.aRefaire = false;
          this.envoyer();
        }
      },
    });
  }

  private transmettre(feuille: FeuilleEnAttente): Observable<NotesEnregistreesDto> {
    const envoyees = feuille.notes.filter((n) => !n.refus);
    return this.service.saisir(feuille.epreuveId, envoyees.map(({ inscriptionId, etat, valeur, version }) => ({ inscriptionId, etat, valeur, version }))).pipe(
      tap((reponse) => {
        this.coupure = false;
        this.ranger(feuille, envoyees, (n) => reponse.refus.find((r) => r.inscriptionId === n.inscriptionId)?.message ?? null, reponse);
        this.recues.next({ epreuveId: feuille.epreuveId, reponse });
      }),
      catchError((e: Error) => {
        this.coupure = estCoupure(e);
        // Notes verrouillées, année clôturée... : elles restent ici avec la raison. Session expirée : on réessaiera.
        if (!this.coupure && this.auth.sessionValue) {
          this.ranger(feuille, envoyees, () => e.message, null);
          this.recues.next({ epreuveId: feuille.epreuveId, reponse: { lignes: [], refus: [] } });
        }
        throw e;
      })
    );
  }

  /** Retire les notes reçues. Une note retapée pendant l'envoi reste, avec la nouvelle version du serveur. */
  private ranger(feuille: FeuilleEnAttente, envoyees: NoteEnAttente[], refus: (n: NoteEnAttente) => string | null, reponse: NotesEnregistreesDto | null): void {
    const restantes = this.notes(feuille.epreuveId).flatMap((n) => {
      const envoyee = envoyees.find((e) => e.inscriptionId === n.inscriptionId);
      if (!envoyee) return [n];
      const raison = refus(n);
      if (envoyee.etat !== n.etat || envoyee.valeur !== n.valeur) {
        return [{ ...n, version: raison ? n.version : (reponse?.lignes.find((l) => l.inscriptionId === n.inscriptionId)?.version ?? n.version) }];
      }
      return raison ? [{ ...n, refus: raison }] : [];
    });
    this.ecrire(feuille.epreuveId, feuille.cours, restantes);
  }

  private ecrire(epreuveId: string, cours: string, notes: NoteEnAttente[]): void {
    if (notes.length) localStorage.setItem(this.cle(epreuveId), JSON.stringify({ epreuveId, cours, notes }));
    else localStorage.removeItem(this.cle(epreuveId));
  }

  private cle(epreuveId: string): string {
    return `doniso.notes.${this.auth.sessionValue?.userId}.${epreuveId}`;
  }
}
