import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ChangementClasseDto, CopieDto, EffectifDto, Etendue, Fratries, RepartitionDto, StructureDto } from './classes.model';

/** Vie des classes : effectifs, répartition, changements, affectations groupées et copie d'une année. */
@Injectable({ providedIn: 'root' })
export class VieClassesService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  effectifs(anneeScolaireId: string): Observable<EffectifDto[]> {
    return this.http.get<EffectifDto[]>(`${this.api}/classes/effectifs`, { params: { anneeScolaireId } });
  }

  dedoubler(classeId: string, saisie: { nom: string; effectifMax: number; salleId: string | null }): Observable<{ id: string }> {
    return this.http.post<{ id: string }>(`${this.api}/classes/${classeId}/dedoubler`, saisie);
  }

  changerDeClasse(inscriptionId: string, saisie: { classeId: string; motif: string; depasser: boolean }): Observable<ChangementClasseDto[]> {
    return this.http.post<ChangementClasseDto[]>(`${this.api}/inscriptions/${inscriptionId}/transferer`, saisie);
  }

  changements(eleveId: string): Observable<ChangementClasseDto[]> {
    return this.http.get<ChangementClasseDto[]>(`${this.api}/inscriptions/eleve/${eleveId}/changements-classe`);
  }

  proposer(anneeScolaireId: string, niveauId: string, filiereId: string | null, etendue: Etendue, fratries: Fratries): Observable<RepartitionDto> {
    return this.http.get<RepartitionDto>(`${this.api}/repartition-classes`, { params: { anneeScolaireId, niveauId, ...(filiereId ? { filiereId } : {}), etendue, fratries } });
  }

  repartir(mouvements: { inscriptionId: string; classeId: string }[], depasser: boolean): Observable<{ changements: number }> {
    return this.http.post<{ changements: number }>(`${this.api}/repartition-classes`, { mouvements, depasser });
  }

  confier(enseignantId: string, classeIds: string[]): Observable<{ affectations: number; dejaPrises: string[] }> {
    return this.http.post<{ affectations: number; dejaPrises: string[] }>(`${this.api}/affectations-enseignants/maitre-unique`, { enseignantId, classeIds });
  }

  reunir(affectationIds: string[]): Observable<void> {
    return this.http.post<void>(`${this.api}/affectations-enseignants/reunir`, { affectationIds });
  }

  separer(affectationId: string): Observable<void> {
    return this.http.post<void>(`${this.api}/affectations-enseignants/${affectationId}/separer`, null);
  }

  remplacer(affectationId: string, enseignantId: string): Observable<{ publie: boolean }> {
    return this.http.post<{ publie: boolean }>(`${this.api}/affectations-enseignants/${affectationId}/remplacer`, { enseignantId });
  }

  structure(anneeId: string): Observable<StructureDto> {
    return this.http.get<StructureDto>(`${this.api}/annees-scolaires/${anneeId}/structure`);
  }

  copier(anneeId: string, saisie: CopieDto): Observable<{ copie: StructureDto; avertissements: string[] }> {
    return this.http.post<{ copie: StructureDto; avertissements: string[] }>(`${this.api}/annees-scolaires/${anneeId}/copier-structure`, saisie);
  }
}
