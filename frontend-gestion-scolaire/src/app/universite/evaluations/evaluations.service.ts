import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { telecharger } from '../telechargement';
import {
  CorrectionDto,
  CoursDetailDto,
  CoursNotesDto,
  DoubleCorrectionDto,
  EpreuveSaisie,
  EtatNote,
  FeuilleNotesDto,
  ImportNotesDto,
  MonEpreuveDto,
  NoteCopie,
  NoteSaisie,
  NotesEnregistreesDto,
  ReglageEvaluationDto,
  ReglesEvaluationDto,
  ResultatDto,
  ResultatsSemestreDto,
  SecondeEpreuveDto,
  SecondeFeuilleDto,
} from './evaluations.model';

/** API des règles d'évaluation, des épreuves et des notes. */
@Injectable({ providedIn: 'root' })
export class EvaluationsService {
  private readonly base = `${environment.apiUrl}/universite/evaluations`;

  constructor(private http: HttpClient) {}

  reglage(): Observable<ReglageEvaluationDto> {
    return this.http.get<ReglageEvaluationDto>(`${this.base}/reglage`);
  }

  regler(reglage: ReglageEvaluationDto): Observable<ReglageEvaluationDto> {
    return this.http.put<ReglageEvaluationDto>(`${this.base}/reglage`, reglage);
  }

  /** Ce que ces règles donnent pour l'étudiant de l'exemple. */
  exemple(regles: ReglesEvaluationDto): Observable<ResultatDto> {
    return this.http.post<ResultatDto>(`${this.base}/reglage/exemple`, regles);
  }

  mesCours(): Observable<CoursNotesDto[]> {
    return this.http.get<CoursNotesDto[]>(`${this.base}/mes-cours`);
  }

  avancement(annee: string, formation: string, semestre: number): Observable<CoursNotesDto[]> {
    return this.http.get<CoursNotesDto[]>(`${this.base}/avancement`, { params: { annee, formation, semestre } });
  }

  cours(annee: string, ec: string): Observable<CoursDetailDto> {
    return this.http.get<CoursDetailDto>(`${this.base}/cours/${annee}/${ec}`);
  }

  enregistrerEpreuve(annee: string, ec: string, epreuve: EpreuveSaisie): Observable<CoursDetailDto> {
    return epreuve.id
      ? this.http.put<CoursDetailDto>(`${this.base}/epreuves/${epreuve.id}`, epreuve)
      : this.http.post<CoursDetailDto>(`${this.base}/cours/${annee}/${ec}/epreuves`, epreuve);
  }

  supprimerEpreuve(id: string): Observable<CoursDetailDto> {
    return this.http.delete<CoursDetailDto>(`${this.base}/epreuves/${id}`);
  }

  controler(annee: string, ec: string, action: 'transmettre' | 'verrouiller' | 'renvoyer', session: number, motif?: string): Observable<CoursDetailDto> {
    return this.http.post<CoursDetailDto>(`${this.base}/cours/${annee}/${ec}/${action}`, { session, motif });
  }

  relancer(annee: string, ec: string): Observable<number> {
    return this.http.post<number>(`${this.base}/cours/${annee}/${ec}/relancer`, {});
  }

  feuille(epreuve: string): Observable<FeuilleNotesDto> {
    return this.http.get<FeuilleNotesDto>(`${this.base}/epreuves/${epreuve}/notes`);
  }

  saisir(epreuve: string, notes: NoteSaisie[]): Observable<NotesEnregistreesDto> {
    return this.http.put<NotesEnregistreesDto>(`${this.base}/epreuves/${epreuve}/notes`, { notes });
  }

  telechargerModele(epreuve: string, nom: string): void {
    telecharger(this.http.get(`${this.base}/epreuves/${epreuve}/classeur`, { responseType: 'blob' }), `notes-${nom}.xlsx`);
  }

  importer(epreuve: string, fichier: File, appliquer: boolean): Observable<ImportNotesDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    corps.append('appliquer', String(appliquer));
    return this.http.post<ImportNotesDto>(`${this.base}/epreuves/${epreuve}/import`, corps);
  }

  doubleCorrection(epreuve: string): Observable<DoubleCorrectionDto> {
    return this.http.get<DoubleCorrectionDto>(`${this.base}/epreuves/${epreuve}/double-correction`);
  }

  /** Sans correcteur, la double correction s'arrête. */
  confierSecondeCorrection(epreuve: string, correcteurId: string | null): Observable<DoubleCorrectionDto> {
    return this.http.put<DoubleCorrectionDto>(`${this.base}/epreuves/${epreuve}/double-correction`, { correcteurId });
  }

  harmoniser(epreuve: string, notes: NoteCopie[]): Observable<DoubleCorrectionDto> {
    return this.http.post<DoubleCorrectionDto>(`${this.base}/epreuves/${epreuve}/harmonisation`, { notes });
  }

  mesSecondesCorrections(): Observable<SecondeEpreuveDto[]> {
    return this.http.get<SecondeEpreuveDto[]>(`${this.base}/mes-secondes-corrections`);
  }

  secondeFeuille(epreuve: string): Observable<SecondeFeuilleDto> {
    return this.http.get<SecondeFeuilleDto>(`${this.base}/mes-secondes-corrections/${epreuve}`);
  }

  noterSecondeFeuille(epreuve: string, notes: NoteCopie[]): Observable<SecondeFeuilleDto> {
    return this.http.put<SecondeFeuilleDto>(`${this.base}/mes-secondes-corrections/${epreuve}`, { notes });
  }

  demanderCorrection(epreuve: string, demande: { inscriptionId: string; etat: EtatNote; valeur: number | null; motif: string }): Observable<CorrectionDto> {
    return this.http.post<CorrectionDto>(`${this.base}/epreuves/${epreuve}/corrections`, demande);
  }

  corrections(): Observable<CorrectionDto[]> {
    return this.http.get<CorrectionDto[]>(`${this.base}/corrections`);
  }

  deciderCorrection(id: string, acceptee: boolean, motif: string | null): Observable<CorrectionDto> {
    return this.http.post<CorrectionDto>(`${this.base}/corrections/${id}/decision`, { acceptee, motif });
  }

  resultats(annee: string, formation: string, semestre: number): Observable<ResultatsSemestreDto> {
    return this.http.get<ResultatsSemestreDto>(`${this.base}/resultats`, { params: { annee, formation, semestre } });
  }

  telechargerRattrapage(annee: string, formation: string, semestre: number): void {
    telecharger(this.http.get(`${this.base}/rattrapage`, { params: { annee, formation, semestre }, responseType: 'blob' }), `rattrapage-S${semestre}.xlsx`);
  }

  mesEpreuves(): Observable<MonEpreuveDto[]> {
    return this.http.get<MonEpreuveDto[]>(`${environment.apiUrl}/universite/mes-epreuves`);
  }
}
