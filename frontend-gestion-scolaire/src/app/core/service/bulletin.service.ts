import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { BulletinDto, BulletinGenerationNiveauResultatDto } from '../models/api/bulletin.model';
import { Page } from '../models/api/page.model';
import Swal from 'sweetalert2';

@Injectable({ providedIn: 'root' })
export class BulletinService {
  private readonly base = `${environment.apiUrl}/bulletins`;

  constructor(private http: HttpClient) {}

  findById(id: string): Observable<BulletinDto> {
    return this.http.get<BulletinDto>(`${this.base}/${id}`);
  }

  findByEleve(eleveId: string, options?: { page?: number; size?: number }): Observable<Page<BulletinDto>> {
    const params = new HttpParams()
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 20);
    return this.http.get<Page<BulletinDto>>(`${this.base}/eleve/${eleveId}`, { params });
  }

  classement(classeId: string, periodeId: string): Observable<BulletinDto[]> {
    const params = new HttpParams().set('classeId', classeId).set('periodeId', periodeId);
    return this.http.get<BulletinDto[]>(`${this.base}/classement`, { params });
  }

  generer(eleveId: string, classeId: string, periodeId: string): Observable<BulletinDto> {
    const params = new HttpParams().set('eleveId', eleveId).set('classeId', classeId).set('periodeId', periodeId);
    return this.http.post<BulletinDto>(`${this.base}/generer`, {}, { params });
  }

  /** Génère en une fois le bulletin de chaque élève validé de la classe qui n'en a pas déjà pour cette période. */
  genererPourClasse(classeId: string, periodeId: string): Observable<BulletinDto[]> {
    const params = new HttpParams().set('classeId', classeId).set('periodeId', periodeId);
    return this.http.post<BulletinDto[]>(`${this.base}/generer-masse`, {}, { params });
  }

  /** Génère en une fois les bulletins de toutes les classes d'un niveau pour cette période - cf. NOT-08. */
  genererPourNiveau(niveauId: string, periodeId: string): Observable<BulletinGenerationNiveauResultatDto[]> {
    const params = new HttpParams().set('niveauId', niveauId).set('periodeId', periodeId);
    return this.http.post<BulletinGenerationNiveauResultatDto[]>(`${this.base}/generer-masse-niveau`, {}, { params });
  }

  publier(id: string): Observable<BulletinDto> {
    return this.http.post<BulletinDto>(`${this.base}/${id}/publier`, {});
  }

  nouvelleVersion(id: string): Observable<BulletinDto> {
    return this.http.post<BulletinDto>(`${this.base}/${id}/nouvelle-version`, {});
  }

  /** Réservée au professeur principal de la classe (ou à l'administration/la pédagogie) - cf. NOT-04. */
  saisirAppreciationGenerale(id: string, appreciation: string): Observable<BulletinDto> {
    return this.http.put<BulletinDto>(`${this.base}/${id}/appreciation-generale`, { appreciation });
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  /** Même contrainte que pour la carte élève : endpoint protégé JWT, téléchargement via blob authentifié. */
  telecharger(bulletinId: string, nomFichier: string): void {
    this.http.get(`${this.base}/${bulletinId}/pdf`, { responseType: 'blob' }).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = nomFichier;
        lien.click();
        window.URL.revokeObjectURL(url);
      },
      error: (err) => Swal.fire({
        icon: 'error',
        title: 'Téléchargement impossible',
        text: err?.message || "Impossible de télécharger le bulletin (le PDF n'a peut-être pas encore été généré).",
      }),
    });
  }
}
