import { Component, EventEmitter, OnDestroy, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subject, Subscription, catchError, debounceTime, map, of, switchMap } from 'rxjs';
import { AuthService, DroitsEcoleService, EleveDto, EleveService, Role } from '@core';

export interface EleveChoisi {
  id: string;
  nom: string;
}

const simple = (t: string): string => t.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();

/** Trouver un élève par son nom. Un enseignant ne cherche que parmi les siens. */
@Component({
  selector: 'app-choix-eleve',
  imports: [FormsModule],
  template: `
    <label class="form-label" for="choix-eleve">Élève *</label>
    @if (choisi) {
      <div class="d-flex align-items-center gap-2"><strong>{{ choisi.nom }}</strong><button type="button" class="btn-pill btn-pill--contour" (click)="choisir(null)">Changer</button></div>
    } @else {
      <input id="choix-eleve" name="choixEleve" class="form-control champ-arrondi" autocomplete="off" placeholder="Nom ou prénom" [(ngModel)]="q" [ngModelOptions]="{ standalone: true }" (ngModelChange)="saisies.next($event)">
      @if (erreur) { <small class="text-danger">{{ erreur }}</small> }
      @if (trouves) {
        <div class="resultats-eleves mt-2">
          @for (e of trouves; track e.id) { <button type="button" class="resultat-eleve" (click)="choisir({ id: e.id, nom: e.prenom + ' ' + e.nom })"><span>{{ e.prenom }} {{ e.nom }}<small class="text-muted"> {{ e.matricule }}</small></span></button> }
          @empty { <p class="text-muted small m-2">Aucun élève trouvé.</p> }
        </div>
      }
    }
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ChoixEleveComponent implements OnInit, OnDestroy {
  @Output() eleve = new EventEmitter<EleveChoisi | null>();
  readonly saisies = new Subject<string>();
  q = '';
  trouves: EleveDto[] | null = null;
  choisi: EleveChoisi | null = null;
  erreur = '';
  private abonnement?: Subscription;

  constructor(private service: EleveService, private droits: DroitsEcoleService, private auth: AuthService) {}

  ngOnInit(): void {
    const lesSiens = this.auth.sessionValue?.role === Role.ENSEIGNANT && !this.droits.ouvert('ELEVES_LISTE');
    this.abonnement = this.saisies.pipe(
      map((q) => q.trim()),
      debounceTime(300),
      switchMap((q) => {
        this.erreur = '';
        if (q.length < 2) return of(null);
        // Le serveur rend tous les élèves de l'enseignant, sans tenir compte du nom cherché.
        const mots = simple(q).split(/\s+/);
        return this.service.findAll(lesSiens ? { size: 1000 } : { q, size: 10 }).pipe(
          map((p) => (lesSiens ? p.content.filter((e) => mots.every((m) => simple(`${e.prenom} ${e.nom} ${e.matricule}`).includes(m))).slice(0, 10) : p.content)),
          catchError((e: Error) => {
            this.erreur = e.message;
            return of(null);
          }),
        );
      }),
    ).subscribe((t) => (this.trouves = t));
  }

  ngOnDestroy(): void {
    this.abonnement?.unsubscribe();
  }

  choisir(e: EleveChoisi | null): void {
    this.choisi = e;
    this.q = '';
    this.trouves = null;
    this.eleve.emit(e);
  }
}
