import { Component, Input, OnChanges, output } from '@angular/core';
import { CoursDto, JOURS, PlageDto, heure, jourEnLettres } from '@core';

interface Ligne {
  debut: string;
  fin: string;
  /** Une case par jour ; ouverte : il y a cours à cette heure ce jour-là. */
  cases: { plage: PlageDto; ouverte: boolean; cours: CoursDto[] }[];
}

/** Semaine en tableau : les jours en colonnes, les heures en lignes. Pour composer, on y dépose un cours ou on touche une case. */
@Component({
  selector: 'app-grille-semaine',
  template: `
    <div class="table-responsive">
      <table class="grille-semaine">
        <thead><tr><th scope="col"><span class="visually-hidden">Heure</span></th>@for (j of jours; track j) { <th scope="col">{{ lettres(j) }}</th> }</tr></thead>
        <tbody>
          @for (l of lignes; track l.debut) {
            <tr>
              <th scope="row">{{ l.debut }}<small>{{ l.fin }}</small></th>
              @for (c of l.cases; track c.plage.jour) {
                @let refus = enMain && c.ouverte ? empeche(c.plage) : '';
                <td [class.ferme]="!c.ouverte && !c.cours.length" [class.libre]="enMain && c.ouverte && !refus" [class.pris]="!!refus" [class.vise]="visee === c" [title]="refus"
                    (dragover)="survoler($event, c, refus)" (dragleave)="visee = null" (drop)="lacher($event, c.plage)">
                  @for (k of c.cours; track k.id) {
                    <button type="button" class="cours" [class.cours--choisi]="k.id === choisi" [style.border-left-color]="couleur(k)" [disabled]="!modifiable" draggable="{{ modifiable }}"
                            (dragstart)="prendre($event, k)" (dragend)="lache.emit()" (click)="toucher.emit(k)">
                      <strong>{{ k.matiere }}</strong>
                      @if (vue !== 'classe') { <span>{{ k.classe }}</span> }
                      @if (vue !== 'enseignant') { <span>{{ k.enseignant }}</span> }
                      @if (vue !== 'salle') { <span>{{ k.salle }}</span> }
                      @if (court(k.debut) !== l.debut || court(k.fin) !== l.fin) { <span>{{ court(k.debut) }} à {{ court(k.fin) }}</span> }
                    </button>
                  }
                  @if (enMain && c.ouverte && !refus) {
                    <button type="button" class="poser" (click)="poser.emit(c.plage)" [attr.aria-label]="'Placer ici, ' + lettres(c.plage.jour) + ' à ' + l.debut">+</button>
                  }
                </td>
              }
            </tr>
          } @empty { <tr><td class="text-muted text-center py-4" [attr.colspan]="jours.length + 1">Aucun cours.</td></tr> }
        </tbody>
      </table>
    </div>
  `,
  styles: `
    .grille-semaine { width: 100%; min-width: 760px; table-layout: fixed; border-collapse: separate; border-spacing: 4px; }
    thead th { color: var(--ui-brand); font-size: 0.85rem; text-align: center; padding: 0.3rem; }
    thead th:first-child { width: 62px; }
    tbody th { font-size: 0.8rem; font-weight: 700; color: var(--ui-text); vertical-align: top; padding-top: 0.4rem; }
    tbody th small { display: block; font-weight: 400; color: var(--ui-text-muted); }
    td { height: 62px; vertical-align: top; background: var(--ui-surface-sunken); border-radius: 10px; padding: 3px; border: 1px dashed transparent; }
    td.ferme { background: none; }
    td.libre { border-color: var(--ui-brand); }
    td.pris { opacity: 0.55; }
    td.vise { background: var(--ui-brand-soft); }
    .cours { display: block; width: 100%; text-align: left; background: var(--ui-surface); color: var(--ui-text); border: 0; border-left: 4px solid; border-radius: 8px; padding: 0.35rem 0.5rem; font-size: 0.76rem; box-shadow: var(--ui-shadow-sm); }
    .cours + .cours { margin-top: 3px; }
    .cours strong { display: block; font-size: 0.82rem; }
    .cours span { display: block; color: var(--ui-text-muted); overflow-wrap: anywhere; }
    .cours:not(:disabled) { cursor: grab; }
    .cours--choisi { outline: 2px solid var(--ui-brand); }
    .poser { width: 100%; min-height: 40px; border: 0; background: none; color: var(--ui-brand); font-size: 1.2rem; }
  `,
})
export class GrilleSemaineComponent implements OnChanges {
  @Input({ required: true }) cours: CoursDto[] = [];
  /** Heures de cours ; vide, seules les heures occupées sont montrées. */
  @Input() seances: PlageDto[] = [];
  @Input() vue: 'classe' | 'enseignant' | 'salle' = 'classe';
  @Input() modifiable = false;
  /** Vrai quand un cours attend sa place. */
  @Input() enMain = false;
  @Input() choisi: string | undefined;
  /** Raison du refus de cette heure, ou vide. */
  @Input() empeche: (plage: PlageDto) => string = () => '';
  readonly poser = output<PlageDto>();
  readonly saisir = output<CoursDto>();
  readonly lache = output<void>();
  readonly toucher = output<CoursDto>();

