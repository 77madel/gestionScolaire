import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { telecharger } from '../telechargement';
import { EquivalenceDto, EquivalenceSaisie, EquivalencesDto, SyllabusDto, SyllabusSaisie } from './programmes.model';

/** API des programmes détaillés et des UE reconnues. */
@Injectable({ providedIn: 'root' })
export class ProgrammesService {
  private readonly base = `${environment.apiUrl}/universite`;

  constructor(private http: HttpClient) {}

  programme(ecId: string): Observable<SyllabusDto> {
    return this.http.get<SyllabusDto>(`${this.base}/syllabus/${ecId}`);
  }

  enregistrer(ecId: string, saisie: SyllabusSaisie): Observable<SyllabusDto> {
    return this.http.put<SyllabusDto>(`${this.base}/syllabus/${ecId}`, saisie);
  }

  imprimer(s: SyllabusDto): void {
    telecharger(this.http.get(`${this.base}/syllabus/${s.ecId}/pdf`, { responseType: 'blob' }), `programme-${s.code}.pdf`);
  }

  livret(maquetteId: string, code: string): void {
    telecharger(this.http.get(`${this.base}/maquettes/${maquetteId}/syllabus`, { responseType: 'blob' }), `programmes-${code}.pdf`);
  }

  equivalences(inscriptionId: string): Observable<EquivalencesDto> {
    return this.http.get<EquivalencesDto>(`${this.base}/inscriptions/${inscriptionId}/equivalences`);
  }

  reconnaitre(saisie: EquivalenceSaisie, fichier: File | null): Observable<EquivalencesDto> {
    const corps = new FormData();
    corps.append('decision', new Blob([JSON.stringify(saisie)], { type: 'application/json' }));
    if (fichier) corps.append('fichier', fichier);
    return this.http.post<EquivalencesDto>(`${this.base}/equivalences`, corps);
  }

  /** Sans ligne, toute la décision est retirée. */
  retirer(inscriptionId: string, e: EquivalenceDto, ligneId?: string): Observable<EquivalencesDto> {
    return this.http.delete<EquivalencesDto>(`${this.base}/equivalences/${inscriptionId}/${e.id}${ligneId ? '/' + ligneId : ''}`);
  }

  telechargerDecision(inscriptionId: string, e: EquivalenceDto): void {
    telecharger(this.http.get(`${this.base}/inscriptions/${inscriptionId}/equivalences/${e.id}/fichier`, { responseType: 'blob' }), e.nomFichier!);
  }
}
