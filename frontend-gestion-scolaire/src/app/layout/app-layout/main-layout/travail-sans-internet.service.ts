import { Injectable } from '@angular/core';
import { EMPTY, Observable, catchError, distinctUntilChanged, from, map, merge, switchMap, timer } from 'rxjs';
import { AppelsHorsLigneService, AuthService, CaisseHorsLigneService, DroitsEcoleService, InscriptionsHorsLigneService, NotesHorsLigneService, ProfilService, Role } from '@core';

const APRES_OUVERTURE_MS = 5_000;
const RENOUVELER_MS = 4 * 3600 * 1000;

/** Dès l'ouverture : envoie ce qui attend, et garde d'avance de quoi travailler si la connexion tombe. */
@Injectable({ providedIn: 'root' })
export class TravailSansInternetService {
  constructor(private auth: AuthService, private profil: ProfilService, private droits: DroitsEcoleService, private appels: AppelsHorsLigneService, private notes: NotesHorsLigneService,
              private fiches: InscriptionsHorsLigneService, private caisse: CaisseHorsLigneService) {
    auth.session$.pipe(
      map((s) => s?.userId ?? null), distinctUntilChanged(),
      switchMap((id) => (id ? timer(APRES_OUVERTURE_MS, RENOUVELER_MS) : EMPTY)),
      switchMap(() => this.profil.charger()), switchMap(() => this.droits.charger()),
      switchMap(() => this.preparer())
    ).subscribe();
  }

  private preparer(): Observable<unknown> {
    if (!this.profil.profil() || this.profil.moduleActif('LMD')) return EMPTY;
    [this.appels, this.notes, this.fiches, this.caisse].forEach((s) => s.envoyer());
    const role = this.auth.sessionValue?.role as Role;
    if ([Role.ELEVE, Role.PARENT, Role.SUPER_ADMIN].includes(role)) return EMPTY;
    // Les écrans aussi : une page jamais ouverte n'est pas encore sur l'appareil.
    const lectures: Observable<unknown>[] = [];
    if (role === Role.ENSEIGNANT) lectures.push(this.notes.feuilles(), from(import('../../../ecole/notes/notes.routes')));
    if (this.droits.peut('INSCRIRE')) lectures.push(this.fiches.preparer(), from(import('../../../ecole/inscriptions/inscriptions.routes')));
    if (this.droits.peut('PAIEMENTS_ENCAISSER')) {
      lectures.push(from(import('../../../ecole/paiements-scolarite/paiements-scolarite.routes')));
      if (this.caisse.connue) lectures.push(this.caisse.preparer());
    }
    return merge(...lectures.map((l) => l.pipe(catchError(() => EMPTY))));
  }
}
