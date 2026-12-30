import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges } from '@angular/core';
import { Observable, switchMap } from 'rxjs';
import { CoursSansAppelDto, DetailHeuresDto, DroitsEcoleService, FORMULAIRE, HeureEcoleDto, HeureEcoleSaisieDto, PersonnelEcoleService, STATUTS_HEURE_ECOLE, StatutHeureEcole, aujourdhui, demanderTexte, enHeures, executer, heure } from '@core';

/** Les heures d'un enseignant sur un mois. Sans enseignant, celles du compte connecté, qu'il peut contester. */
@Component({
  selector: 'app-heures-enseignant',
  imports: [DatePipe, FORMULAIRE],
  template: `
    @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
    @if (d; as d) {
      <p>Validées : <strong>{{ enHeures(total('VALIDEE')) }}</strong>. À valider : <strong>{{ enHeures(total('A_VALIDER')) }}</strong>.@if (total('CONTESTEE'); as c) { Contestées : <strong>{{ enHeures(c) }}</strong>.}</p>
      @for (h of d.heures; track h.id) {
        <div class="border-top py-2">
          <div class="d-flex flex-wrap align-items-center gap-2">
            <div class="me-auto"><strong>{{ h.date | date: 'EEEE d MMMM' }}</strong>, {{ court(h.debut) }} à {{ court(h.fin) }}, {{ enHeures(h.duree) }}
              <small class="d-block text-muted">{{ h.cours }}{{ h.remplacement ? ', en remplacement' : '' }}{{ h.ajoutee ? ', ajoutée à la main' : '' }}@if (h.motif) {. Remarque : {{ h.motif }}}</small></div>
            <span class="badge-statut badge-statut--{{ statuts[h.statut].couleur }}">{{ statuts[h.statut].libelle }}</span>
            @if (gere && enCours !== h.id) { <button type="button" class="btn-pill btn-pill--contour" (click)="ouvrir(h)">{{ h.statut === 'A_VALIDER' || h.statut === 'CONTESTEE' ? 'Décider' : 'Changer' }}</button> }
            @if (!enseignantId && (h.statut === 'A_VALIDER' || h.statut === 'CONTESTEE')) { <button type="button" class="btn-pill btn-pill--contour" (click)="contester(h)">Contester</button> }
          </div>
          @if (enCours === h.id) {
            <form class="d-flex flex-wrap align-items-end gap-2 mt-2" (ngSubmit)="decider(h)">
              <div><label class="form-label" for="statut">Décision</label><select id="statut" name="statut" class="form-select champ-arrondi" [(ngModel)]="statut"><option value="VALIDEE">Valider</option><option value="ECARTEE">Ne pas retenir</option><option value="A_VALIDER">Laisser à valider</option></select></div>
              <div><label class="form-label" for="duree">Heures</label><input id="duree" name="duree" type="number" min="0.25" max="12" step="0.25" class="form-control champ-arrondi" style="width: 100px" required [(ngModel)]="duree"></div>
              <div class="flex-grow-1"><label class="form-label" for="motif">Remarque {{ statut === 'ECARTEE' ? '*' : '' }}</label><input id="motif" name="motif" class="form-control champ-arrondi" maxlength="255" [required]="statut === 'ECARTEE'" [(ngModel)]="motif"></div>
              <button type="submit" class="btn-pill btn-pill--plein">Enregistrer</button><button type="button" class="btn-pill btn-pill--contour" (click)="enCours = ''">Annuler</button>
            </form>
          }
        </div>
      } @empty { <p class="text-muted">Aucune heure comptée ce mois.</p> }

      @if (d.sansAppel.length) {
        <h6 class="mt-4">Cours sans appel <span class="pastille-compte">{{ d.sansAppel.length }}</span></h6>
        <p class="text-muted small">Ces heures ne sont pas comptées. {{ enseignantId ? "Demandez à l'enseignant de faire l'appel, ou comptez l'heure avec un motif." : "Faites l'appel pour qu'elles soient comptées, ou voyez le responsable pédagogique." }}</p>
        @for (c of d.sansAppel; track $index) {
          <div class="d-flex flex-wrap align-items-center gap-2 border-top py-2"><span class="me-auto">{{ c.date | date: 'EEEE d MMMM' }}, {{ court(c.debut) }} à {{ court(c.fin) }}<small class="d-block text-muted">{{ c.cours }}</small></span>
            @if (gere) { <button type="button" class="btn-pill btn-pill--contour" (click)="compter(c)">Compter quand même</button> }</div>
        }
      }
      @if (gere) {
        @if (ajout; as a) {
          <form class="d-flex flex-wrap align-items-end gap-2 mt-4 border-top pt-3" (ngSubmit)="ajouter(a)">
            <h6 class="w-100">Ajouter une heure</h6>
            <div><label class="form-label" for="date">Jour *</label><input id="date" name="date" type="date" class="form-control champ-arrondi" required [max]="jour" [(ngModel)]="a.date"></div>
            <div><label class="form-label" for="debut">De *</label><input id="debut" name="debut" type="time" class="form-control champ-arrondi" required [(ngModel)]="a.debut"></div>
            <div><label class="form-label" for="fin">À *</label><input id="fin" name="fin" type="time" class="form-control champ-arrondi" required [(ngModel)]="a.fin"></div>
            <div class="flex-grow-1"><label class="form-label" for="cours">Classe et matière *</label><input id="cours" name="cours" class="form-control champ-arrondi" required maxlength="255" [(ngModel)]="a.cours"></div>
            <div class="flex-grow-1"><label class="form-label" for="pourquoi">Pourquoi sans appel ? *</label><input id="pourquoi" name="pourquoi" class="form-control champ-arrondi" required maxlength="255" [(ngModel)]="a.motif"></div>
            <button type="submit" class="btn-pill btn-pill--plein">Ajouter</button><button type="button" class="btn-pill btn-pill--contour" (click)="ajout = null">Annuler</button>
          </form>
        } @else { <button type="button" class="btn-pill btn-pill--contour mt-3" (click)="compter(null)">Ajouter une heure</button> }
      }
    } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class HeuresEnseignantComponent implements OnChanges {
  @Input() enseignantId = '';
  @Input({ required: true }) mois = '';
  readonly statuts = STATUTS_HEURE_ECOLE;
  readonly enHeures = enHeures;
  readonly court = heure;
  readonly jour = aujourdhui();
  d: DetailHeuresDto | null = null;
  erreur = '';
  enCours = '';
  statut: StatutHeureEcole = 'VALIDEE';
  duree = 0;
  motif = '';
  ajout: HeureEcoleSaisieDto | null = null;

  constructor(private service: PersonnelEcoleService, private droits: DroitsEcoleService) {}

  get gere(): boolean {
    return !!this.enseignantId && this.droits.peut('HEURES_GERER');
  }

  ngOnChanges(): void {
    this.d = null;
    this.ajout = null;
    this.charger();
  }

  private charger(): void {
    const demande = this.mois;
    this.enCours = '';
    this.erreur = '';
    this.service.detail(this.enseignantId, demande).subscribe({ next: (d) => { if (demande === this.mois) this.d = d; }, error: (e: Error) => (this.erreur = e.message) });
  }

  total(statut: StatutHeureEcole): number {
    return (this.d?.heures ?? []).filter((h) => h.statut === statut).reduce((t, h) => t + h.duree, 0);
  }

  ouvrir(h: HeureEcoleDto): void {
    this.enCours = h.id;
    this.statut = h.statut === 'ECARTEE' ? 'ECARTEE' : 'VALIDEE';
    this.duree = h.duree;
    this.motif = h.motif ?? '';
  }

  decider(h: HeureEcoleDto): void {
    this.faire(this.service.deciderHeure(h.id, this.statut, this.duree, this.motif.trim() || null));
  }

  contester(h: HeureEcoleDto): void {
    this.faire(demanderTexte("Qu'est-ce qui n'est pas juste ?", 'Envoyer', 255, "Ex. J'ai fait 3 heures").pipe(switchMap((motif) => this.service.contester(h.id, motif))));
  }

  compter(c: CoursSansAppelDto | null): void {
    this.ajout = { enseignantId: this.enseignantId, date: c?.date ?? '', debut: c ? heure(c.debut) : '', fin: c ? heure(c.fin) : '', cours: c?.cours ?? '', motif: '' };
    setTimeout(() => document.getElementById(c ? 'pourquoi' : 'date')?.focus());
  }

  ajouter(a: HeureEcoleSaisieDto): void {
    this.faire(this.service.ajouterHeure(a), () => (this.ajout = null));
  }

  private faire(action: Observable<void>, ensuite: () => void = () => undefined): void {
    executer(action, () => {
      ensuite();
      this.charger();
    });
  }
}
