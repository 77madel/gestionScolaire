import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { environment } from '../../environments/environment';

interface DocumentPublic {
  etablissement: string;
  document: string;
  numero: string;
  concerne: string;
  delivreLe: string;
  annuleLe: string | null;
}

/** Page ouverte par le QR code d'un certificat, d'une attestation, d'un relevé ou d'un bulletin, sans compte (DOC-02). */
@Component({
  selector: 'app-verifier-document',
  imports: [DatePipe],
  template: `
    <main class="controle">
      <h1 class="h4 mb-3">Vérification d'un document</h1>
      @if (d; as x) {
        <div class="carte-arrondie">
          @if (x.annuleLe) { <div class="alert alert-danger"><strong>Ce document n'est plus valable depuis le {{ x.annuleLe | date: 'dd/MM/yyyy' }}.</strong></div> }
          @else { <div class="alert alert-success"><strong>Document authentique.</strong></div> }
          <h2 class="h5 mb-1">{{ x.document }}</h2>
          <p class="mb-0">{{ x.etablissement }}<br>Numéro {{ x.numero }}, délivré le {{ x.delivreLe | date: 'dd/MM/yyyy' }}<br>{{ x.concerne }}</p>
          <p class="text-muted mt-3 mb-0">Comparez ces lignes avec votre papier.</p>
        </div>
      } @else if (inconnu) { <div class="alert alert-danger"><strong>Ce document n'existe pas.</strong> Prévenez l'école.</div> }
      @else if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
      @else { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
    </main>
  `,
  styleUrl: '../controle-carte/controle-carte.component.scss',
})
export class VerifierDocumentComponent implements OnInit {
  d: DocumentPublic | null = null;
  inconnu = false;
  erreur = '';

  constructor(private http: HttpClient, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.http.get<DocumentPublic>(`${environment.apiUrl}/public/documents-scolaires/${encodeURIComponent(this.route.snapshot.paramMap.get('code') as string)}`).subscribe({
      next: (d) => (this.d = d),
      error: (e: Error) => {
        if ((e.cause as HttpErrorResponse | undefined)?.status === 404) this.inconnu = true;
        else this.erreur = e.message;
      },
    });
  }
}
