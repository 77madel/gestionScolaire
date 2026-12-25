import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { AuthService, Role } from '@core';
import { environment } from '../../environments/environment';
import { ReglesEvaluationDto } from './evaluations/evaluations.model';
import {
  EcDto,
  FormationDto,
  MaquetteDto,
  MaquetteResumeDto,
  ReglesDto,
  TableauBordUniversiteDto,
  UeDto,
  UniteDto,
} from './universite.model';

/** API de l'espace université. Chaque modification d'une maquette renvoie la maquette recalculée. */
@Injectable({ providedIn: 'root' })
export class UniversiteService {
  private readonly base = `${environment.apiUrl}/universite`;

  constructor(private http: HttpClient, private authService: AuthService) {}

  // Mêmes droits que SecurityConfig côté serveur, pour ne montrer que les boutons utilisables.
  get peutGererStructure(): boolean {
    return this.aUnRole(Role.ADMINISTRATEUR, Role.SECRETARIAT);
  }

  get peutComposer(): boolean {
    return this.aUnRole(Role.ADMINISTRATEUR, Role.RESPONSABLE_PEDAGOGIQUE);
  }

  get peutValider(): boolean {
    return this.aUnRole(Role.ADMINISTRATEUR);
  }

  private aUnRole(...roles: Role[]): boolean {
    const role = this.authService.sessionValue?.role;
    return !!role && roles.includes(role);
  }

  tableauBord(): Observable<TableauBordUniversiteDto> {
    return this.http.get<TableauBordUniversiteDto>(`${this.base}/tableau-de-bord`);
  }

  unites(): Observable<UniteDto[]> {
    return this.http.get<UniteDto[]>(`${this.base}/unites`);
  }

  enregistrerUnite(unite: UniteDto): Observable<UniteDto> {
    return unite.id
      ? this.http.put<UniteDto>(`${this.base}/unites/${unite.id}`, unite)
      : this.http.post<UniteDto>(`${this.base}/unites`, unite);
  }

  archiverUnite(id: string, archiver: boolean): Observable<UniteDto> {
    return this.http.post<UniteDto>(`${this.base}/unites/${id}/${archiver ? 'archiver' : 'reactiver'}`, null);
  }

  supprimerUnite(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/unites/${id}`);
  }

  formations(): Observable<FormationDto[]> {
    return this.http.get<FormationDto[]>(`${this.base}/formations`);
  }

  enregistrerFormation(formation: FormationDto): Observable<FormationDto> {
    return formation.id
      ? this.http.put<FormationDto>(`${this.base}/formations/${formation.id}`, formation)
      : this.http.post<FormationDto>(`${this.base}/formations`, formation);
  }

  archiverFormation(id: string, archiver: boolean): Observable<FormationDto> {
    return this.http.post<FormationDto>(`${this.base}/formations/${id}/${archiver ? 'archiver' : 'reactiver'}`, null);
  }

  supprimerFormation(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/formations/${id}`);
  }

  maquettes(): Observable<MaquetteResumeDto[]> {
    return this.http.get<MaquetteResumeDto[]>(`${this.base}/maquettes`);
  }

  maquette(id: string): Observable<MaquetteDto> {
    return this.http.get<MaquetteDto>(`${this.base}/maquettes/${id}`);
  }

  creerMaquette(formationId: string, promotion: string): Observable<MaquetteDto> {
    return this.http.post<MaquetteDto>(`${this.base}/maquettes`, { formationId, promotion });
  }

  dupliquerMaquette(id: string, promotion: string): Observable<MaquetteDto> {
    return this.http.post<MaquetteDto>(`${this.base}/maquettes/${id}/dupliquer`, { promotion });
  }

  modifierRegles(id: string, regles: ReglesDto): Observable<MaquetteDto> {
    return this.http.put<MaquetteDto>(`${this.base}/maquettes/${id}/regles`, regles);
  }

  /** Règles d'une maquette validée, changées par une décision motivée de la direction. */
  deciderRegles(id: string, motif: string, regles: ReglesEvaluationDto): Observable<MaquetteDto> {
    return this.http.post<MaquetteDto>(`${this.base}/maquettes/${id}/regles`, { motif, regles });
  }

  supprimerMaquette(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/maquettes/${id}`);
  }

  soumettre(id: string): Observable<MaquetteDto> {
    return this.http.post<MaquetteDto>(`${this.base}/maquettes/${id}/soumettre`, null);
  }

  valider(id: string): Observable<MaquetteDto> {
    return this.http.post<MaquetteDto>(`${this.base}/maquettes/${id}/valider`, null);
  }

  retourner(id: string, motif: string): Observable<MaquetteDto> {
    return this.http.post<MaquetteDto>(`${this.base}/maquettes/${id}/retourner`, { motif });
  }

  archiverMaquette(id: string): Observable<MaquetteDto> {
    return this.http.post<MaquetteDto>(`${this.base}/maquettes/${id}/archiver`, null);
  }

  enregistrerUe(maquetteId: string, ue: UeDto): Observable<MaquetteDto> {
    return ue.id
      ? this.http.put<MaquetteDto>(`${this.base}/maquettes/ue/${ue.id}`, ue)
      : this.http.post<MaquetteDto>(`${this.base}/maquettes/${maquetteId}/ue`, ue);
  }

  supprimerUe(ueId: string): Observable<MaquetteDto> {
    return this.http.delete<MaquetteDto>(`${this.base}/maquettes/ue/${ueId}`);
  }

  enregistrerEc(ueId: string, ec: EcDto): Observable<MaquetteDto> {
    return ec.id
      ? this.http.put<MaquetteDto>(`${this.base}/maquettes/ec/${ec.id}`, ec)
      : this.http.post<MaquetteDto>(`${this.base}/maquettes/ue/${ueId}/ec`, ec);
  }

  supprimerEc(ecId: string): Observable<MaquetteDto> {
    return this.http.delete<MaquetteDto>(`${this.base}/maquettes/ec/${ecId}`);
  }
}
