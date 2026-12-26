import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { environment } from '../../../environments/environment';

interface VerificationDto {
  /** Faux si le procès-verbal a été remplacé depuis. */
  valide: boolean;
  universite: string;
  numero: string;
  nom: string;
  prenom: string;
  formation: string;
  annee: string;
  semestre: number | null;
  emisLe: string;
}

/** Page ouverte par le QR code d'un relevé de notes : confirme le document, sans montrer aucune note (EF-DIP-04). */
@Component({
  selector: 'app-releve-public',
  imports: [DatePipe],
  template: `
    <main class="page-candidature">
      @if (releve; as r) {
        <header class="mb-3">
          <h1 class="h4 mb-0">{{ r.universite }}</h1>
          <div class="text-muted">Vérification d'un relevé de notes</div>
        </header>
        <div class="carte-arrondie">
          @if (r.valide) {
            <div class="alert alert-success"><strong>Relevé authentique.</strong> Édité le {{ r.emisLe | date: 'dd/MM/yyyy' }}.</div>
          } @else {
            <div class="alert alert-danger"><strong>Relevé annulé.</strong> L'université a modifié ces résultats depuis. Demandez un relevé plus récent.</div>
          }
          <h2 class="h5 mb-1">{{ r.prenom }} {{ r.nom }}</h2>
          <p class="text-muted">Relevé n° {{ r.numero }}</p>
          <p class="mb-0">{{ r.formation }}, <strong>{{ r.semestre ? 'semestre ' + r.semestre : 'année entière' }}</strong><br>Année académique {{ r.annee }}</p>
          <p class="text-muted mt-3 mb-0">Comparez ces informations et le numéro avec le document. Les notes ne sont pas affichées ici.</p>
        </div>
      } @else if (erreur) {
        <div class="carte-arrondie"><div class="alert alert-danger mb-0"><strong>Relevé non reconnu.</strong> {{ erreur }}</div></div>
      } @else {
        <div class="text-center py-5"><span class="spinner-border" role="status"></span></div>
      }
    </main>
  `,
  styleUrls: ['../universite.scss', '../candidature-en-ligne/candidature-en-ligne.component.scss'],
})
export class RelevePublicComponent implements OnInit {
  releve: VerificationDto | null = null;
  erreur = '';

  constructor(private http: HttpClient, private route: ActivatedRoute) {}

  ngOnInit(): void {
    const code = this.route.snapshot.paramMap.get('code') as string;
    this.http.get<VerificationDto>(`${environment.apiUrl}/public/releves/${encodeURIComponent(code)}`).subscribe({
      next: (r) => (this.releve = r),
      error: (e: Error) => (this.erreur = e.message),
    });
  }
}
