import { Component, Input, OnChanges } from '@angular/core';
import Swal from 'sweetalert2';
import { AnneeScolaireDto, DisponibiliteDto, EdtService, EnseignantDto, EnseignantService, FORMULAIRE, executer, heure } from '@core';
import { PlagesComponent } from './plages.component';

/** Quand un enseignant peut venir : surtout pour les vacataires. */
@Component({
  selector: 'app-edt-disponibilites',
  imports: [FORMULAIRE, PlagesComponent],
  template: `
    <div class="carte-arrondie">
      @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
      <label class="form-label" for="enseignant">Enseignant</label>
      <select id="enseignant" class="form-select champ-arrondi mb-3" style="max-width: 420px" [(ngModel)]="enseignantId" (ngModelChange)="charger()">
        <option value="" disabled>Choisir un enseignant</option>
        @for (e of enseignants; track e.id) { <option [value]="e.id">{{ e.nom }} {{ e.prenom }}</option> }
      </select>
      @if (plages; as p) {
        <form (ngSubmit)="enregistrer()">
          <div class="mb-2">
            <label class="me-3"><input type="radio" name="sens" [value]="true" [(ngModel)]="presences" (ngModelChange)="changerDeSens()"> Il ou elle vient seulement à ces heures</label>
            <label><input type="radio" name="sens" [value]="false" [(ngModel)]="presences" (ngModelChange)="changerDeSens()"> Il ou elle ne peut pas venir à ces heures</label>
          </div>
          <app-plages [plages]="p" [modele]="{ disponible: presences }" [vide]="presences && p.length ? 'Ne vient pas' : 'Aucune limite'"></app-plages>
          <p class="text-muted small mt-2">Sans aucune heure, l'enseignant est considéré comme toujours disponible.</p>
          <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button>
        </form>
      }
    </div>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class DisponibilitesComponent implements OnChanges {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  enseignants: EnseignantDto[] = [];
  enseignantId = '';
  plages: DisponibiliteDto[] | null = null;
  /** Vrai : les heures où il vient ; faux : celles où il ne peut pas. */
  presences = true;
  occupe = false;
  erreur = '';
  /** L'autre sens, gardé tel quel : une fiche peut mêler les deux. */
  private autres: DisponibiliteDto[] = [];

  constructor(private service: EdtService, private enseignantsService: EnseignantService) {}

  ngOnChanges(): void {
    if (!this.enseignants.length) {
      this.enseignantsService.findAll({ size: 200 }).subscribe({ next: (p) => (this.enseignants = p.content.filter((e) => e.statut === 'ACTIF')), error: (e: Error) => (this.erreur = e.message) });
    }
    if (this.enseignantId) this.charger();
  }

  charger(): void {
    this.plages = null;
    executer(this.service.disponibilites(this.enseignantId, this.annee.id), (d) => this.montrer(d));
  }

  changerDeSens(): void {
    [this.plages, this.autres] = [this.autres, this.plages ?? []];
  }

  enregistrer(): void {
    this.occupe = true;
    executer(this.service.reglerDisponibilites(this.enseignantId, this.annee.id, [...(this.plages ?? []), ...this.autres]), (d) => {
      this.occupe = false;
      this.montrer(d);
      Swal.fire({ icon: 'success', title: 'Disponibilités enregistrées', timer: 1500, showConfirmButton: false });
    }, () => (this.occupe = false));
  }

  private montrer(d: DisponibiliteDto[]): void {
    const lues = d.map((p) => ({ ...p, debut: heure(p.debut), fin: heure(p.fin) }));
    if (lues.length) this.presences = lues.some((p) => p.disponible);
    this.plages = lues.filter((p) => p.disponible === this.presences);
    this.autres = lues.filter((p) => p.disponible !== this.presences);
  }
}
