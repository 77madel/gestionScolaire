import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { telecharger } from '../telechargement';
import {
  ChoixMemoireDto, Diffusion, EntrepriseDto, EntrepriseSaisie, MemoireDetailDto, MemoireDto, MonMemoireDto, PartieConvention, ReglageStageDto, SoutenanceSaisie,
  StageDto, StageSaisie, StagesDto, ThemeSaisie, VersionDto,
} from './stages.model';

/** API des stages, des mémoires et des soutenances. */
@Injectable({ providedIn: 'root' })
export class StagesService {
  private readonly stages = `${environment.apiUrl}/universite/stages`;
  private readonly memoires = `${environment.apiUrl}/universite/memoires`;
  private readonly mien = `${environment.apiUrl}/universite/mon-memoire`;

  constructor(private http: HttpClient) {}

  // --- Stages ---

  lister(anneeId: string): Observable<StagesDto> {
    return this.http.get<StagesDto>(this.stages, { params: { anneeId } });
  }

  enregistrer(id: string | null, saisie: StageSaisie): Observable<StageDto> {
    return id ? this.http.put<StageDto>(`${this.stages}/${id}`, saisie) : this.http.post<StageDto>(this.stages, saisie);
  }

  signer(id: string, partie: PartieConvention, date: string | null): Observable<StageDto> {
    return this.http.post<StageDto>(`${this.stages}/${id}/signature`, { partie, date });
  }

  annuler(id: string, motif: string): Observable<StageDto> {
    return this.http.post<StageDto>(`${this.stages}/${id}/annuler`, { motif });
  }

  joindre(id: string, fichier: File): Observable<StageDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    return this.http.post<StageDto>(`${this.stages}/${id}/fichier`, corps);
  }

  convention(s: StageDto, signee: boolean, mienne: boolean): void {
    telecharger(this.http.get(`${mienne ? this.mien + '/stages' : this.stages}/${s.id}/${signee ? 'fichier' : 'convention'}`, { responseType: 'blob' }),
      signee ? (s.nomFichier ?? 'convention') : `convention-${s.numero}.pdf`);
  }

  enregistrerEntreprise(id: string | null, saisie: EntrepriseSaisie): Observable<EntrepriseDto> {
    const url = `${this.stages}/entreprises`;
    return id ? this.http.put<EntrepriseDto>(`${url}/${id}`, saisie) : this.http.post<EntrepriseDto>(url, saisie);
  }

  archiverEntreprise(id: string, archivee: boolean): Observable<EntrepriseDto> {
    return this.http.post<EntrepriseDto>(`${this.stages}/entreprises/${id}/archivage`, {}, { params: { archivee } });
  }

  reglage(): Observable<ReglageStageDto> {
    return this.http.get<ReglageStageDto>(`${this.stages}/reglage`);
  }

  regler(reglage: ReglageStageDto): Observable<ReglageStageDto> {
    return this.http.put<ReglageStageDto>(`${this.stages}/reglage`, reglage);
  }

  // --- Mémoires ---

  /** Sans année : les mémoires de l'enseignant connecté. */
  listerMemoires(anneeId?: string): Observable<MemoireDto[]> {
    return this.http.get<MemoireDto[]>(this.memoires, { params: anneeId ? { anneeId } : {} });
  }

  memoire(id: string): Observable<MemoireDetailDto> {
    return this.http.get<MemoireDetailDto>(`${this.memoires}/${id}`);
  }

  choix(id: string): Observable<ChoixMemoireDto> {
    return this.http.get<ChoixMemoireDto>(`${this.memoires}/${id}/choix`);
  }

  valider(id: string, ecId: string, directeurId: string, confirme: boolean): Observable<MemoireDetailDto> {
    return this.agir(id, 'decision', { accepte: true, ecId, directeurId, confirme });
  }

  refuser(id: string, motif: string): Observable<MemoireDetailDto> {
    return this.agir(id, 'decision', { accepte: false, motif });
  }

  noterRendezVous(id: string, jour: string, compteRendu: string, prochain: string | null): Observable<MemoireDetailDto> {
    return this.agir(id, 'rendez-vous', { jour, compteRendu, prochain: prochain || null });
  }

  donnerAvis(id: string, favorable: boolean, commentaire: string): Observable<MemoireDetailDto> {
    return this.agir(id, 'avis', { favorable, commentaire });
  }

  autoriser(id: string, derogation: string | null): Observable<MemoireDetailDto> {
    return this.agir(id, 'autorisation', { derogation });
  }

  retirerAutorisation(id: string, motif: string): Observable<MemoireDetailDto> {
    return this.agir(id, 'autorisation/retrait', { motif });
  }

  planifier(id: string, saisie: SoutenanceSaisie): Observable<MemoireDetailDto> {
    return this.http.put<MemoireDetailDto>(`${this.memoires}/${id}/soutenance`, saisie);
  }

  noter(id: string, note: number, observations: string): Observable<MemoireDetailDto> {
    return this.agir(id, 'note', { note, observations });
  }

  transmettre(id: string): Observable<MemoireDetailDto> {
    return this.agir(id, 'transmission', {});
  }

  procesVerbal(m: MemoireDto): void {
    telecharger(this.http.get(`${this.memoires}/${m.id}/pv`, { responseType: 'blob' }), `pv-soutenance-${m.soutenance?.numero}.pdf`);
  }

  version(memoireId: string | null, v: VersionDto): void {
    telecharger(this.http.get(memoireId ? `${this.memoires}/${memoireId}/versions/${v.id}` : `${this.mien}/versions/${v.id}`, { responseType: 'blob' }), v.nomFichier);
  }

  private agir(id: string, action: string, corps: object): Observable<MemoireDetailDto> {
    return this.http.post<MemoireDetailDto>(`${this.memoires}/${id}/${action}`, corps);
  }

  // --- Étudiant ---

  monMemoire(): Observable<MonMemoireDto> {
    return this.http.get<MonMemoireDto>(this.mien);
  }

  proposer(saisie: ThemeSaisie): Observable<MonMemoireDto> {
    return this.http.put<MonMemoireDto>(`${this.mien}/theme`, saisie);
  }

  deposer(fichier: File, commentaire: string): Observable<MonMemoireDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    corps.append('commentaire', commentaire);
    return this.http.post<MonMemoireDto>(`${this.mien}/versions`, corps);
  }

  accorder(diffusion: Diffusion): Observable<MonMemoireDto> {
    return this.http.post<MonMemoireDto>(`${this.mien}/accord`, { diffusion });
  }
}
