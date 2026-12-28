import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AnneeDto, InscriptionDto } from '../scolarite.model';
import { telecharger } from '../telechargement';
import {
  CaisseDetailDto,
  CaisseDto,
  EcheanceSaisieDto,
  EncaissementsDto,
  CanalReleve,
  ImportMobileDto,
  MaCaisseDto,
  MonCompteDto,
  RapprochementDto,
  ReglageFinanceDto,
  RelanceResultatDto,
  RemiseDto,
  RemiseSaisie,
  SituationFinanciereDto,
  TrancheDto,
  VersementSaisieDto,
} from './finances.model';
import { parametres } from '../parametres';

/** API des frais, paiements, caisses, remises et relances de l'université. */
@Injectable({ providedIn: 'root' })
export class FinancesService {
  private readonly api = `${environment.apiUrl}/universite`;
  private readonly base = `${this.api}/finances`;

  constructor(private http: HttpClient) {}

  // --- Compte d'un étudiant ---

  verser(id: string, versement: VersementSaisieDto): Observable<InscriptionDto> {
    return this.http.post<InscriptionDto>(`${this.api}/inscriptions/${id}/versements`, versement);
  }

  annulerVersement(id: string, versementId: string, motif: string): Observable<InscriptionDto> {
    return this.http.post<InscriptionDto>(`${this.api}/inscriptions/${id}/versements/${versementId}/annuler`, { motif });
  }

  reporterAvance(id: string): Observable<InscriptionDto> {
    return this.http.post<InscriptionDto>(`${this.api}/inscriptions/${id}/avance`, null);
  }

  fixerEcheancier(id: string, echeances: EcheanceSaisieDto[]): Observable<InscriptionDto> {
    return this.http.put<InscriptionDto>(`${this.api}/inscriptions/${id}/echeancier`, { echeances });
  }

  rendreEcheancier(id: string): Observable<InscriptionDto> {
    return this.http.delete<InscriptionDto>(`${this.api}/inscriptions/${id}/echeancier`);
  }

  changerStatut(id: string, statut: string): Observable<InscriptionDto> {
    return this.http.put<InscriptionDto>(`${this.api}/inscriptions/${id}/statut-frais`, { statut });
  }

  telechargerRecu(inscriptionId: string, versementId: string, numero: string): void {
    this.telecharger(`${this.api}/inscriptions/${inscriptionId}/versements/${versementId}/recu`, `recu-${numero}.pdf`);
  }

  telechargerReleve(inscriptionId: string, matricule: string): void {
    this.telecharger(`${this.api}/inscriptions/${inscriptionId}/releve-compte`, `compte-${matricule}.pdf`);
  }

  // --- Bourses et remises ---

  remises(annee: string): Observable<RemiseDto[]> {
    return this.http.get<RemiseDto[]>(`${this.base}/remises`, { params: { annee } });
  }

  saisirRemise(saisie: RemiseSaisie): Observable<RemiseDto> {
    const corps = new FormData();
    corps.append('inscription', saisie.inscription);
    corps.append('type', saisie.type);
    if (saisie.pourcentage !== null) corps.append('pourcentage', String(saisie.pourcentage));
    if (saisie.montant !== null) corps.append('montant', String(saisie.montant));
    if (saisie.organisme.trim()) corps.append('organisme', saisie.organisme.trim());
    corps.append('motif', saisie.motif.trim());
    corps.append('decision', saisie.decision);
    return this.http.post<RemiseDto>(`${this.base}/remises`, corps);
  }

  validerRemise(id: string): Observable<RemiseDto> {
    return this.http.post<RemiseDto>(`${this.base}/remises/${id}/valider`, null);
  }

  retirerRemise(id: string, action: 'refuser' | 'annuler', motif: string): Observable<RemiseDto> {
    return this.http.post<RemiseDto>(`${this.base}/remises/${id}/${action}`, { motif });
  }

  telechargerDecision(remise: RemiseDto): void {
    this.telecharger(`${this.base}/remises/${remise.id}/decision`, remise.nomFichier);
  }

  // --- Caisse ---

  maCaisse(): Observable<MaCaisseDto> {
    return this.http.get<MaCaisseDto>(`${this.base}/caisse`);
  }

  ouvrirCaisse(fond: number): Observable<MaCaisseDto> {
    return this.http.post<MaCaisseDto>(`${this.base}/caisse`, { fond });
  }

  caisses(debut: string, fin: string): Observable<CaisseDto[]> {
    return this.http.get<CaisseDto[]>(`${this.base}/caisses`, { params: { debut, fin } });
  }

