import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface EchecTacheDto { jour: string; nombre: number; repriseReussie: boolean; erreur: string | null }
export interface TacheDto {
  code: string;
  groupe: string;
  libelle: string;
  description: string;
  quand: string;
  lien: string;
  active: boolean;
  arreteeLe: string | null;
  arreteePar: string | null;
  /** Vide : pas encore passée. */
  derniereLe: string | null;
  reussie: boolean | null;
  erreur: string | null;
  echecs: EchecTacheDto[];
}

/** Ce que l'application fait seule dans l'école. */
@Injectable({ providedIn: 'root' })
export class TachesService {
  private readonly http = inject(HttpClient);
  private readonly api = `${environment.apiUrl}/automatismes`;

  lister(): Observable<TacheDto[]> {
    return this.http.get<TacheDto[]>(this.api);
  }

  regler(code: string, active: boolean): Observable<void> {
    return this.http.put<void>(`${this.api}/${code}`, { active });
  }
}
