import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { environment } from '../../../environments/environment';

/** Une université vue par le SUPER_ADMIN : des totaux, jamais un étudiant ni une note. */
export interface FicheUniversiteDto {
  id: string;
  nom: string;
  active: boolean;
  /** Années ouvertes, dont viennent les étudiants et les versements ; null s'il n'y en a pas. */
  annees: string | null;
  etudiants: number;
  inscriptionsEnAttente: number;
  facultes: number;
  departements: number;
  formations: number;
  enseignants: number;
  comptes: number;
  verse: number;
  derniereConnexion: string | null;
}

/** Une fiche de chiffres par université, pour le super administrateur. */
@Component({
  selector: 'app-universites-plateforme',
  imports: [DatePipe, DecimalPipe, RouterLink],
  templateUrl: './universites.component.html',
  styleUrls: ['../universite.scss'],
})
export class UniversitesPlateformeComponent implements OnInit {
  universites: FicheUniversiteDto[] = [];
  chargement = true;
  erreur = '';

  constructor(private http: HttpClient) {}

  ngOnInit(): void {
    this.http
      .get<FicheUniversiteDto[]>(`${environment.apiUrl}/statistiques/plateforme/universites`)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (u) => (this.universites = u), error: (e: Error) => (this.erreur = e.message) });
  }
}
