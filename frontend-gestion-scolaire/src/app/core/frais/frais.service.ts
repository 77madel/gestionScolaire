import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { executer } from '../formulaire/confirmation';
import { montrerDocument } from '../formulaire/fichiers';
import {
  ADeciderDto, CaisseDetailDto, CaisseDto, EncaissementDto, LigneCompteDto, MaCaisseDto, ModePaiement, RecuDto, ReglageFraisDto, RemiseDto, RemiseSaisieDto, RemisesEleveDto, SituationPaiementDto,
  StatistiqueFinanciereDto, TarifDto, TrancheDto,
} from './frais.model';

/** Frais, reçus, réductions et caisses d'une école. */
@Injectable({ providedIn: 'root' })
export class FraisService {
  private readonly http = inject(HttpClient);
  private readonly paiements = `${environment.apiUrl}/paiements-scolarite`;
  private readonly remises = `${environment.apiUrl}/remises-scolarite`;
  private readonly tarifs = `${environment.apiUrl}/tarifs-scolarite`;
  private readonly caisses = `${environment.apiUrl}/caisses`;

  // --- Un élève ---

  recus(eleveId: string, anneeScolaireId: string): Observable<RecuDto[]> {
    return this.http.get<RecuDto[]>(this.paiements, { params: { eleveId, anneeScolaireId } });
  }

  situation(eleveId: string, anneeScolaireId: string): Observable<SituationPaiementDto> {
    return this.http.get<SituationPaiementDto>(`${this.paiements}/situation`, { params: { eleveId, anneeScolaireId } });
  }

  chercherRecu(numero: string): Observable<RecuDto[]> {
    return this.http.get<RecuDto[]>(`${this.paiements}/recherche`, { params: { numero } });
  }

  encaisser(saisie: EncaissementDto): Observable<RecuDto> {
    return this.http.post<RecuDto>(this.paiements, saisie);
  }

  montrerRecu(recu: { id: string; numeroRecu: string | null }): void {
    this.montrer(`${this.paiements}/${recu.id}/recu/pdf`, `recu-${recu.numeroRecu ?? recu.id}.pdf`);
  }

  convenir(inscriptionId: string, tranches: TrancheDto[]): Observable<SituationPaiementDto> {
    const adresse = `${this.paiements}/echeancier/${inscriptionId}`;
    return tranches.length ? this.http.put<SituationPaiementDto>(adresse, { tranches }) : this.http.delete<SituationPaiementDto>(adresse);
  }

  suspendreRappels(inscriptionId: string, suspendus: boolean): Observable<SituationPaiementDto> {
    return this.http.put<SituationPaiementDto>(`${this.paiements}/rappels/${inscriptionId}`, null, { params: { suspendus } });
  }

  // --- Annuler et rembourser ---

  demanderAnnulation(id: string, motif: string): Observable<RecuDto> {
    return this.http.post<RecuDto>(`${this.paiements}/${id}/annulation`, { motif });
  }

  repondreAnnulation(id: string, reponse: 'accepter' | 'refuser'): Observable<RecuDto> {
    return this.http.post<RecuDto>(`${this.paiements}/${id}/annulation/${reponse}`, null);
  }

  rembourser(id: string, decision: 'RENDU' | 'GARDE', mode: ModePaiement | null, motif: string): Observable<RecuDto> {
    return this.http.post<RecuDto>(`${this.paiements}/${id}/remboursement`, { decision, mode, motif });
  }

  aDecider(): Observable<ADeciderDto> {
    return this.http.get<ADeciderDto>(`${this.paiements}/a-decider`);
  }

  // --- Réductions ---

  remisesDeLEleve(inscriptionId: string): Observable<RemisesEleveDto> {
    return this.http.get<RemisesEleveDto>(this.remises, { params: { inscriptionId } });
  }

  remisesDeLAnnee(anneeScolaireId: string): Observable<RemiseDto[]> {
    return this.http.get<RemiseDto[]>(`${this.remises}/annee/${anneeScolaireId}`);
  }

  demanderRemise(saisie: RemiseSaisieDto): Observable<RemiseDto> {
    return this.http.post<RemiseDto>(this.remises, saisie);
  }

