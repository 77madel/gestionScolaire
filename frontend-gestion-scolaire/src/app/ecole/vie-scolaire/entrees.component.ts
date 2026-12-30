import { Component, ElementRef, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { Observable, switchMap } from 'rxjs';
import { EleveService, EntreeDto, EntreeLueDto, EntreesDto, FORMULAIRE, VieScolaireService, aujourdhui, confirmer, executer, heure, montrerDocument } from '@core';
import { ChoixEleveComponent, EleveChoisi } from '../partage/choix-eleve.component';
import { LecteurQrComponent } from '../partage/lecteur-qr.component';
import { OngletsVieScolaireComponent } from './onglets-vie-scolaire.component';

const LIGNES = 50;

/** À la porte : passer la carte, voir la photo, et savoir qui est entré, à quelle heure. */
@Component({
  selector: 'app-entrees',
  imports: [FORMULAIRE, OngletsVieScolaireComponent, ChoixEleveComponent, LecteurQrComponent],
  template: `
    <section class="main-content">
      <app-onglets-vie-scolaire />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="carte-arrondie mb-3">
          <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
            <h6 class="mb-0 me-auto">Noter une entrée</h6>
            <button type="button" class="btn-pill" [class.btn-pill--plein]="!camera" [class.btn-pill--contour]="camera" (click)="camera = !camera">{{ camera ? "Arrêter l'appareil photo" : 'Lire les cartes avec cet appareil' }}</button>
            <button type="button" class="btn-pill btn-pill--contour" (click)="oubliee = !oubliee">Carte oubliée</button>
          </div>
          <div class="row">
            <div class="col-md-6 mb-3">
              @if (camera) { <app-lecteur-qr (lu)="lire($event)" /> }
              @else {
                <form (ngSubmit)="lire(code)"><label class="form-label" for="code">Lecteur branché à l'ordinateur</label><input #champ id="code" name="code" class="form-control champ-arrondi" autocomplete="off" placeholder="Cliquez ici, puis passez la carte" [(ngModel)]="code"></form>
              }
              @if (oubliee) { <div class="mt-3"><app-choix-eleve (eleve)="sansCarte($event)" /></div> }
            </div>
            <div class="col-md-6 mb-3" aria-live="assertive">
              @if (lue; as l) {
                <div class="resultat" [class.resultat--refus]="l.refus" [class.resultat--retard]="!l.refus && l.retard">
                  @if (photo) { <img [src]="photo" [alt]="'Photo de ' + l.prenom + ' ' + l.nom"> } @else { <div class="sans-photo">{{ l.prenom[0] }}{{ l.nom[0] }}</div> }
                  <div class="flex-grow-1"><strong class="nom">{{ l.prenom }} {{ l.nom }}</strong><div>{{ l.classe || 'Sans classe' }}</div>
                    @if (l.refus) { <div class="fw-bold mt-1">{{ l.refus }}</div> }
                    @else { <div class="fw-bold mt-1">{{ l.deja ? 'Déjà entré à' : 'Entrée à' }} {{ heure(l.heure!) }}{{ l.retard ? ', ' + minutes(l.retard) + ' de retard' : '' }}</div> }
                    @if (l.retard && !l.refus) { <button type="button" class="btn-pill btn-pill--contour mt-2" [disabled]="occupe" (click)="billet(l)">Billet de retard</button> }</div>
                </div>
              } @else if (refus) { <div class="resultat resultat--refus"><strong>{{ refus }}</strong></div> }
              @else { <p class="text-muted mb-0">La photo et la classe de l'élève s'affichent ici. Vérifiez que c'est bien lui.</p> }
            </div>
          </div>
        </div>
        @if (jourLu; as j) {
          @if (j.absents.length) {
            <div class="carte-arrondie mb-3">
              <h6>Entrés, mais marqués absents</h6>
              <p class="text-muted">Voyez avec l'enseignant : l'élève est peut-être en classe, ou il n'y est pas allé.</p>
              @for (a of j.absents; track $index) { <div class="border-top py-2"><strong>{{ a.eleve }}</strong>{{ a.classe ? ', ' + a.classe : '' }}<small class="d-block text-muted">Entré à {{ heure(a.heure) }}, absent : {{ a.cours }}</small></div> }
            </div>
          }
          <div class="carte-arrondie">
            <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
              <h6 class="mb-0 me-auto">{{ j.entrees.length }} {{ j.entrees.length > 1 ? 'entrées' : 'entrée' }} sur {{ j.attendus }} élèves</h6>
              @if (retards) { <button type="button" class="btn-pill" [class.btn-pill--plein]="seulement" [class.btn-pill--contour]="!seulement" (click)="seulement = !seulement; trier()">En retard : {{ retards }}</button> }
              <input type="date" class="form-control champ-arrondi w-auto" aria-label="Jour" [max]="max" [(ngModel)]="jour" [ngModelOptions]="{ standalone: true }" (ngModelChange)="charger()">
            </div>
            @for (e of visibles; track e.eleveId) {
              <div class="d-flex flex-wrap align-items-center gap-2 border-top py-2">
                <div class="me-auto"><strong>{{ heure(e.heure) }}</strong> {{ e.eleve }}{{ e.classe ? ', ' + e.classe : '' }}</div>
                @if (e.retard) { <span class="badge-statut badge-statut--orange">{{ minutes(e.retard) }} de retard</span> }
                @if (jour === max) { <button type="button" class="btn-icone btn-icone--rouge" title="Retirer" [attr.aria-label]="'Retirer l\\'entrée de ' + e.eleve" (click)="retirer(e)"><i class="fas fa-trash"></i></button> }
              </div>
            } @empty { <p class="text-muted mb-0">Aucune entrée ce jour.</p> }
            @if (visibles.length < choisies) { <button type="button" class="btn-pill btn-pill--contour mt-2" (click)="lignes = choisies; trier()">Voir tout</button> }
          </div>
        }
      </div>
    </section>
  `,
  styles: [`
    .resultat { display: flex; align-items: center; gap: 1rem; padding: 1rem; border-radius: 16px; background: var(--ui-badge-vert-bg); color: var(--ui-badge-vert-text); }
    .resultat--retard { background: var(--ui-badge-orange-bg); color: var(--ui-badge-orange-text); }
    .resultat--refus { background: var(--ui-badge-rouge-bg); color: var(--ui-badge-rouge-text); }
    .resultat img, .sans-photo { flex: none; width: 112px; height: 140px; border-radius: 12px; object-fit: cover; }
    .sans-photo { display: grid; place-items: center; font-size: 2rem; font-weight: 700; background: var(--ui-surface); color: var(--ui-text-muted); }
    .nom { font-size: 1.25rem; }
  `],
  styleUrls: ['../_ui-ecole.scss'],
})
export class EntreesComponent implements OnInit, OnDestroy {
  @ViewChild('champ') private champ?: ElementRef<HTMLInputElement>;
  readonly heure = heure;
  readonly max = aujourdhui();
  jour = this.max;
  jourLu: EntreesDto | null = null;
  visibles: EntreeDto[] = [];
  choisies = 0;
  lignes = LIGNES;
  retards = 0;
  /** Seulement les retards. */
  seulement = false;
  camera = false;
  oubliee = false;
  code = '';
  lue: EntreeLueDto | null = null;
  photo: string | null = null;
  refus = '';
  occupe = false;
  erreur = '';

  constructor(private service: VieScolaireService, private eleves: EleveService) {}

  ngOnInit(): void {
    this.charger();
    setTimeout(() => this.champ?.nativeElement.focus());
  }

  ngOnDestroy(): void {
    this.oublierPhoto();
  }

  charger(): void {
    const jour = this.jour;
    if (!jour) return;
    this.service.entrees(jour).subscribe({
      next: (e) => {
        if (jour !== this.jour) return;
        this.jourLu = e;
        this.lignes = LIGNES;
        this.trier();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  trier(): void {
    const toutes = this.jourLu?.entrees ?? [], liste = this.seulement ? toutes.filter((e) => e.retard) : toutes;
    this.retards = toutes.filter((e) => e.retard).length;
    this.choisies = liste.length;
    this.visibles = liste.slice(0, this.lignes);
  }

  minutes(n: number): string {
    return n < 60 ? `${n} min` : `${Math.floor(n / 60)} h ${String(n % 60).padStart(2, '0')}`;
  }

  lire(code: string): void {
    this.code = '';
    if (code.trim()) this.noter(this.service.lireCarte(code));
  }

  sansCarte(e: EleveChoisi | null): void {
    if (!e) return;
    this.oubliee = false;
    this.noter(this.service.entrerSansCarte(e.id));
  }

  private noter(action: Observable<EntreeLueDto>): void {
    action.subscribe({
      next: (l) => {
        this.montrer(l);
        if (!l.refus && !l.deja) this.ajouter(l);
      },
      error: (e: Error) => {
        this.oublierPhoto();
        this.lue = null;
        this.refus = e.message;
        navigator.vibrate?.([200, 100, 200]);
      },
    });
  }

  /** La liste n'est pas relue à chaque carte : toute l'école passe en quelques minutes. */
  private ajouter(l: EntreeLueDto): void {
    if (this.jour !== this.max || !this.jourLu) return;
    this.jourLu.entrees.unshift({ eleveId: l.eleveId, eleve: `${l.prenom} ${l.nom}`, classe: l.classe, heure: l.heure!, retard: l.retard });
    this.trier();
  }

  private montrer(l: EntreeLueDto): void {
    this.oublierPhoto();
    this.refus = '';
    this.lue = l;
    navigator.vibrate?.(l.refus ? [200, 100, 200] : 80);
    if (l.photo) {
      this.eleves.obtenirPhoto(l.eleveId).subscribe({
        next: (b) => { if (this.lue === l) this.photo = URL.createObjectURL(b); },
        error: () => undefined,
      });
    }
  }

  private oublierPhoto(): void {
    if (this.photo) URL.revokeObjectURL(this.photo);
    this.photo = null;
  }

  billet(l: EntreeLueDto): void {
    this.occupe = true;
    executer(this.service.remettreBillet(l.eleveId, 'RETARD', `Entrée à ${heure(l.heure!)}`).pipe(switchMap((id) => this.service.billetPdf(id))), (b) => {
      this.occupe = false;
      montrerDocument(b, 'billet.pdf');
    }, () => (this.occupe = false));
  }

  retirer(e: EntreeDto): void {
    executer(confirmer(`Retirer l'entrée de ${e.eleve} ?`, 'Retirer').pipe(switchMap(() => this.service.annulerEntree(e.eleveId))), () => {
      if (this.lue?.eleveId === e.eleveId) this.lue = null;
      this.charger();
    });
  }
}
