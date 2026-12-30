import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { executer } from '../formulaire/confirmation';
import { montrerDocument, telecharger } from '../formulaire/fichiers';
import {
  CandidatSaisieDto, CandidatsDto, ChoixSessionDto, CopieExamenDto, CopiesDto, EpreuveSaisieDto, ExamenFamilleDto, MesExamensDto, ModeleExamenDto, ProgrammeDto, ResultatExamen, ResultatsBlancDto, SessionExamenDto, SessionSaisieDto,
  SurveillantDto, TypeSessionExamen,
} from './examens-ecole.model';

/** Examens d'une école : dossiers des candidats, épreuves, salles, copies et résultats. */
@Injectable({ providedIn: 'root' })
export class ExamensEcoleService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/examens`;
  private readonly miens = `${environment.apiUrl}/mes-examens`;

  lister(anneeScolaireId: string): Observable<SessionExamenDto[]> {
    return this.http.get<SessionExamenDto[]>(this.base, { params: { anneeScolaireId } });
  }

  choix(anneeScolaireId: string): Observable<ChoixSessionDto> {
    return this.http.get<ChoixSessionDto>(`${this.base}/choix`, { params: { anneeScolaireId } });
  }

  enregistrer(id: string | null, dto: SessionSaisieDto): Observable<SessionExamenDto> {
    return id ? this.http.put<SessionExamenDto>(`${this.base}/${id}`, dto) : this.http.post<SessionExamenDto>(this.base, dto);
  }

  supprimer(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  // --- Candidats ---

  candidats(id: string): Observable<CandidatsDto> {
    return this.http.get<CandidatsDto>(`${this.base}/${id}/candidats`);
  }

  actualiser(id: string): Observable<{ ajoutes: number; retires: number }> {
    return this.http.post<{ ajoutes: number; retires: number }>(`${this.base}/${id}/candidats/actualiser`, null);
  }

  modifierCandidat(id: string, candidat: string, dto: CandidatSaisieDto): Observable<void> {
    return this.http.put<void>(`${this.base}/${id}/candidats/${candidat}`, dto);
  }

  verifierIdentite(id: string, candidats: string[]): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/candidats/identites`, { candidats });
  }

  transmettre(id: string, candidats: string[], le: string, malgreTout: boolean): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/candidats/transmettre`, { candidats, le, malgreTout });
  }

  annulerTransmission(id: string, candidats: string[]): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/candidats/annuler-transmission`, { candidats });
  }

  saisirResultats(id: string, resultats: { candidatId: string; resultat: ResultatExamen | null; mention: string | null }[]): Observable<void> {
    return this.http.put<void>(`${this.base}/${id}/resultats`, { resultats });
  }

  modele(type: TypeSessionExamen): Observable<ModeleExamenDto> {
    return this.http.get<ModeleExamenDto>(`${this.base}/modeles/${type}`);
  }

  ecrireModele(type: TypeSessionExamen, dto: ModeleExamenDto): Observable<ModeleExamenDto> {
    return this.http.put<ModeleExamenDto>(`${this.base}/modeles/${type}`, dto);
  }

  // --- Épreuves, salles, surveillants ---

  programme(id: string): Observable<ProgrammeDto> {
    return this.http.get<ProgrammeDto>(`${this.base}/${id}/programme`);
  }

  enregistrerEpreuve(id: string, epreuve: string | null, dto: EpreuveSaisieDto): Observable<ProgrammeDto> {
    return epreuve ? this.http.put<ProgrammeDto>(`${this.base}/${id}/epreuves/${epreuve}`, dto) : this.http.post<ProgrammeDto>(`${this.base}/${id}/epreuves`, dto);
  }

  supprimerEpreuve(id: string, epreuve: string): Observable<ProgrammeDto> {
    return this.http.delete<ProgrammeDto>(`${this.base}/${id}/epreuves/${epreuve}`);
  }

  proposerEpreuves(id: string, premierJour: string, plages: { debut: string; fin: string }[]): Observable<ProgrammeDto> {
    return this.http.post<ProgrammeDto>(`${this.base}/${id}/epreuves/proposer`, { premierJour, plages });
  }

  placer(id: string, salles: string[], melanger: boolean): Observable<ProgrammeDto> {
    return this.http.post<ProgrammeDto>(`${this.base}/${id}/salles`, { salles, melanger });
  }

  proposerSurveillants(id: string, parSalle: number): Observable<ProgrammeDto> {
    return this.http.post<ProgrammeDto>(`${this.base}/${id}/surveillants/proposer`, { parSalle });
  }

  choisirSurveillants(id: string, epreuve: string, surveillants: SurveillantDto[]): Observable<ProgrammeDto> {
    return this.http.put<ProgrammeDto>(`${this.base}/${id}/epreuves/${epreuve}/surveillants`, { surveillants });
  }

  annoncer(id: string): Observable<ProgrammeDto> {
    return this.http.post<ProgrammeDto>(`${this.base}/${id}/annoncer`, null);
  }

  // --- Copies et résultats ---

  resultats(id: string): Observable<ResultatsBlancDto> {
    return this.http.get<ResultatsBlancDto>(`${this.base}/${id}/resultats`);
  }

  leverAnonymat(id: string, malgreTout: boolean): Observable<ResultatsBlancDto> {
    return this.http.post<ResultatsBlancDto>(`${this.base}/${id}/lever-anonymat`, null, { params: { malgreTout } });
  }

  /** enseignant : ses propres copies ; sinon celles que l'école saisit à sa place. */
  copies(epreuve: string, enseignant: boolean): Observable<CopiesDto> {
    return this.http.get<CopiesDto>(this.adresseCopies(epreuve, enseignant));
  }

  noter(epreuve: string, enseignant: boolean, copies: CopieExamenDto[]): Observable<CopiesDto> {
    return this.http.put<CopiesDto>(this.adresseCopies(epreuve, enseignant), { copies });
  }

  rendre(epreuve: string): Observable<void> {
    return this.http.post<void>(`${this.miens}/copies/${epreuve}/rendre`, null);
  }

  mesExamens(): Observable<MesExamensDto> {
    return this.http.get<MesExamensDto>(this.miens);
  }

  private adresseCopies(epreuve: string, enseignant: boolean): string {
    return enseignant ? `${this.miens}/copies/${epreuve}` : `${this.base}/epreuves/${epreuve}/copies`;
  }

  pourLaFamille(eleveId: string): Observable<ExamenFamilleDto[]> {
    return this.http.get<ExamenFamilleDto[]>(`${environment.apiUrl}/espace-eleve/examens/${eleveId}`);
  }

  // --- Papiers ---

  /** chemin : après /examens. Un PDF se montre, un classeur se télécharge. */
  document(chemin: string, nom: string): void {
    executer(this.http.get(`${this.base}/${chemin}`, { responseType: 'blob' }), (b) => (chemin.endsWith('excel') ? telecharger(b, `${nom}.xlsx`) : montrerDocument(b, `${nom}.pdf`)));
  }
}