  repondreRemise(id: string, reponse: 'accorder' | 'refuser' | 'retirer', motif?: string): Observable<RemiseDto> {
    return this.http.post<RemiseDto>(`${this.remises}/${id}/${reponse}`, motif ? { motif } : null);
  }

  // --- Toute l'école ---

  comptes(anneeScolaireId: string): Observable<LigneCompteDto[]> {
    return this.http.get<LigneCompteDto[]>(`${this.paiements}/comptes`, { params: { anneeScolaireId } });
  }

  statistiques(anneeScolaireId: string): Observable<StatistiqueFinanciereDto> {
    return this.http.get<StatistiqueFinanciereDto>(`${this.paiements}/statistiques`, { params: { anneeScolaireId } });
  }

  exporterImpayes(anneeScolaireId: string, classeId: string): void {
    this.enregistrer(`${this.paiements}/impayes/excel`, new HttpParams({ fromObject: classeId ? { anneeScolaireId, classeId } : { anneeScolaireId } }), 'impayes.xlsx');
  }

  exporterEcritures(debut: string, fin: string, csv: boolean): void {
    this.enregistrer(`${this.paiements}/ecritures`, new HttpParams({ fromObject: { debut, fin, csv } }), `ecritures-${debut}-${fin}.${csv ? 'csv' : 'xlsx'}`);
  }

  // --- Tarifs et réglages ---

  tarifsDeLAnnee(anneeScolaireId: string): Observable<TarifDto[]> {
    return this.http.get<TarifDto[]>(this.tarifs, { params: { anneeScolaireId } });
  }

  enregistrerTarif(tarif: TarifDto): Observable<TarifDto[]> {
    return this.http.put<TarifDto[]>(this.tarifs, tarif);
  }

  supprimerTarif(id: string): Observable<void> {
    return this.http.delete<void>(`${this.tarifs}/${id}`);
  }

  reglages(): Observable<ReglageFraisDto> {
    return this.http.get<ReglageFraisDto>(`${this.paiements}/reglages`);
  }

  regler(reglages: ReglageFraisDto): Observable<ReglageFraisDto> {
    return this.http.put<ReglageFraisDto>(`${this.paiements}/reglages`, reglages);
  }

  // --- Caisses ---

  maCaisse(): Observable<MaCaisseDto> {
    return this.http.get<MaCaisseDto>(`${this.caisses}/mienne`);
  }

  compter(id: string, compte: number, justification: string): Observable<CaisseDto> {
    return this.http.post<CaisseDto>(`${this.caisses}/${id}/compter`, { compte, justification });
  }

  reprendre(id: string): Observable<CaisseDto> {
    return this.http.post<CaisseDto>(`${this.caisses}/${id}/reprendre`, null);
  }

  caissesDeLaPeriode(debut: string, fin: string): Observable<CaisseDto[]> {
    return this.http.get<CaisseDto[]>(this.caisses, { params: { debut, fin } });
  }

  caisse(id: string): Observable<CaisseDetailDto> {
    return this.http.get<CaisseDetailDto>(`${this.caisses}/${id}`);
  }

  valider(id: string): Observable<CaisseDto> {
    return this.http.post<CaisseDto>(`${this.caisses}/${id}/valider`, null);
  }

  renvoyer(id: string, motif: string): Observable<CaisseDto> {
    return this.http.post<CaisseDto>(`${this.caisses}/${id}/renvoyer`, { motif });
  }

  montrerCaisse(caisse: CaisseDto): void {
    this.montrer(`${this.caisses}/${caisse.id}/pdf`, `caisse-${caisse.jour}.pdf`);
  }

  // --- Outils ---

  private montrer(adresse: string, nom: string): void {
    executer(this.http.get(adresse, { responseType: 'blob' }), (contenu) => montrerDocument(contenu, nom));
  }

  private enregistrer(adresse: string, params: HttpParams, nom: string): void {
    executer(this.http.get(adresse, { params, responseType: 'blob' }), (contenu) => {
      const url = URL.createObjectURL(contenu);
      const lien = document.createElement('a');
      lien.href = url;
      lien.download = nom;
      document.body.appendChild(lien);
      lien.click();
      lien.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    });
  }
}
