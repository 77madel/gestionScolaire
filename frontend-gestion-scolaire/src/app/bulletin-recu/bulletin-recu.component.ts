import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { Observable, finalize } from 'rxjs';
import { telecharger } from '@core';
import { environment } from '../../environments/environment';

interface Lien { ecole: string; numeroMasque: string | null; codeEnvoye: boolean }
interface Ouvert { acces: string; eleve: string; periode: string; publieLe: string; confirme: boolean }

/** Page du lien personnel reçu par message. Sans le code envoyé au parent, elle ne dit rien de l'élève (NOT-19). */
@Component({
  selector: 'app-bulletin-recu',
  imports: [DatePipe, FormsModule],
  template: `
    <main class="controle">
      @if (perdu) { <div class="alert alert-danger"><strong>Ce lien ne marche plus.</strong> Demandez le bulletin à l'école.</div> }
      @else if (ouvert; as o) {
        <h1 class="h4 mb-3">Bulletin de {{ o.eleve }}</h1>
        <div class="carte-arrondie">
          <p>{{ o.periode }}, publié le {{ o.publieLe | date: 'dd/MM/yyyy' }} par {{ lien?.ecole }}.</p>
          @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
          <button type="button" class="btn-pill btn-pill--plein w-100 justify-content-center mb-2" [disabled]="occupe" (click)="lire(o)">Télécharger le bulletin</button>
          @if (o.confirme) { <div class="alert alert-success mb-0">Merci, l'école sait que vous l'avez reçu.</div> }
          @else { <button type="button" class="btn-pill btn-pill--contour w-100 justify-content-center" [disabled]="occupe" (click)="confirmer(o)">Je l'ai bien reçu</button> }
        </div>
      } @else if (lien; as l) {
        <h1 class="h4 mb-3">{{ l.ecole }}</h1>
        <div class="carte-arrondie">
          <p>Un bulletin vous attend. Pour l'ouvrir, il faut un code à six chiffres, envoyé au <strong>{{ l.numeroMasque }}</strong>.</p>
          @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
          @if (l.codeEnvoye) {
            <form (ngSubmit)="ouvrir()">
              <label class="form-label" for="code">Code reçu</label>
              <input id="code" name="code" class="form-control champ-arrondi mb-3" inputmode="numeric" autocomplete="one-time-code" maxlength="6" [(ngModel)]="code">
              <button type="submit" class="btn-pill btn-pill--plein w-100 justify-content-center mb-2" [disabled]="occupe || !complet">Ouvrir le bulletin</button>
            </form>
          }
          <button type="button" class="btn-pill w-100 justify-content-center" [class.btn-pill--plein]="!l.codeEnvoye" [class.btn-pill--contour]="l.codeEnvoye" [disabled]="occupe" (click)="demander()">{{ l.codeEnvoye ? 'Recevoir un autre code' : 'Recevoir le code' }}</button>
        </div>
      } @else if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
      @else { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
    </main>
  `,
  styleUrls: ['../ecole/_ui-ecole.scss', '../controle-carte/controle-carte.component.scss'],
})
export class BulletinRecuComponent implements OnInit {
  lien: Lien | null = null;
  ouvert: Ouvert | null = null;
  code = '';
  perdu = false;
  occupe = false;
  erreur = '';
  private base = '';

  constructor(private http: HttpClient, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.base = `${environment.apiUrl}/public/bulletins/${encodeURIComponent(this.route.snapshot.paramMap.get('jeton') as string)}`;
    this.faire(this.http.get<Lien>(this.base), (l) => (this.lien = l));
  }

  get complet(): boolean {
    return /^\d{6}$/.test(this.code.trim());
  }

  demander(): void {
    this.faire(this.http.post<Lien>(`${this.base}/code`, null), (l) => {
      this.lien = l;
      this.code = '';
    });
  }

  ouvrir(): void {
    if (this.complet) this.faire(this.http.post<Ouvert>(`${this.base}/ouvrir`, { code: this.code.trim() }), (o) => (this.ouvert = o));
  }

  lire(o: Ouvert): void {
    this.faire(this.http.get(`${this.base}/pdf`, { headers: { 'X-Bulletin-Acces': o.acces }, responseType: 'blob' }), (b) => telecharger(b, `bulletin-${o.eleve}-${o.periode}.pdf`));
  }

  confirmer(o: Ouvert): void {
    this.faire(this.http.post<void>(`${this.base}/confirmer`, null, { headers: { 'X-Bulletin-Acces': o.acces } }), () => (o.confirme = true));
  }

  private faire<T>(action: Observable<T>, ensuite: (r: T) => void): void {
    this.occupe = true;
    this.erreur = '';
    action.pipe(finalize(() => (this.occupe = false))).subscribe({
      next: ensuite,
      error: (e: Error) => {
        if ((e.cause as HttpErrorResponse | undefined)?.status === 404) this.perdu = true;
        else this.erreur = e.message;
      },
    });
  }
}
