import { AfterViewInit, Component, ElementRef, EventEmitter, OnDestroy, Output, ViewChild } from '@angular/core';

/** Un même code n'est relu qu'après ce temps : la carte reste devant l'appareil un instant. */
const PAUSE = 4000;
const ENTRE_LECTURES = 200;
const COTE = 640;

/** Lit des QR codes avec l'appareil photo, sans rien envoyer ailleurs. */
@Component({
  selector: 'app-lecteur-qr',
  template: `
    @if (erreur) { <div class="alert alert-danger mb-0">{{ erreur }}</div> }
    <video #video playsinline muted [hidden]="!!erreur"></video>
  `,
  styles: ['video { width: 100%; max-width: 420px; aspect-ratio: 4 / 3; object-fit: cover; border-radius: 16px; background: #000; }'],
})
export class LecteurQrComponent implements AfterViewInit, OnDestroy {
  @Output() lu = new EventEmitter<string>();
  @ViewChild('video') private video!: ElementRef<HTMLVideoElement>;
  erreur = '';
  private flux: MediaStream | null = null;
  private minuterie: ReturnType<typeof setInterval> | undefined;
  private fini = false;
  private dernier = { code: '', le: 0 };

  async ngAfterViewInit(): Promise<void> {
    try {
      const [lire, flux] = await Promise.all([import('jsqr').then((m) => m.default), navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } })]);
      this.flux = flux;
      if (this.fini) {
        this.arreter();
        return;
      }
      const video = this.video.nativeElement, toile = document.createElement('canvas'), dessin = toile.getContext('2d', { willReadFrequently: true })!;
      video.srcObject = flux;
      await video.play();
      this.minuterie = setInterval(() => {
        if (!video.videoWidth || document.hidden) return;
        const echelle = Math.min(1, COTE / Math.max(video.videoWidth, video.videoHeight));
        toile.width = Math.round(video.videoWidth * echelle);
        toile.height = Math.round(video.videoHeight * echelle);
        dessin.drawImage(video, 0, 0, toile.width, toile.height);
        const image = dessin.getImageData(0, 0, toile.width, toile.height), code = lire(image.data, image.width, image.height, { inversionAttempts: 'dontInvert' })?.data;
        if (!code || (code === this.dernier.code && Date.now() - this.dernier.le < PAUSE)) return;
        this.dernier = { code, le: Date.now() };
        this.lu.emit(code);
      }, ENTRE_LECTURES);
    } catch (e) {
      const refus = e instanceof DOMException && e.name === 'NotAllowedError';
      if (!this.fini) this.erreur = refus ? "L'appareil photo est bloqué. Autorisez-le pour ce site dans votre navigateur, puis recommencez." : "Aucun appareil photo utilisable ici. Cherchez l'élève par son nom, ou utilisez un téléphone.";
    }
  }

  ngOnDestroy(): void {
    this.fini = true;
    this.arreter();
  }

  private arreter(): void {
    clearInterval(this.minuterie);
    this.flux?.getTracks().forEach((t) => t.stop());
  }
}
