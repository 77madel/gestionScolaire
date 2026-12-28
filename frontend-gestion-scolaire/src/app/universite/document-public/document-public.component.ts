import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { finalize } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DocumentPublicDto, TYPES_DOCUMENT } from '../diplomes/diplomes.model';

/** Vérification publique d'une attestation ou d'un diplôme, par QR code ou par numéro (EF-DIP-04, PR-18). */
@Component({
  selector: 'app-document-public',
  imports: [DatePipe, FormsModule],
  template: `
    <main class="page-candidature">
      <header class="mb-3">
        <h1 class="h4 mb-0">{{ document?.universite ?? universite }}</h1>
        <div class="text-muted">Vérification d'un diplôme ou d'une attestation</div>
      </header>
      @if (identifiant && universite) {
        <form #f="ngForm" class="carte-arrondie mb-3" (ngSubmit)="chercher()">
          <div class="mb-3"><label class="form-label" for="numero">Numéro du document</label>
            <input id="numero" name="numero" class="form-control" [(ngModel)]="numero" required maxlength="30" placeholder="DI-2026-00001"></div>
          <div class="mb-3"><label class="form-label" for="nom">Nom de famille du titulaire</label>
            <input id="nom" name="nom" class="form-control" [(ngModel)]="nom" required maxlength="100" autocomplete="off"></div>
          <button type="submit" class="btn btn-primary" [disabled]="f.invalid || occupe">Vérifier</button>
        </form>
      }
      @if (document; as d) {
        <div class="carte-arrondie">
          @switch (d.etat) {
            @case ('VALIDE') { <div class="alert alert-success"><strong>Document authentique.</strong> Édité le {{ d.emisLe | date: 'dd/MM/yyyy' }}.</div> }
            @case ('REMPLACE') { <div class="alert alert-danger"><strong>Document annulé.</strong> Un duplicata l'a remplacé. Demandez-le au titulaire.</div> }
            @case ('ANNULE') { <div class="alert alert-danger"><strong>Document annulé.</strong> L'université ne le reconnaît plus.</div> }
          }
          <h2 class="h5 mb-1">{{ d.prenom }} {{ d.nom }}</h2>
          <p class="text-muted">{{ types[d.type] }} n° {{ d.numero }}</p>
          <p class="mb-0"><strong>{{ d.diplome }}</strong><br>{{ d.formation }}<br>Année académique {{ d.annee }}</p>
          <p class="text-muted mt-3 mb-0">Comparez ces informations et le numéro avec le document. Les notes ne sont pas affichées ici.</p>
        </div>
      } @else if (erreur) {
        <div class="carte-arrondie"><div class="alert alert-danger mb-0"><strong>Document non reconnu.</strong> {{ erreur }}</div></div>
      } @else if (occupe) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
    </main>
  `,
  styleUrls: ['../universite.scss', '../candidature-en-ligne/candidature-en-ligne.component.scss'],
})
export class DocumentPublicComponent implements OnInit {
  /** Présent quand la page demande un numéro ; absent derrière un QR code. */
  identifiant = '';
  universite = '';
  numero = '';
  nom = '';
  document: DocumentPublicDto | null = null;
  occupe = false;
  erreur = '';
  readonly types = TYPES_DOCUMENT;
  private readonly api = `${environment.apiUrl}/public/documents`;

  constructor(private http: HttpClient, private route: ActivatedRoute) {}

  ngOnInit(): void {
    const code = this.route.snapshot.paramMap.get('code');
    if (code) {
      this.lire(encodeURIComponent(code));
      return;
    }
    this.identifiant = encodeURIComponent(this.route.snapshot.paramMap.get('universite') as string);
    this.http.get<{ nom: string }>(`${this.api}/universites/${this.identifiant}`).subscribe({ next: (u) => (this.universite = u.nom), error: (e: Error) => (this.erreur = e.message) });
  }

  chercher(): void {
    this.lire(`universites/${this.identifiant}/${encodeURIComponent(this.numero.trim())}`, { nom: this.nom.trim() });
  }

  private lire(chemin: string, params: Record<string, string> = {}): void {
    this.document = null;
    this.erreur = '';
    this.occupe = true;
    this.http.get<DocumentPublicDto>(`${this.api}/${chemin}`, { params }).pipe(finalize(() => (this.occupe = false))).subscribe({
      next: (d) => (this.document = d),
      error: (e: Error) => (this.erreur = e.message),
    });
  }
}
