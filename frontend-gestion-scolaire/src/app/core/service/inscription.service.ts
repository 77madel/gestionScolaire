import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  CanalSaisie,
  CompteursDossiersDto,
  DossierInscriptionDto,
  EtapeDossier,
  InscriptionDto,
  OrigineInscription,
  ReglageInscriptionDto,
  ResultatLotDto,
} from '../models/api/inscription.model';
import { CarteEleveDto } from '../models/api/carte-eleve.model';
import { Page } from '../models/api/page.model';
import { TypeInscription } from '../models/api/enums';

@Injectable({ providedIn: 'root' })
export class InscriptionService {
  private readonly base = `${environment.apiUrl}/inscriptions`;

  constructor(private http: HttpClient) {}

  findById(id: string): Observable<InscriptionDto> {
    return this.http.get<InscriptionDto>(`${this.base}/${id}`);
  }

  /** actifsUniquement=true exclut les élèves marqués sortis - à utiliser pour l'appel et les cartes élèves. */
  findByClasse(
    classeId: string,
    options?: { page?: number; size?: number; actifsUniquement?: boolean }
  ): Observable<Page<InscriptionDto>> {
    let params = new HttpParams()
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 50);
    if (options?.actifsUniquement) params = params.set('actifsUniquement', true);
    return this.http.get<Page<InscriptionDto>>(`${this.base}/classe/${classeId}`, { params });
  }

  historiqueEleve(eleveId: string, options?: { page?: number; size?: number }): Observable<Page<InscriptionDto>> {
    const params = new HttpParams()
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 20);
    return this.http.get<Page<InscriptionDto>>(`${this.base}/eleve/${eleveId}/historique`, { params });
  }

  inscrire(
    eleveId: string,
    classeId: string,
    type: TypeInscription,
    provenance: { origine?: OrigineInscription; etablissementOrigine?: string | null; canalSaisie?: CanalSaisie } = {}
  ): Observable<InscriptionDto> {
    return this.http.post<InscriptionDto>(this.base, { eleveId, classeId, type, ...provenance });
  }

  // --- File « Inscriptions à valider » ---

  dossiers(etape: EtapeDossier, classeId = '', page = 0): Observable<Page<DossierInscriptionDto>> {
    return this.http.get<Page<DossierInscriptionDto>>(`${this.base}/dossiers`, { params: classeId ? { etape, classeId, page } : { etape, page } });
  }

  compteurs(): Observable<CompteursDossiersDto> {
    return this.http.get<CompteursDossiersDto>(`${this.base}/dossiers/compteurs`);
  }

  dossier(id: string): Observable<DossierInscriptionDto> {
    return this.http.get<DossierInscriptionDto>(`${this.base}/${id}/dossier`);
  }

  validerLot(ids: string[]): Observable<ResultatLotDto> {
    return this.http.post<ResultatLotDto>(`${this.base}/valider-lot`, { ids });
  }

  accepterProvisoirement(id: string, jusquAu: string, motif: string): Observable<DossierInscriptionDto> {
    return this.http.post<DossierInscriptionDto>(`${this.base}/${id}/provisoire`, null, { params: { jusquAu, motif } });
  }

  demanderCorrection(id: string, motif: string): Observable<DossierInscriptionDto> {
    return this.http.post<DossierInscriptionDto>(`${this.base}/${id}/correction`, null, { params: { motif } });
  }

  soumettre(id: string): Observable<DossierInscriptionDto> {
    return this.http.post<DossierInscriptionDto>(`${this.base}/${id}/soumettre`, null);
  }

  rappelerPieces(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/rappel-pieces`, null);
  }

  reglages(): Observable<ReglageInscriptionDto> {
    return this.http.get<ReglageInscriptionDto>(`${this.base}/reglages`);
  }

  enregistrerReglages(reglages: ReglageInscriptionDto): Observable<ReglageInscriptionDto> {
    return this.http.put<ReglageInscriptionDto>(`${this.base}/reglages`, reglages);
  }

  /** Transfert de classe en cours d'année, tracé dans le journal d'audit - cf. CLS-03. */
  transferer(id: string, classeId: string, utilisateurId: string, motif?: string): Observable<InscriptionDto> {
    let params = new HttpParams().set('classeId', classeId).set('utilisateurId', utilisateurId);
    if (motif) params = params.set('motif', motif);
    return this.http.post<InscriptionDto>(`${this.base}/${id}/transferer`, {}, { params });
  }

  /** Valide le dossier et déclenche la génération automatique de la carte d'élève (PDF inclus). */
  valider(id: string): Observable<CarteEleveDto> {
    return this.http.post<CarteEleveDto>(`${this.base}/${id}/valider`, {});
  }

  /** Marque le dossier comme incomplet (pièces manquantes...) avec motif - cf. INS-06. */
  marquerIncomplet(id: string, motif: string): Observable<InscriptionDto> {
    const params = new HttpParams().set('motif', motif);
    return this.http.post<InscriptionDto>(`${this.base}/${id}/incomplet`, {}, { params });
  }

  /** Rejette le dossier avec motif - cf. INS-06. */
  rejeter(id: string, motif: string): Observable<InscriptionDto> {
    const params = new HttpParams().set('motif', motif);
    return this.http.post<InscriptionDto>(`${this.base}/${id}/rejeter`, {}, { params });
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