  caisse(id: string): Observable<CaisseDetailDto> {
    return this.http.get<CaisseDetailDto>(`${this.base}/caisses/${id}`);
  }

  fermerCaisse(id: string, compte: number, explication: string): Observable<CaisseDetailDto> {
    return this.http.post<CaisseDetailDto>(`${this.base}/caisses/${id}/fermer`, { compte, explication: explication.trim() || null });
  }

  telechargerCaisse(caisse: CaisseDto): void {
    this.telecharger(`${this.base}/caisses/${caisse.id}/pdf`, `caisse-${caisse.jour}.pdf`);
  }

  // --- Paiements mobiles et bancaires ---

  rapprochement(canal: CanalReleve): Observable<RapprochementDto> {
    return this.http.get<RapprochementDto>(`${this.base}/mobiles`, { params: { canal } });
  }

  importerReleve(canal: CanalReleve, fichier: File): Observable<ImportMobileDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    return this.http.post<ImportMobileDto>(`${this.base}/mobiles`, corps, { params: { canal } });
  }

  attribuer(id: string, matricule: string): Observable<RapprochementDto> {
    return this.http.post<RapprochementDto>(`${this.base}/mobiles/${id}/attribuer`, { matricule });
  }

  attribuerReconnus(canal: CanalReleve): Observable<RapprochementDto> {
    return this.http.post<RapprochementDto>(`${this.base}/mobiles/attribuer`, null, { params: { canal } });
  }

  ecarter(id: string, motif: string): Observable<RapprochementDto> {
    return this.http.post<RapprochementDto>(`${this.base}/mobiles/${id}/ecarter`, { motif });
  }

  reprendre(id: string): Observable<RapprochementDto> {
    return this.http.post<RapprochementDto>(`${this.base}/mobiles/${id}/reprendre`, null);
  }

  telechargerModeleReleve(canal: CanalReleve): void {
    this.telecharger(`${this.base}/mobiles/modele?canal=${canal}`, `modele-releve-${canal.toLowerCase()}.xlsx`);
  }

  // --- Situation, relances et export ---

  situation(annee: string, filtres: { recherche: string; formation: string; filtre: string; page: number }): Observable<SituationFinanciereDto> {
    return this.http.get<SituationFinanciereDto>(`${this.base}/situation`, { params: parametres({ annee, ...filtres }) });
  }

  telechargerSituation(annee: AnneeDto, retards: boolean): void {
    this.telecharger(`${this.base}/situation/export`, `${retards ? 'impayes' : 'situation'}-${annee.libelle}.xlsx`, { annee: annee.id, retards });
  }

  relancer(inscriptionIds: string[]): Observable<RelanceResultatDto> {
    return this.http.post<RelanceResultatDto>(`${this.base}/relances`, { inscriptionIds });
  }

  encaissements(debut: string, fin: string): Observable<EncaissementsDto> {
    return this.http.get<EncaissementsDto>(`${this.base}/encaissements`, { params: { debut, fin } });
  }

  telechargerEcritures(debut: string, fin: string, csv: boolean): void {
    this.telecharger(`${this.base}/encaissements/export`, `ecritures-${debut}-${fin}.${csv ? 'csv' : 'xlsx'}`, { debut, fin, csv });
  }

  // --- Réglages ---

  reglage(): Observable<ReglageFinanceDto> {
    return this.http.get<ReglageFinanceDto>(`${this.base}/reglage`);
  }

  regler(reglage: ReglageFinanceDto): Observable<ReglageFinanceDto> {
    return this.http.put<ReglageFinanceDto>(`${this.base}/reglage`, reglage);
  }

  tranches(annee: string): Observable<TrancheDto[]> {
    return this.http.get<TrancheDto[]>(`${this.base}/tranches`, { params: { annee } });
  }

  reglerTranches(annee: string, tranches: TrancheDto[]): Observable<TrancheDto[]> {
    return this.http.put<TrancheDto[]>(`${this.base}/tranches`, { tranches }, { params: { annee } });
  }

  // --- Espace de l'étudiant ---

  mesPaiements(): Observable<MonCompteDto[]> {
    return this.http.get<MonCompteDto[]>(`${this.api}/mes-paiements`);
  }

  telechargerMonRecu(inscriptionId: string, versementId: string, numero: string): void {
    this.telecharger(`${this.api}/mes-paiements/${inscriptionId}/${versementId}/recu`, `recu-${numero}.pdf`);
  }

  private telecharger(adresse: string, nom: string, params: Record<string, string | boolean> = {}): void {
    telecharger(this.http.get(adresse, { params, responseType: 'blob' }), nom);
  }
}
