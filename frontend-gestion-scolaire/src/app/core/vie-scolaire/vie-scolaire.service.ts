import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AccueilSignalementDto, BilletDto, ConseilDisciplineDto, CoursCahierDto, FaitDto, FaitSaisiDto, LeconDto, LeconSaisieDto, PretManuelDto, PretManuelSaisiDto, ProgressionDto, ReglageVieScolaireDto, SanctionSaisieDto,
  SignalementDto, StatutFait, StatutSignalement, SuiviCahierDto, TypeBillet, VieScolaireFamilleDto, EntreeLueDto, EntreesDto,
} from './vie-scolaire.model';

/** Cahier de textes, discipline, billets, manuels et signalements d'une école. */
@Injectable({ providedIn: 'root' })
export class VieScolaireService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  // --- Cahier de textes ---

  monCahier(du: string, au: string): Observable<CoursCahierDto[]> {
    return this.http.get<CoursCahierDto[]>(`${this.api}/mon-cahier`, { params: { du, au } });
  }

  ecrire(lecon: LeconSaisieDto): Observable<void> {
    return this.http.put<void>(`${this.api}/mon-cahier`, lecon);
  }

  effacerLecon(id: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/mon-cahier/${id}`);
  }

  lecons(classeId: string, du: string, au: string): Observable<LeconDto[]> {
    return this.http.get<LeconDto[]>(`${this.api}/cahier-de-textes`, { params: { classeId, du, au } });
  }

  suivi(): Observable<SuiviCahierDto[]> {
    return this.http.get<SuiviCahierDto[]>(`${this.api}/cahier-de-textes/suivi`);
  }

  progression(niveauId: string, matiereId: string): Observable<ProgressionDto[]> {
    return this.http.get<ProgressionDto[]>(`${this.api}/cahier-de-textes/progression`, { params: { niveauId, matiereId } });
  }

  reglerProgression(niveauId: string, matiereId: string, periodes: ProgressionDto[]): Observable<void> {
    return this.http.put<void>(`${this.api}/cahier-de-textes/progression`, { niveauId, matiereId, periodes });
  }

  leconsDeLEleve(eleveId: string): Observable<LeconDto[]> {
    return this.http.get<LeconDto[]>(`${this.api}/espace-eleve/cahier-de-textes/${eleveId}`);
  }

  // --- Discipline ---

  faits(du: string, au: string): Observable<FaitDto[]> {
    return this.http.get<FaitDto[]>(`${this.api}/incidents-discipline`, { params: { du, au } });
  }

  faitsDeLEleve(eleveId: string): Observable<FaitDto[]> {
    return this.http.get<FaitDto[]>(`${this.api}/incidents-discipline/eleve/${eleveId}`);
  }

  noterFait(fait: FaitSaisiDto): Observable<string> {
    return this.http.post<string>(`${this.api}/incidents-discipline`, fait);
  }

  examiner(id: string, statut: StatutFait, informer: boolean): Observable<void> {
    return this.http.post<void>(`${this.api}/incidents-discipline/${id}/examiner`, { statut, informer });
  }

  supprimerFait(id: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/incidents-discipline/${id}`);
  }

  sanctionner(id: string, sanction: SanctionSaisieDto): Observable<string> {
    return this.http.post<string>(`${this.api}/incidents-discipline/${id}/sanctions`, sanction);
  }

  repondreSanction(id: string, accepter: boolean, informer: boolean): Observable<void> {
    return this.http.post<void>(`${this.api}/incidents-discipline/sanctions/${id}/repondre`, { accepter, informer });
  }

  retirerSanction(id: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/incidents-discipline/sanctions/${id}`);
  }

  conseil(): Observable<ConseilDisciplineDto[]> {
    return this.http.get<ConseilDisciplineDto[]>(`${this.api}/incidents-discipline/conseil`);
  }

  conseilExcel(): Observable<Blob> {
    return this.http.get(`${this.api}/incidents-discipline/conseil/excel`, { responseType: 'blob' });
  }

  // --- Billets et manuels ---

  billets(jour: string): Observable<BilletDto[]> {
    return this.http.get<BilletDto[]>(`${this.api}/billets`, { params: { jour } });
  }

  remettreBillet(eleveId: string, type: TypeBillet, motif: string | null): Observable<string> {
    return this.http.post<string>(`${this.api}/billets`, { eleveId, type, motif });
  }

  billetPdf(id: string): Observable<Blob> {
    return this.http.get(`${this.api}/billets/${id}/pdf`, { responseType: 'blob' });
  }

  manuels(): Observable<PretManuelDto[]> {
    return this.http.get<PretManuelDto[]>(`${this.api}/manuels`);
  }

  elevesPourManuels(classeId: string): Observable<{ id: string; nom: string }[]> {
    return this.http.get<{ id: string; nom: string }[]>(`${this.api}/manuels/classes/${classeId}`);
  }

  preter(pret: PretManuelSaisiDto): Observable<void> {
    return this.http.post<void>(`${this.api}/manuels`, pret);
  }

  rendre(prets: string[], etat: string | null): Observable<void> {
    return this.http.post<void>(`${this.api}/manuels/retours`, { prets, etat });
  }

  effacerPret(id: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/manuels/${id}`);
  }

  // --- Entrées ---

  entrees(jour: string): Observable<EntreesDto> {
    return this.http.get<EntreesDto>(`${this.api}/entrees`, { params: { jour } });
  }

  lireCarte(code: string): Observable<EntreeLueDto> {
    return this.http.post<EntreeLueDto>(`${this.api}/entrees`, { code });
  }

  entrerSansCarte(eleveId: string): Observable<EntreeLueDto> {
    return this.http.post<EntreeLueDto>(`${this.api}/entrees/${eleveId}`, null);
  }

  annulerEntree(eleveId: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/entrees/${eleveId}`);
  }

  // --- Signalements ---

  signalements(): Observable<AccueilSignalementDto> {
    return this.http.get<AccueilSignalementDto>(`${this.api}/signalements`);
  }

  signaler(contenu: string, avecMonNom: boolean): Observable<void> {
    return this.http.post<void>(`${this.api}/signalements`, { contenu, avecMonNom });
  }

  signalementsRecus(): Observable<SignalementDto[]> {
    return this.http.get<SignalementDto[]>(`${this.api}/signalements/recus`);
  }

  suivreSignalement(id: string, statut: StatutSignalement, suivi: string | null): Observable<void> {
    return this.http.put<void>(`${this.api}/signalements/${id}`, { statut, suivi });
  }

  // --- Réglages et familles ---

  reglage(): Observable<ReglageVieScolaireDto> {
    return this.http.get<ReglageVieScolaireDto>(`${this.api}/reglage-vie-scolaire`);
  }

  regler(reglage: ReglageVieScolaireDto): Observable<ReglageVieScolaireDto> {
    return this.http.put<ReglageVieScolaireDto>(`${this.api}/reglage-vie-scolaire`, reglage);
  }

  pourLaFamille(eleveId: string): Observable<VieScolaireFamilleDto> {
    return this.http.get<VieScolaireFamilleDto>(`${this.api}/espace-eleve/vie-scolaire/${eleveId}`);
  }
}