  readonly court = heure;
  readonly lettres = jourEnLettres;
  jours = JOURS.slice(0, 5);
  lignes: Ligne[] = [];
  visee: Ligne['cases'][number] | null = null;
  private matieres: string[] = [];

  ngOnChanges(): void {
    const plages: PlageDto[] = this.seances.length ? this.seances : this.cours;
    const samedi = [...plages, ...this.cours].some((p) => p.jour === JOURS[5]);
    this.jours = samedi ? JOURS : JOURS.slice(0, 5);
    const fins = new Map<string, string>();
    [...plages].sort((a, b) => b.fin.localeCompare(a.fin)).forEach((p) => fins.set(heure(p.debut), heure(p.fin)));
    // Un cours hors des heures prévues a sa propre ligne : il ne doit jamais disparaître.
    this.cours.filter((c) => ![...fins].some(([d, f]) => heure(c.debut) >= d && heure(c.debut) < f)).forEach((c) => fins.set(heure(c.debut), heure(c.fin)));
    const debuts = [...fins.keys()].sort();
    this.lignes = debuts.map((debut, i) => ({
      debut,
      fin: fins.get(debut) as string,
      cases: this.jours.map((jour) => {
        const seance = this.seances.find((s) => s.jour === jour && heure(s.debut) === debut);
        return {
          plage: seance ?? { jour, debut, fin: fins.get(debut) as string },
          ouverte: !!seance,
          cours: this.cours.filter((c) => c.jour === jour && heure(c.debut) >= debut && (i === debuts.length - 1 || heure(c.debut) < debuts[i + 1])),
        };
      }),
    }));
    this.matieres = [...new Set(this.cours.map((c) => c.matiereId))].sort();
  }

  couleur(c: CoursDto): string {
    return ['#2a78d6', '#eb6834', '#1baf7a', '#eda100', '#e87ba4', '#4a3aa7', '#008300', '#e34948'][this.matieres.indexOf(c.matiereId) % 8];
  }

  prendre(e: DragEvent, c: CoursDto): void {
    e.dataTransfer?.setData('text/plain', c.id);
    // Chrome annule le glissement si la page change pendant dragstart.
    setTimeout(() => this.saisir.emit(c));
  }

  survoler(e: DragEvent, c: Ligne['cases'][number], refus: string): void {
    if (!this.enMain || !c.ouverte || refus) return;
    e.preventDefault();
    this.visee = c;
  }

  lacher(e: DragEvent, plage: PlageDto): void {
    e.preventDefault();
    this.visee = null;
    this.poser.emit(plage);
  }
}
