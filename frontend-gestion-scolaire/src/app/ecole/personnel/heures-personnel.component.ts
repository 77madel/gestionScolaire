import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { FORMULAIRE, MoisEnseignantDto, PersonnelEcoleService, SiDroitEcoleDirective, TYPES_PERSONNEL, aujourdhui, confirmer, derniersMois, enHeures, executer, montrerDocument, telecharger } from '@core';
import { HeuresEnseignantComponent } from './heures-enseignant.component';
import { OngletsPersonnelComponent } from './onglets-personnel.component';

/** Les heures du mois, relevées dans l'emploi du temps et les appels, à valider avant la paie. */
@Component({
  selector: 'app-heures-personnel',
  imports: [FORMULAIRE, OngletsPersonnelComponent, HeuresEnseignantComponent, SiDroitEcoleDirective],
  template: `
    <section class="main-content">
      <app-onglets-personnel />
      <div class="section-body">
        @if (choisi; as c) {
          <button type="button" class="btn-pill btn-pill--contour mb-3" (click)="choisi = null; charger()">Retour à la liste</button>
          <div class="carte-arrondie">
            <h6>{{ c.enseignant }}, {{ libelleMois }}</h6>
            <app-heures-enseignant [enseignantId]="c.enseignantId" [mois]="mois" />
          </div>
        } @else {
          <div class="d-flex flex-wrap align-items-end gap-3 mb-3">
            <div><label class="form-label" for="mois">Mois</label><select id="mois" class="form-select champ-arrondi" [(ngModel)]="mois" (ngModelChange)="charger()">@for (m of listeMois; track m.valeur) { <option [value]="m.valeur">{{ m.libelle }}</option> }</select></div>
            <div class="form-check mb-2"><input id="vacataires" type="checkbox" class="form-check-input" [(ngModel)]="vacataires" (ngModelChange)="choix.clear()"><label class="form-check-label" for="vacataires">Vacataires seulement</label></div>
            <div class="ms-auto d-flex flex-wrap gap-2">
              <button *siDroitEcole="'HEURES_GERER'" type="button" class="btn-pill btn-pill--contour" [disabled]="occupe" (click)="relever()">Relever à nouveau</button>
              <button type="button" class="btn-pill btn-pill--contour" (click)="etat('pdf')">État à signer</button>
              <button type="button" class="btn-pill btn-pill--contour" (click)="etat('excel')">Excel</button>
            </div>
          </div>
          @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
          @if (liste) {
            <div class="carte-arrondie">
              <p class="text-muted small">Une heure est comptée quand le cours est dans l'emploi du temps et que son appel est fait. Le relevé se fait chaque nuit.</p>
              @if (lignes.length) {
                <div class="table-responsive"><table class="table table-generique align-middle mb-3">
                  <thead><tr>
                    <th *siDroitEcole="'HEURES_GERER'"><input type="checkbox" class="form-check-input" aria-label="Tout choisir" [checked]="choix.size > 0 && choix.size === aValider.length" (change)="toutChoisir()"></th>
                    <th>Enseignant</th><th>À valider</th><th>Validées</th><th>Contestées</th><th></th></tr></thead>
                  <tbody>@for (e of lignes; track e.enseignantId) {
                    <tr>
                      <td *siDroitEcole="'HEURES_GERER'">@if (e.aValider) { <input type="checkbox" class="form-check-input" [attr.aria-label]="'Choisir ' + e.enseignant" [checked]="choix.has(e.enseignantId)" (change)="basculer(e.enseignantId)"> }</td>
                      <td><strong>{{ e.enseignant }}</strong><small class="d-block text-muted">{{ types[e.type] }}</small></td>
                      <td>{{ e.aValider ? enHeures(e.aValider) : '' }}</td><td>{{ e.validees ? enHeures(e.validees) : '' }}</td>
                      <td>@if (e.contestees) { <span class="badge-statut badge-statut--rouge">{{ enHeures(e.contestees) }}</span> }</td>
                      <td class="text-end"><button type="button" class="btn-pill btn-pill--contour" (click)="choisi = e">Voir</button></td>
                    </tr>
                  }</tbody>
                </table></div>
                <button *siDroitEcole="'HEURES_GERER'" type="button" class="btn-pill btn-pill--plein" [disabled]="!choix.size || occupe" (click)="valider()">Valider les heures de {{ choix.size }} enseignant(s)</button>
              } @else { <p class="text-muted mb-0">Aucune heure relevée {{ vacataires ? 'pour les vacataires ' : '' }}ce mois.</p> }
            </div>
          } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
        }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class HeuresPersonnelComponent implements OnInit {
  readonly types = TYPES_PERSONNEL;
  readonly enHeures = enHeures;
  readonly listeMois = derniersMois(aujourdhui());
  mois = this.listeMois[0].valeur;
  vacataires = false;
  liste: MoisEnseignantDto[] | null = null;
  choix = new Set<string>();
  choisi: MoisEnseignantDto | null = null;
  occupe = false;
  erreur = '';

  constructor(private service: PersonnelEcoleService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    const demande = this.route.snapshot.queryParamMap.get('mois');
    if (this.listeMois.some((m) => m.valeur === demande)) this.mois = demande!;
    this.charger();
  }

  get libelleMois(): string {
    return this.listeMois.find((m) => m.valeur === this.mois)?.libelle ?? '';
  }

  get lignes(): MoisEnseignantDto[] {
    return (this.liste ?? []).filter((e) => !this.vacataires || e.type === 'VACATAIRE');
  }

  get aValider(): MoisEnseignantDto[] {
    return this.lignes.filter((e) => e.aValider);
  }

  charger(): void {
    const demande = this.mois;
    this.liste = null;
    this.choix.clear();
    this.erreur = '';
    this.service.heures(demande).subscribe({ next: (l) => { if (demande === this.mois) this.liste = l; }, error: (e: Error) => (this.erreur = e.message) });
  }

  basculer(id: string): void {
    if (!this.choix.delete(id)) this.choix.add(id);
  }

  toutChoisir(): void {
    this.choix = this.choix.size === this.aValider.length ? new Set() : new Set(this.aValider.map((e) => e.enseignantId));
  }

  relever(): void {
    this.occupe = true;
    executer(this.service.relever(this.mois), (l) => {
      this.occupe = false;
      this.liste = l;
      this.choix.clear();
      Swal.fire({ icon: 'success', title: 'Heures relevées', timer: 1500, showConfirmButton: false });
    }, () => (this.occupe = false));
  }

  valider(): void {
    const enseignants = [...this.choix], heures = this.aValider.filter((e) => this.choix.has(e.enseignantId)).reduce((t, e) => t + e.aValider, 0);
    executer(confirmer(`Valider ${enHeures(heures)} ?`, 'Valider', 'Une heure validée ne change plus, même si un appel est corrigé ensuite. Les heures contestées se traitent une par une.').pipe(switchMap(() => this.service.valider(this.mois, enseignants))), (l) => {
      this.liste = l;
      this.choix.clear();
    });
  }

  etat(format: 'pdf' | 'excel'): void {
    executer(this.service.etat(format, this.mois, this.vacataires), (b) => (format === 'pdf' ? montrerDocument(b, `heures-${this.mois}.pdf`) : telecharger(b, `heures-${this.mois}.xlsx`)));
  }
}
