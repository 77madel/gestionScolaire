import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { executer } from '../formulaire/confirmation';
import { montrerDocument } from '../formulaire/fichiers';
import {
  AbsenceEnseignantSaisieDto, ControleDto, CoursDto, CoursSaisieDto, CoursTouchesDto, DeplacementDto, DisponibiliteDto, GrilleDto, ModificationDto, ResultatGenerationDto, VersionEdtDto,
} from './edt.model';

/** Emploi du temps d'une école : versions, horaires, disponibilités et changements d'un jour. */
@Injectable({ providedIn: 'root' })
export class EdtService {
  private readonly http = inject(HttpClient);
  private readonly versionsUrl = `${environment.apiUrl}/emplois-du-temps`;
  private readonly horairesUrl = `${environment.apiUrl}/grilles-horaires`;
  private readonly changementsUrl = `${environment.apiUrl}/remplacements`;

  versions(anneeScolaireId: string): Observable<VersionEdtDto[]> {
    return this.http.get<VersionEdtDto[]>(this.versionsUrl, { params: { anneeScolaireId } });
  }

  preparer(anneeScolaireId: string, origineId?: string): Observable<VersionEdtDto> {
    return this.http.post<VersionEdtDto>(`${this.versionsUrl}/projet`, null, { params: origineId ? { anneeScolaireId, origineId } : { anneeScolaireId } });
  }

  supprimer(id: string): Observable<void> {
    return this.http.delete<void>(`${this.versionsUrl}/${id}`);
  }

  cours(id: string): Observable<CoursDto[]> {
    return this.http.get<CoursDto[]>(`${this.versionsUrl}/${id}/cours`);
  }

  controler(id: string): Observable<ControleDto> {
    return this.http.get<ControleDto>(`${this.versionsUrl}/${id}/controle`);
  }

  generer(id: string, classeIds: string[], recommencer: boolean): Observable<ResultatGenerationDto> {
    return this.http.post<ResultatGenerationDto>(`${this.versionsUrl}/${id}/generer`, { classeIds, recommencer });
  }

  publier(id: string, dateEffet: string, accepterManques: boolean): Observable<VersionEdtDto> {
    return this.http.post<VersionEdtDto>(`${this.versionsUrl}/${id}/publier`, { dateEffet, accepterManques });
  }

  /** coursId : le cours à remplacer ; sans lui, un nouveau cours. */
  placer(id: string, saisie: CoursSaisieDto, coursId?: string): Observable<CoursDto[]> {
    return coursId ? this.http.put<CoursDto[]>(`${this.versionsUrl}/${id}/cours/${coursId}`, saisie) : this.http.post<CoursDto[]>(`${this.versionsUrl}/${id}/cours`, saisie);
  }

  retirer(id: string, coursId: string): Observable<void> {
    return this.http.delete<void>(`${this.versionsUrl}/${id}/cours/${coursId}`);
  }

  montrerPdf(vue: 'classe' | 'enseignant' | 'salle', id: string, anneeScolaireId: string, nom: string): void {
    executer(this.http.get(`${environment.apiUrl}/export/edt/${vue}/${id}/pdf`, { params: { anneeScolaireId }, responseType: 'blob' }), (b) => montrerDocument(b, `emploi-du-temps-${nom}.pdf`));
  }

  horaires(): Observable<GrilleDto[]> {
    return this.http.get<GrilleDto[]>(this.horairesUrl);
  }

  regler(grille: GrilleDto): Observable<GrilleDto[]> {
    return this.http.put<GrilleDto[]>(this.horairesUrl, grille);
  }

  retirerHoraires(id: string): Observable<void> {
    return this.http.delete<void>(`${this.horairesUrl}/${id}`);
  }

  disponibilites(enseignantId: string, anneeScolaireId: string): Observable<DisponibiliteDto[]> {
    return this.http.get<DisponibiliteDto[]>(`${environment.apiUrl}/disponibilites/${enseignantId}`, { params: { anneeScolaireId } });
  }

  reglerDisponibilites(enseignantId: string, anneeScolaireId: string, plages: DisponibiliteDto[]): Observable<DisponibiliteDto[]> {
    return this.http.put<DisponibiliteDto[]>(`${environment.apiUrl}/disponibilites/${enseignantId}`, plages, { params: { anneeScolaireId } });
  }

  // --- Changements d'un jour ---

  changements(debut: string, fin: string): Observable<ModificationDto[]> {
    return this.http.get<ModificationDto[]>(this.changementsUrl, { params: { debut, fin } });
  }

  coursTouches(enseignantId: string, debut: string, fin: string): Observable<CoursTouchesDto[]> {
    return this.http.get<CoursTouchesDto[]>(`${this.changementsUrl}/cours`, { params: { enseignantId, debut, fin } });
  }

  noterAbsence(saisie: AbsenceEnseignantSaisieDto): Observable<ModificationDto[]> {
    return this.http.post<ModificationDto[]>(this.changementsUrl, saisie);
  }

  deplacer(saisie: DeplacementDto): Observable<ModificationDto[]> {
    return this.http.post<ModificationDto[]>(`${this.changementsUrl}/deplacement`, saisie);
  }

  annulerChangement(id: string): Observable<void> {
    return this.http.delete<void>(`${this.changementsUrl}/${id}`);
  }

  /** Ce que voient une classe ou un enseignant dans leur propre espace. */
  changementsDe(qui: 'classe' | 'enseignant', id: string, debut: string, fin: string): Observable<ModificationDto[]> {
    return this.http.get<ModificationDto[]>(`${environment.apiUrl}/creneaux-edt/${qui}/${id}/changements`, { params: { debut, fin } });
  }
}
