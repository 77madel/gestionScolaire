import { Component, EventEmitter, Input, OnChanges, OnDestroy, Output } from '@angular/core';
import { executer } from '../confirmation';
import { DiplomesService } from './diplomes.service';

/** Import de la signature d'un signataire. Le serveur enlève le papier et les marges ; l'aperçu montre le résultat. */
@Component({
  selector: 'app-signature',
  template: `
    <input #fichier type="file" class="d-none" accept="application/pdf,image/jpeg,image/png" aria-label="Fichier de la signature" (change)="importer(fichier)">
    <div class="d-flex flex-wrap align-items-center gap-2">
      @if (signature) {
        <div class="apercu">@if (image) { <img [src]="image" alt="Signature importée"> }</div>
        <button type="button" class="btn-pill btn-pill--contour" [disabled]="envoi || !titulaire.trim()" (click)="fichier.click()">{{ envoi ? 'Envoi…' : 'Changer la signature' }}</button>
        <button type="button" class="btn-pill btn-pill--contour" (click)="signatureChange.emit(null)">Retirer</button>
      } @else {
        <button type="button" class="btn-pill btn-pill--contour" [disabled]="envoi || !titulaire.trim()" (click)="fichier.click()">{{ envoi ? 'Envoi…' : 'Importer la signature' }}</button>
        <small class="text-muted">{{ titulaire.trim() ? 'PDF ou photo, sur une feuille blanche. Sans import, le document se signe à la main.' : 'Écrivez d’abord le nom du signataire.' }}</small>
      }
    </div>`,
  styles: `
    .apercu { width: 160px; height: 64px; padding: 4px; background: #fff; border: 1px solid var(--ui-border); border-radius: 8px; }
    .apercu img { width: 100%; height: 100%; object-fit: contain; }`,
  styleUrls: ['../universite.scss'],
})
export class SignatureComponent implements OnChanges, OnDestroy {
  @Input() titulaire = '';
  @Input() signature: string | null = null;
  @Output() signatureChange = new EventEmitter<string | null>();
  /** Adresse de l'image, vide sans signature. */
  @Output() imageChange = new EventEmitter<string>();

  image = '';
  envoi = false;
  private affichee: string | null = null;

  constructor(private api: DiplomesService) {}

  ngOnChanges(): void {
    const id = this.signature;
    if (id === this.affichee) return;
    this.affichee = id;
    this.oublier();
    // L'écran qui contient ce composant est en train de s'afficher : il change juste après.
    queueMicrotask(() => this.imageChange.emit(this.image));
    if (!id) return;
    this.api.imageSignature(id).subscribe((blob) => {
      if (this.affichee !== id) return;
      this.image = URL.createObjectURL(blob);
      this.imageChange.emit(this.image);
    });
  }

  ngOnDestroy(): void {
    this.affichee = null;
    this.oublier();
  }

  private oublier(): void {
    if (this.image) URL.revokeObjectURL(this.image);
    this.image = '';
  }

  async importer(champ: HTMLInputElement): Promise<void> {
    const fichier = champ.files?.[0];
    champ.value = '';
    if (!fichier || this.envoi) return;
    this.envoi = true;
    const titulaire = this.titulaire.trim();
    const envoye = await redresser(fichier);
    executer(this.api.deposerSignature(envoye, fichier.name, titulaire), (s) => {
      this.envoi = false;
      this.signatureChange.emit(s.id);
    }, () => (this.envoi = false));
  }
}

/** Remet droite une photo de téléphone et l'allège. Le serveur jugera un fichier que le navigateur ne sait pas lire. */
async function redresser(fichier: File): Promise<Blob> {
  if (!fichier.type.startsWith('image/')) return fichier;
  try {
    const photo = await createImageBitmap(fichier, { imageOrientation: 'from-image' });
    const echelle = Math.min(1, 2000 / Math.max(photo.width, photo.height));
    const toile = document.createElement('canvas');
    toile.width = Math.round(photo.width * echelle);
    toile.height = Math.round(photo.height * echelle);
    toile.getContext('2d')?.drawImage(photo, 0, 0, toile.width, toile.height);
    photo.close();
    return await new Promise<Blob>((fini) => toile.toBlob((b) => fini(b ?? fichier), fichier.type, 0.92));
  } catch {
    return fichier;
  }
}
