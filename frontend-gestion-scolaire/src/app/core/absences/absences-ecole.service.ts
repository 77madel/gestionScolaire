import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { TypeMotifAbsence } from '../models/api/enums';
import { AbsencesATraiterDto, AppelSaisiDto, AppelsDto, JourNonTravailleDto, JourneeDto, ReglageAbsenceDto, ResultatAppelDto } from './absences.model';

/** Appels, suivi des absences et jours sans cours d'une école. */
@Injectable({ providedIn: 'root' })
export class AbsencesEcoleService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  appels(du: string, jours: number, classeId = ''): Observable<AppelsDto> {
    return this.http.get<AppelsDto>(`${this.api}/appels`, { params: { du, jours, ...(classeId ? { classeId } : {}) } });
  }

  enregistrer(appel: AppelSaisiDto): Observable<ResultatAppelDto> {
    return this.http.put<ResultatAppelDto>(`${this.api}/appels`, appel);
  }

  feuilles(classeId: string, du: string): Observable<Blob> {
    return this.http.get(`${this.api}/appels/feuille.pdf`, { params: { classeId, du }, responseType: 'blob' });
  }

  journee(date: string): Observable<JourneeDto> {
    return this.http.get<JourneeDto>(`${this.api}/suivi-absences/journee`, { params: { date } });
  }

  aTraiter(): Observable<AbsencesATraiterDto> {
    return this.http.get<AbsencesATraiterDto>(`${this.api}/suivi-absences/a-traiter`);
  }

  deciderJustificatif(absenceId: string, accepte: boolean, motif: string | null = null): Observable<void> {
    return this.http.post<void>(`${this.api}/suivi-absences/justificatifs/${absenceId}`, { accepte, motif });
  }

  deciderMessages(ids: string[], envoyer: boolean): Observable<void> {
    return this.http.post<void>(`${this.api}/suivi-absences/messages`, { ids, envoyer });
  }

  reglage(): Observable<ReglageAbsenceDto> {
    return this.http.get<ReglageAbsenceDto>(`${this.api}/reglage-absences`);
  }

  regler(reglage: ReglageAbsenceDto): Observable<ReglageAbsenceDto> {
    return this.http.put<ReglageAbsenceDto>(`${this.api}/reglage-absences`, reglage);
  }

  // --- Jours sans cours ---

  jours(anneeId: string): Observable<JourNonTravailleDto[]> {
    return this.http.get<JourNonTravailleDto[]>(`${this.api}/jours-non-travailles`, { params: { anneeId } });
  }

  enregistrerJour(anneeId: string, jour: JourNonTravailleDto): Observable<JourNonTravailleDto[]> {
    return jour.id ? this.http.put<JourNonTravailleDto[]>(`${this.api}/jours-non-travailles/${jour.id}`, jour) : this.http.post<JourNonTravailleDto[]>(`${this.api}/jours-non-travailles`, jour, { params: { anneeId } });
  }

  ajouterLesFetes(anneeId: string): Observable<JourNonTravailleDto[]> {
    return this.http.post<JourNonTravailleDto[]>(`${this.api}/jours-non-travailles/fetes`, null, { params: { anneeId } });
  }

  supprimerJour(id: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/jours-non-travailles/${id}`);
  }

  // --- Famille ---

  justifier(absenceId: string, eleveId: string, typeMotif: TypeMotifAbsence, motif: string, fichier: File | null): Observable<void> {
    const envoi = new FormData();
    envoi.append('eleveId', eleveId);
    envoi.append('typeMotif', typeMotif);
    if (motif.trim()) envoi.append('motif', motif.trim());
    if (fichier) envoi.append('fichier', fichier);
    return this.http.post<void>(`${this.api}/espace-eleve/absences/${absenceId}/justificatif`, envoi);
  }
}
