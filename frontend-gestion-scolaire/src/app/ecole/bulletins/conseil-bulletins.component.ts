import { DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, Output } from '@angular/core';
import { concat, finalize, toArray } from 'rxjs';
import { BulletinResumeDto, BulletinsEcoleService, FORMULAIRE, appreciationProposee, executer } from '@core';
import Swal from 'sweetalert2';

interface Ligne { b: BulletinResumeDto; texte: string; mention: string; modifiable: boolean }

/** Appréciation générale et mention de chaque élève, pendant le conseil de classe. */
@Component({
  selector: 'app-conseil-bulletins',
  imports: [FORMULAIRE, DecimalPipe],
  template: `
    <form class="carte-arrondie" (ngSubmit)="enregistrer()">
      @if (aEcrire) { <button type="button" class="btn-pill btn-pill--contour mb-3" [disabled]="!aProposer.length" (click)="proposer()">Proposer une phrase pour les cases vides</button> }
      @else { <div class="alert alert-info">Ces bulletins sont contrôlés ou publiés : l'avis du conseil ne change plus.</div> }
      @for (l of lignes; track l.b.id) {
        <div class="row g-2 py-3 border-top">
          <div class="col-md-3"><strong>{{ l.b.eleve }}</strong>
            <span class="d-block text-muted">{{ l.b.moyenne === null ? 'Pas de note' : (l.b.moyenne | number: '1.2-2') + ' sur ' + bareme }}@if (l.b.rang) {, rang {{ l.b.rang }}}</span>
            <span class="d-block text-muted">{{ (l.b.heuresAbsence | number: '1.0-1') ?? 0 }} h d'absence</span></div>
          <div class="col-md-6"><label class="form-label" [for]="'t' + l.b.id">Avis du conseil</label>
            <textarea [id]="'t' + l.b.id" [name]="'t' + l.b.id" class="form-control champ-arrondi" rows="2" maxlength="600" [disabled]="!l.modifiable" [(ngModel)]="l.texte"></textarea></div>
          <div class="col-md-3"><label class="form-label" [for]="'m' + l.b.id">Mention</label>
            <select [id]="'m' + l.b.id" [name]="'m' + l.b.id" class="form-select champ-arrondi" [disabled]="!l.modifiable" [(ngModel)]="l.mention">
              <option value="">Automatique{{ l.b.mentionChoisie ? '' : ' (' + (l.b.mention ?? 'aucune') + ')' }}</option>
              <option value="AUCUNE">Aucune</option>
              @for (m of mentions; track m) { <option [value]="m">{{ m }}</option> }
            </select></div>
        </div>
      }
      @if (aEcrire) { <button type="submit" class="btn-pill btn-pill--plein mt-3" [disabled]="occupe || !changees.length">Enregistrer</button> }
    </form>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ConseilBulletinsComponent implements OnChanges {
  @Input({ required: true }) bulletins!: BulletinResumeDto[];
  @Input({ required: true }) bareme!: number;
  @Output() ecrit = new EventEmitter<void>();
  readonly mentions = ['Félicitations', "Tableau d'honneur", 'Encouragements', 'Avertissement', 'Blâme'];
  lignes: Ligne[] = [];
  occupe = false;

  constructor(private service: BulletinsEcoleService) {}

  ngOnChanges(): void {
    this.lignes = this.bulletins.map((b) => ({ b, texte: b.appreciation ?? '', mention: this.choisie(b), modifiable: b.statut === 'BROUILLON' }));
  }

  private choisie(b: BulletinResumeDto): string {
    return b.mentionChoisie ? b.mention ?? 'AUCUNE' : '';
  }

  get aEcrire(): boolean {
    return this.lignes.some((l) => l.modifiable);
  }

  get aProposer(): Ligne[] {
    return this.lignes.filter((l) => l.modifiable && l.b.moyenne !== null && !l.texte.trim());
  }

  get changees(): Ligne[] {
    return this.lignes.filter((l) => l.modifiable && (l.texte.trim() !== (l.b.appreciation ?? '') || l.mention !== this.choisie(l.b)));
  }

  proposer(): void {
    this.aProposer.forEach((l) => (l.texte = appreciationProposee(l.b.moyenne as number, this.bareme, true)));
  }

  enregistrer(): void {
    this.occupe = true;
    executer(concat(...this.changees.map((l) => this.service.ecrireConseil(l.b.id, l.texte, l.mention))).pipe(toArray(), finalize(() => (this.occupe = false))), () => {
      Swal.fire({ icon: 'success', title: 'Avis enregistrés', timer: 1500, showConfirmButton: false });
      this.ecrit.emit();
    });
  }
}
