import { Component, Input, OnInit, output } from '@angular/core';
import { AnneeScolaireDto, ChoixSessionDto, ClasseExamenDto, EXAMENS, ExamensEcoleService, FORMULAIRE, SessionExamenDto, SessionSaisieDto, TypeSessionExamen, estNational, executer } from '@core';

/** Ouvrir un examen, ou changer ses dates et ses classes. */
@Component({
  selector: 'app-session-formulaire',
  imports: [FORMULAIRE],
  template: `
    <form class="carte-arrondie" (ngSubmit)="enregistrer()" [manque]="!s.classes.length && 'Cochez au moins une classe.'">
      <h6>{{ session ? 'Modifier' : 'Nouvel examen' }}</h6>
      <div class="row g-3">
        @if (!session) {
          <div class="col-md-4"><label class="form-label" for="type">Examen *</label><select id="type" name="type" class="form-select champ-arrondi" required [(ngModel)]="s.type" (ngModelChange)="changerType()">
            @for (t of choix.types; track t) { <option [value]="t">{{ libelles[t] }}</option> }</select></div>
        }
        <div class="col-md-8"><label class="form-label" for="libelle">Nom *</label><input id="libelle" name="libelle" class="form-control champ-arrondi" required maxlength="100" [(ngModel)]="s.libelle"></div>
        <div class="col-md-4"><label class="form-label" for="debut">Premier jour</label><input id="debut" name="debut" type="date" class="form-control champ-arrondi" [min]="annee.dateDebut" [max]="annee.dateFin" [(ngModel)]="s.dateDebut"></div>
        <div class="col-md-4"><label class="form-label" for="fin">Dernier jour</label><input id="fin" name="fin" type="date" class="form-control champ-arrondi" [min]="s.dateDebut ?? annee.dateDebut" [max]="annee.dateFin" [(ngModel)]="s.dateFin"></div>
        @if (national) {
          <div class="col-md-4"><label class="form-label" for="limite">Dossiers à envoyer avant le</label><input id="limite" name="limite" type="date" class="form-control champ-arrondi" [min]="annee.dateDebut" [max]="s.dateDebut ?? annee.dateFin" [(ngModel)]="s.dateLimiteDossiers"></div>
          <div class="col-md-8"><label class="form-label" for="centre">Centre d'examen</label><input id="centre" name="centre" class="form-control champ-arrondi" maxlength="150" [(ngModel)]="s.centre"></div>
        }
      </div>
      <fieldset class="mt-3"><legend class="form-label fs-6">Classes *</legend>
        <div class="d-flex flex-wrap gap-3">
          @for (c of choix.classes; track c.id) {
            <div class="form-check"><input type="checkbox" class="form-check-input" [id]="'c' + c.id" [name]="'c' + c.id" [ngModel]="s.classes.includes(c.id)" (ngModelChange)="cocher(c, $event)"><label class="form-check-label" [for]="'c' + c.id">{{ c.nom }}</label></div>
          } @empty { <span class="text-muted">Aucune classe cette année.</span> }
        </div></fieldset>
      <div class="d-flex flex-wrap gap-2 mt-3">
        <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">{{ session ? 'Enregistrer' : 'Ouvrir' }}</button>
        <button type="button" class="btn-pill btn-pill--contour" (click)="ferme.emit()">Annuler</button>
      </div>
    </form>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class SessionFormulaireComponent implements OnInit {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  @Input({ required: true }) choix!: ChoixSessionDto;
  @Input() session: SessionExamenDto | null = null;
  readonly ferme = output<void>();
  readonly enregistre = output<SessionExamenDto>();
  readonly libelles = EXAMENS;
  s!: SessionSaisieDto;
  occupe = false;

  constructor(private service: ExamensEcoleService) {}

  ngOnInit(): void {
    const s = this.session;
    if (s) {
      this.s = { anneeScolaireId: this.annee.id, type: s.type, libelle: s.libelle, dateDebut: s.dateDebut, dateFin: s.dateFin, dateLimiteDossiers: s.dateLimiteDossiers, centre: s.centre, classes: [...s.classes] };
      return;
    }
    const premier = this.choix.types.find((t) => this.choix.classes.some((c) => c.examen === t)) ?? 'BLANC';
    this.s = { anneeScolaireId: this.annee.id, type: premier, libelle: '', dateDebut: null, dateFin: null, dateLimiteDossiers: null, centre: null, classes: [] };
    this.changerType();
  }

  get national(): boolean {
    return estNational(this.s.type);
  }

  /** Les classes de l'examen sont déjà cochées. */
  changerType(): void {
    this.s.libelle = `${EXAMENS[this.s.type as TypeSessionExamen]} ${this.annee.libelle}`;
    this.s.classes = this.choix.classes.filter((c) => c.examen === this.s.type).map((c) => c.id);
  }

  cocher(c: ClasseExamenDto, oui: boolean): void {
    this.s.classes = oui ? [...this.s.classes, c.id] : this.s.classes.filter((x) => x !== c.id);
  }

  enregistrer(): void {
    this.occupe = true;
    const vide = (t: string | null): string | null => t || null;
    const dto = { ...this.s, dateDebut: vide(this.s.dateDebut), dateFin: vide(this.s.dateFin), dateLimiteDossiers: this.national ? vide(this.s.dateLimiteDossiers) : null, centre: this.national ? vide(this.s.centre) : null };
    executer(this.service.enregistrer(this.session?.id ?? null, dto), (r) => this.enregistre.emit(r), () => (this.occupe = false));
  }
}
