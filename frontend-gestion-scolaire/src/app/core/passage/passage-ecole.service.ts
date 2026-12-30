import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Page } from '../models/api/page.model';
import {
  AncienDto, AnnonceRentreeDto, BilanDto, ChoixConseilDto, ClasseDecisionsDto, ClasseOrientationDto, DecisionLigneDto, ReglagePassageDto, RentreeDto, SituationsDto, SuiviSaisieDto, VoeuDto, VoeuxFamilleDto,
} from './passage-ecole.model';

/** Conseil de fin d'année, orientation, rentrée et anciens élèves d'une école. */
@Injectable({ providedIn: 'root' })
export class PassageEcoleService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;
  private readonly decisions = `${this.api}/decisions-fin-annee`;

  classes(anneeScolaireId: string): Observable<ClasseDecisionsDto[]> {
    return this.http.get<ClasseDecisionsDto[]>(`${this.decisions}/classes`, { params: { anneeScolaireId } });
  }

  classe(classeId: string): Observable<DecisionLigneDto[]> {
    return this.http.get<DecisionLigneDto[]>(`${this.decisions}/classes/${classeId}`);
  }

  proposer(classeId: string, anneeScolaireId: string): Observable<BilanDto> {
    return this.http.post<BilanDto>(`${this.decisions}/proposer-masse`, null, { params: { classeId, anneeScolaireId } });
  }

  valider(id: string, choix: ChoixConseilDto): Observable<unknown> {
    return this.http.post<unknown>(`${this.decisions}/${id}/valider`, choix);
  }

  validerLot(decisions: string[], demandeFamille: boolean): Observable<BilanDto> {
    return this.http.post<BilanDto>(`${this.decisions}/valider-lot`, { decisions, type: null, demandeFamille });
  }

  rouvrir(id: string): Observable<void> {
    return this.http.post<void>(`${this.decisions}/${id}/rouvrir`, null);
  }

  reglages(): Observable<ReglagePassageDto> {
    return this.http.get<ReglagePassageDto>(`${this.decisions}/reglages`);
  }

  regler(dto: ReglagePassageDto): Observable<ReglagePassageDto> {
    return this.http.put<ReglagePassageDto>(`${this.decisions}/reglages`, dto);
  }

  // --- Orientation ---

  classesOrientation(anneeScolaireId: string): Observable<{ id: string; nom: string }[]> {
    return this.http.get<{ id: string; nom: string }[]>(`${this.api}/orientation/classes`, { params: { anneeScolaireId } });
  }

  orientation(classeId: string): Observable<ClasseOrientationDto> {
    return this.http.get<ClasseOrientationDto>(`${this.api}/orientation/classes/${classeId}`);
  }

  ecrireVoeux(inscriptionId: string, voeux: VoeuDto[]): Observable<void> {
    return this.http.put<void>(`${this.api}/orientation/inscriptions/${inscriptionId}`, { voeux });
  }

  /** Vide si l'élève n'a pas de filière à choisir. */
  voeuxFamille(eleveId: string): Observable<VoeuxFamilleDto[]> {
    return this.http.get<VoeuxFamilleDto[]>(`${this.api}/espace-eleve/orientation/${eleveId}`);
  }

  ecrireVoeuxFamille(eleveId: string, voeux: VoeuDto[]): Observable<void> {
    return this.http.put<void>(`${this.api}/espace-eleve/orientation/${eleveId}`, { voeux });
  }

  // --- Rentrée ---

  rentree(anneeId: string): Observable<RentreeDto> {
    return this.http.get<RentreeDto>(`${this.api}/annees-scolaires/${anneeId}/rentree`);
  }

  preparerRentree(anneeId: string): Observable<BilanDto> {
    return this.http.post<BilanDto>(`${this.api}/annees-scolaires/${anneeId}/rentree/preparer`, null);
  }

  annoncerRentree(anneeId: string, confirme: boolean): Observable<AnnonceRentreeDto> {
    return this.http.post<AnnonceRentreeDto>(`${this.api}/annees-scolaires/${anneeId}/rentree/annoncer`, null, { params: { confirme } });
  }

  // --- Anciens élèves ---

  anciens(q: string, page: number): Observable<Page<AncienDto>> {
    return this.http.get<Page<AncienDto>>(`${this.api}/anciens-eleves`, { params: { q, page } });
  }

  situations(): Observable<SituationsDto> {
    return this.http.get<SituationsDto>(`${this.api}/anciens-eleves/situations`);
  }

  suivre(eleveId: string, dto: SuiviSaisieDto): Observable<void> {
    return this.http.put<void>(`${this.api}/anciens-eleves/${eleveId}`, dto);
  }

  effacer(eleveId: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/anciens-eleves/${eleveId}`);
  }
}
