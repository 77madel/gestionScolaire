import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { environment } from '../../../environments/environment';

export interface ConfidentialiteDto {
  universite: string;
  responsable: string | null;
  contact: string | null;
  recepisse: string | null;
  conservationAnnees: number;
  complement: string | null;
}

/** Page publique : les données gardées par l'université, pourquoi, combien de temps, et les droits de chacun (ENF-DCP-02). */
@Component({
  selector: 'app-confidentialite',
  templateUrl: './confidentialite.component.html',
  styleUrls: ['../universite.scss', '../candidature-en-ligne/candidature-en-ligne.component.scss'],
})
export class ConfidentialiteComponent implements OnInit {
  page: ConfidentialiteDto | null = null;
  erreur = '';

  constructor(private http: HttpClient, private route: ActivatedRoute) {}

  ngOnInit(): void {
    const universite = this.route.snapshot.paramMap.get('universite') as string;
    this.http.get<ConfidentialiteDto>(`${environment.apiUrl}/public/confidentialite/${encodeURIComponent(universite)}`).subscribe({
      next: (p) => (this.page = p),
      error: (e: Error) => (this.erreur = e.message),
    });
  }
}
