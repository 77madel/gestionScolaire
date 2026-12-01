import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CoursDetailDto, CoursListeDto, SupportDto } from '../models/api/cours.model';
import { Page } from '../models/api/page.model';
import Swal from 'sweetalert2';

/** Espace élève "Mes cours" - cf. CoursController côté backend. */
@Injectable({ providedIn: 'root' })
export class CoursService {
  private readonly base = `${environment.apiUrl}/espace-eleve/cours`;

  constructor(private http: HttpClient) {}

  findMesCours(options?: { q?: string; page?: number; size?: number; sort?: string }): Observable<Page<CoursListeDto>> {
    let params = new HttpParams().set('page', options?.page ?? 0).set('size', options?.size ?? 30);
    if (options?.q) params = params.set('q', options.q);
    if (options?.sort) params = params.set('sort', options.sort);
    return this.http.get<Page<CoursListeDto>>(this.base, { params });
  }

  findDetail(id: string): Observable<CoursDetailDto> {
    return this.http.get<CoursDetailDto>(`${this.base}/${id}`);
  }

  /** LIEN -> ouverture directe de l'URL externe ; sinon téléchargement authentifié via blob (force l'enregistrement sur disque). */
  ouvrirSupport(support: SupportDto): void {
    if (support.urlExterne) {
      window.open(support.urlExterne, '_blank', 'noopener');
      return;
    }
    this.http.get(`${environment.apiUrl}/supports/${support.id}/fichier`, { responseType: 'blob' }).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = support.nomFichierOriginal ?? support.titre;
        lien.click();
        window.URL.revokeObjectURL(url);
      },
      error: (err) => Swal.fire({
        icon: 'error',
        title: 'Ouverture impossible',
        text: err?.message || "Impossible d'ouvrir ce document.",
      }),
    });
  }

  /**
   * Prévisualisation dans un nouvel onglet (sans forcer le téléchargement) : le navigateur affiche
   * nativement les PDF ; pour les autres types (Word, etc.) sans lecteur intégré, il se rabat sur
   * son propre comportement (ouverture ou téléchargement selon le navigateur). La fenêtre est
   * ouverte de façon synchrone (avant l'appel réseau) pour ne pas être bloquée comme pop-up.
   */
  voirSupport(support: SupportDto): void {
    if (support.urlExterne) {
      window.open(support.urlExterne, '_blank', 'noopener');
      return;
    }
    const fenetre = window.open('', '_blank');
    this.http.get(`${environment.apiUrl}/supports/${support.id}/fichier`, { responseType: 'blob' }).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        if (fenetre && !fenetre.closed) {
          fenetre.location.href = url;
        } else {
          window.open(url, '_blank', 'noopener');
        }
      },
      error: (err) => {
        fenetre?.close();
        Swal.fire({
          icon: 'error',
          title: 'Ouverture impossible',
          text: err?.message || "Impossible d'ouvrir ce document.",
        });
      },
    });
  }
}
