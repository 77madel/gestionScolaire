import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { environment } from '../../../environments/environment';

interface RecuPublicDto {
  /** Faux si le paiement a été annulé depuis. */
  valide: boolean;
  universite: string;
  numero: string;
  nom: string;
  prenom: string;
  formation: string;
  annee: string;
  montant: number;
  date: string;
}

/** Page ouverte par le QR code d'un reçu de paiement (EF-FIN-05). */
@Component({
  selector: 'app-recu-public',
  imports: [DatePipe, DecimalPipe],
  template: `
    <main class="page-candidature">
      @if (recu; as r) {
        <header class="mb-3">
          <h1 class="h4 mb-0">{{ r.universite }}</h1>
          <div class="text-muted">Vérification d'un reçu de paiement</div>
        </header>
        <div class="carte-arrondie">
          @if (r.valide) {
            <div class="alert alert-success"><strong>Reçu authentique.</strong></div>
          } @else {
            <div class="alert alert-danger"><strong>Reçu annulé.</strong> L'université a annulé ce paiement.</div>
          }
          <h2 class="h5 mb-1">{{ r.montant | number }} FCFA</h2>
          <p class="text-muted">Reçu n° {{ r.numero }}, payé le {{ r.date | date: 'dd/MM/yyyy' }}</p>
          <p class="mb-0"><strong>{{ r.prenom }} {{ r.nom }}</strong><br>{{ r.formation }}<br>Année académique {{ r.annee }}</p>
          <p class="text-muted mt-3 mb-0">Comparez le montant, le nom et le numéro avec le reçu.</p>
        </div>
      } @else if (erreur) {
        <div class="carte-arrondie"><div class="alert alert-danger mb-0"><strong>Reçu non reconnu.</strong> {{ erreur }}</div></div>
      } @else {
        <div class="text-center py-5"><span class="spinner-border" role="status"></span></div>
      }
    </main>
  `,
  styleUrls: ['../universite.scss', '../candidature-en-ligne/candidature-en-ligne.component.scss'],
})
export class RecuPublicComponent implements OnInit {
  recu: RecuPublicDto | null = null;
  erreur = '';

  constructor(private http: HttpClient, private route: ActivatedRoute) {}

  ngOnInit(): void {
    const code = this.route.snapshot.paramMap.get('code') as string;
    this.http.get<RecuPublicDto>(`${environment.apiUrl}/public/recus/${encodeURIComponent(code)}`).subscribe({
      next: (r) => (this.recu = r),
      error: (e: Error) => (this.erreur = e.message),
    });
  }
}
