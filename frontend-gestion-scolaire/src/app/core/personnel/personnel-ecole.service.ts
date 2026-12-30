import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AbsencePersonnelDto, AbsencePersonnelSaisieDto, ContratEcoleSaisiDto, DetailHeuresDto, DossierPersonnelDto, EcheancePersonnelDto, HeureEcoleSaisieDto, MoisEnseignantDto, PiecePersonnelSaisieDto, StatutHeureEcole,
} from './personnel-ecole.model';

/** Contrats, heures et absences des enseignants d'une école. Un enseignant vide désigne celui qui est connecté. */
@Injectable({ providedIn: 'root' })
export class PersonnelEcoleService {
  private readonly http = inject(HttpClient);
  private readonly api = `${environment.apiUrl}/personnel`;
  private readonly moi = `${environment.apiUrl}/mon-dossier`;

  // --- Contrats et pièces ---

  dossier(enseignantId = ''): Observable<DossierPersonnelDto> {
    return this.http.get<DossierPersonnelDto>(enseignantId ? `${this.api}/dossiers/${enseignantId}` : this.moi);
  }

  papier(id: string, lesMiens: boolean): Observable<Blob> {
    return this.http.get(`${lesMiens ? this.moi : this.api + '/dossiers'}/papiers/${id}`, { responseType: 'blob' });
  }

  echeances(): Observable<EcheancePersonnelDto[]> {
    return this.http.get<EcheancePersonnelDto[]>(`${this.api}/dossiers/echeances`);
  }

  /** Rend l'identifiant du contrat, vide après une modification. */
  enregistrerContrat(enseignantId: string, id: string, c: ContratEcoleSaisiDto): Observable<string> {
    return id ? this.http.put<string>(`${this.api}/dossiers/contrats/${id}`, c) : this.http.post<string>(`${this.api}/dossiers/${enseignantId}/contrats`, c);
  }

  enregistrerPiece(enseignantId: string, id: string, p: PiecePersonnelSaisieDto): Observable<string> {
    return id ? this.http.put<string>(`${this.api}/dossiers/pieces/${id}`, p) : this.http.post<string>(`${this.api}/dossiers/${enseignantId}/pieces`, p);
  }

  joindre(quoi: 'contrats' | 'pieces', id: string, fichier: File): Observable<void> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    return this.http.post<void>(`${this.api}/dossiers/${quoi}/${id}/fichier`, corps);
  }

  supprimerPapier(quoi: 'contrats' | 'pieces', id: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/dossiers/${quoi}/${id}`);
  }

  // --- Heures ---

  heures(mois: string): Observable<MoisEnseignantDto[]> {
    return this.http.get<MoisEnseignantDto[]>(`${this.api}/heures`, { params: { mois } });
  }

  detail(enseignantId: string, mois: string): Observable<DetailHeuresDto> {
    return this.http.get<DetailHeuresDto>(enseignantId ? `${this.api}/heures/${enseignantId}` : `${this.moi}/heures`, { params: { mois } });
  }

  relever(mois: string): Observable<MoisEnseignantDto[]> {
    return this.http.post<MoisEnseignantDto[]>(`${this.api}/heures/relever`, null, { params: { mois } });
  }

  valider(mois: string, enseignants: string[]): Observable<MoisEnseignantDto[]> {
    return this.http.post<MoisEnseignantDto[]>(`${this.api}/heures/valider`, { mois, enseignants });
  }

  ajouterHeure(h: HeureEcoleSaisieDto): Observable<void> {
    return this.http.post<void>(`${this.api}/heures`, h);
  }

  deciderHeure(id: string, statut: StatutHeureEcole, duree: number | null, motif: string | null): Observable<void> {
    return this.http.put<void>(`${this.api}/heures/${id}`, { statut, duree, motif });
  }

  contester(id: string, motif: string): Observable<void> {
    return this.http.post<void>(`${this.moi}/heures/${id}/contester`, { motif });
  }

  etat(format: 'pdf' | 'excel', mois: string, vacataires: boolean): Observable<Blob> {
    return this.http.get(`${this.api}/heures/etat/${format}`, { params: { mois, vacataires }, responseType: 'blob' });
  }

  // --- Absences ---

  absences(du: string, au: string): Observable<AbsencePersonnelDto[]> {
    return this.http.get<AbsencePersonnelDto[]>(`${this.api}/absences`, { params: { du, au } });
  }

  mesAbsences(): Observable<AbsencePersonnelDto[]> {
    return this.http.get<AbsencePersonnelDto[]>(`${this.moi}/absences`);
  }

  /** Sans enseignant, l'enseignant connecté déclare la sienne. */
  noterAbsence(a: AbsencePersonnelSaisieDto): Observable<void> {
    return this.http.post<void>(`${a.enseignantId ? this.api : this.moi}/absences`, a);
  }

  repondre(id: string, accepter: boolean, reponse: string | null = null): Observable<void> {
    return this.http.put<void>(`${this.api}/absences/${id}`, { accepter, reponse });
  }

  retirerAbsence(id: string, laMienne: boolean): Observable<void> {
    return this.http.delete<void>(`${laMienne ? this.moi : this.api}/absences/${id}`);
  }
}
