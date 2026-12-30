import { DecimalPipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { ControlContainer, NgForm } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { AnneeScolaireDto, FORMULAIRE, Rythme, TrancheDto, decouper, somme } from '@core';

/** Découpe une somme en tranches datées ; à placer dans un formulaire. */
@Component({
  selector: 'app-tranches',
  imports: [FORMULAIRE, FeatherModule, DecimalPipe],
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
  template: `
    <div class="d-flex flex-wrap gap-2 mb-2">
      <button type="button" class="btn-pill btn-pill--contour" (click)="proposer('MENSUEL')" [disabled]="!total">Chaque mois</button>
      <button type="button" class="btn-pill btn-pill--contour" (click)="proposer('TRIMESTRIEL')" [disabled]="!total">Chaque trimestre</button>
      <button type="button" class="btn-pill btn-pill--contour" (click)="ajouter()" [disabled]="tranches.length >= 24"><i-feather name="plus" class="icon-16"></i-feather> Une tranche</button>
    </div>
    @for (t of tranches; track t; let i = $index) {
      <div class="d-flex flex-wrap gap-2 mb-2">
        <input class="form-control champ-arrondi flex-grow-1 w-auto" [name]="nom + 'libelle' + i" [(ngModel)]="t.libelle" required maxlength="100" [attr.aria-label]="'Nom de la tranche ' + (i + 1)">
        <input type="date" class="form-control champ-arrondi w-auto" [name]="nom + 'date' + i" [(ngModel)]="t.dateEcheance" required [max]="annee.dateFin" [attr.aria-label]="'Date de la tranche ' + (i + 1)">
        <input type="number" step="1" min="1" class="form-control champ-arrondi montant" [name]="nom + 'montant' + i" [(ngModel)]="t.montant" required [attr.aria-label]="'Montant de la tranche ' + (i + 1)">
        <button type="button" class="btn-icone btn-icone--rouge" [title]="'Retirer la tranche ' + (i + 1)" (click)="tranches.splice(i, 1)"><i-feather name="x" class="icon-16"></i-feather></button>
      </div>
    }
    @if (tranches.length && ecart) {
      <p class="text-danger mb-2">{{ ecart > 0 ? 'Il manque ' : 'Il y a en trop ' }}{{ (ecart > 0 ? ecart : -ecart) | number }} FCFA pour faire {{ total | number }} FCFA.</p>
    }
  `,
  styleUrls: ['../_ui-ecole.scss'],
  styles: '.montant { width: 140px; }',
})
export class TranchesComponent {
  @Input({ required: true }) tranches!: TrancheDto[];
  @Input({ required: true }) total!: number;
  @Input({ required: true }) annee!: AnneeScolaireDto;
  /** Distingue les champs quand le formulaire a plusieurs listes. */
  @Input() nom = '';

  get ecart(): number {
    return this.total - somme(this.tranches.map((t) => t.montant));
  }

  proposer(rythme: Rythme): void {
    this.tranches.splice(0, this.tranches.length, ...decouper(this.total, this.annee, rythme));
  }

  ajouter(): void {
    this.tranches.push({ libelle: `Tranche ${this.tranches.length + 1}`, dateEcheance: '', montant: this.ecart > 0 ? this.ecart : null });
  }
}
