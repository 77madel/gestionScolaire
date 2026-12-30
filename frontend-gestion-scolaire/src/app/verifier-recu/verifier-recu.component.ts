import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { environment } from '../../environments/environment';

interface RecuPublic {
  ecole: string;
  numero: string;
  date: string;
  montant: number;
  eleve: string;
  valable: boolean;
  raison: string | null;
}

/** Page ouverte par le QR code d'un reçu d'école, sans compte (FRA-05). */
@Component({
  selector: 'app-verifier-recu',
  imports: [DatePipe, DecimalPipe],
  template: `
    <main class="controle">
      <h1 class="h4 mb-3">Vérification d'un reçu</h1>
      @if (recu; as r) {
        <div class="carte-arrondie">
          @if (r.valable) { <div class="alert alert-success"><strong>Reçu valable.</strong></div> }
          @else { <div class="alert alert-danger"><strong>Ce reçu n'a plus de valeur : {{ r.raison }}.</strong></div> }
          <h2 class="h5 mb-1">{{ r.montant | number }} FCFA</h2>
          <p class="mb-0">{{ r.ecole }}<br>Reçu {{ r.numero }} du {{ r.date | date: 'dd/MM/yyyy' }}<br>Élève : {{ r.eleve }}</p>
          <p class="text-muted mt-3 mb-0">Comparez ces lignes avec votre papier.</p>
        </div>
      } @else if (inconnu) { <div class="alert alert-danger"><strong>Ce reçu n'existe pas.</strong> Prévenez l'école.</div> }
      @else if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
      @else { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
    </main>
  `,
  styleUrl: '../controle-carte/controle-carte.component.scss',
})
export class VerifierRecuComponent implements OnInit {
  recu: RecuPublic | null = null;
  inconnu = false;
  erreur = '';

  constructor(private http: HttpClient, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.http.get<RecuPublic>(`${environment.apiUrl}/public/recus-scolarite/${encodeURIComponent(this.route.snapshot.paramMap.get('code') as string)}`).subscribe({
      next: (r) => (this.recu = r),
      error: (e: Error) => {
        if ((e.cause as HttpErrorResponse | undefined)?.status === 404) this.inconnu = true;
        else this.erreur = e.message;
      },
    });
  }
}
