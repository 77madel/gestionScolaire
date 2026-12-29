import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { alleger } from '@core';
import Swal from 'sweetalert2';

/** Photographier un document avec le téléphone, ou choisir un fichier déjà enregistré. */
@Component({
  selector: 'app-choix-fichier',
  imports: [FeatherModule],
  template: `
    <input #photo type="file" class="d-none" accept="image/*" [attr.capture]="capture" (change)="choisir(photo)" [attr.aria-label]="'Photographier : ' + nom">
    <input #fichier type="file" class="d-none" [accept]="accepte" (change)="choisir(fichier)" [attr.aria-label]="'Fichier : ' + nom">
    <button type="button" class="btn-pill btn-pill--contour me-2" (click)="photo.click()" [disabled]="occupe">
      <i-feather name="camera" class="icon-16"></i-feather> Prendre une photo</button>
    <button type="button" class="btn-pill btn-pill--contour" (click)="fichier.click()" [disabled]="occupe">
      <i-feather name="upload" class="icon-16"></i-feather> Choisir un fichier</button>`,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ChoixFichierComponent {
  @Input() nom = 'document';
  @Input() accepte = 'application/pdf,image/jpeg,image/png';
  @Input() occupe = false;
  @Input() coteMax = 1600;
  /** « user » pour un visage, « environment » pour un papier posé sur la table. */
  @Input() capture: 'user' | 'environment' = 'environment';
  @Output() fichier = new EventEmitter<File>();

  choisir(champ: HTMLInputElement): void {
    const choisi = champ.files?.[0];
    champ.value = '';
    if (!choisi) return;
    alleger(choisi, this.coteMax).subscribe({
      next: (f) => this.fichier.emit(f),
      error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Fichier trop lourd', text: e.message }),
    });
  }
}
