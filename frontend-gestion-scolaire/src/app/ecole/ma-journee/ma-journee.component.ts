import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { PaiementScolariteService, STATUTS_DOSSIER, SiDroitEcoleDirective, StatutDossier, TypePaiement } from '@core';
import { environment } from '../../../environments/environment';

interface MaJournee {
  jour: string;
  enAttente: number;
  aReprendre: number;
  valideesAujourdhui: number;
  inscriptions: { id: string; eleve: string; classe: string | null; statut: StatutDossier; motif: string | null }[];
  encaisse: number;
  recus: { id: string; eleveId: string; eleve: string; numero: string | null; type: TypePaiement; montant: number; annule: boolean }[];
}

/** Accueil de qui inscrit et encaisse : ses gestes du jour, et ce qu'il a déjà fait. */
@Component({
  selector: 'app-ma-journee',
  imports: [DatePipe, DecimalPipe, FeatherModule, RouterLink, SiDroitEcoleDirective],
  templateUrl: './ma-journee.component.html',
  styleUrls: ['../_ui-ecole.scss', './ma-journee.component.scss'],
})
export class MaJourneeComponent implements OnInit {
  readonly dossier = STATUTS_DOSSIER;
  journee: MaJournee | null = null;
  erreur = '';

  constructor(private http: HttpClient, private paiements: PaiementScolariteService) {}

  ngOnInit(): void {
    this.http.get<MaJournee>(`${environment.apiUrl}/ma-journee`).subscribe({ next: (j) => (this.journee = j), error: (e: Error) => (this.erreur = e.message) });
  }

  recu(id: string, numero: string | null): void {
    this.paiements.telechargerRecu(id, `recu-${numero || id}.pdf`);
  }
}
