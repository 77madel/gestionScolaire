import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { AuthService, Role } from '@core';
import { environment } from '../../environments/environment';
import {
  AccesCandidatDto,
  AnneeDetailDto,
  AnneeDto,
  AnneeSaisieDto,
  AttenduDto,
  AutorisationDto,
  CampagneDto,
  CampagneSaisieDto,
  CandidatureDto,
  CandidatureResumeDto,
  CandidatureSaisieDto,
  CartesDto,
  CibleImport,
  DecisionDto,
  DepartDto,
  DepartSaisieDto,
  DoublonDto,
  EtudiantTrouveDto,
  GroupeDetailDto,
  GroupeDto,
  GroupeSaisieDto,
  InscriptionDto,
  InscriptionsDto,
  SuiviCarte,
  LotImportDto,
  PeriodeDto,
  RapportImportDto,
  ReinscriptionDto,
  TarifDto,
  TypeGroupe,
} from './scolarite.model';
import { Droit } from './droits/droits.model';
import { DroitsService } from './droits/droits.service';
import { telecharger } from './telechargement';
import { parametres } from './parametres';

/** API des années, groupes, admissions et inscriptions de l'espace université. */
@Injectable({ providedIn: 'root' })
export class ScolariteService {
  private readonly base = `${environment.apiUrl}/universite`;

  constructor(private http: HttpClient, private authService: AuthService, private droits: DroitsService) {}

  // Mêmes droits que le serveur, pour ne montrer que les boutons utilisables. Les réglages restent à la direction.
  get estDirection(): boolean {
    return this.authService.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  peut(droit: Droit): boolean {
    return this.droits.peut(droit);
  }

  /** Direction, scolarité ou responsable pédagogique. */
  get personnel(): boolean {
    const role = this.authService.sessionValue?.role;
    return this.estDirection || role === Role.SECRETARIAT || role === Role.RESPONSABLE_PEDAGOGIQUE;
  }

  get tientBibliotheque(): boolean {
    return this.estBibliothecaire || this.peut('BIBLIOTHEQUE_GERER');
  }

  get peutReglerBibliotheque(): boolean {
    return this.estDirection || this.estBibliothecaire;
  }

  private get estBibliothecaire(): boolean {
    return this.authService.sessionValue?.role === Role.BIBLIOTHECAIRE;
  }

  // --- Années ---

  annees(): Observable<AnneeDto[]> {
    return this.http.get<AnneeDto[]>(`${this.base}/annees`);
  }

  annee(id: string): Observable<AnneeDetailDto> {
    return this.http.get<AnneeDetailDto>(`${this.base}/annees/${id}`);
  }

  creerAnnee(annee: AnneeSaisieDto): Observable<AnneeDetailDto> {
    return this.http.post<AnneeDetailDto>(`${this.base}/annees`, annee);
  }

  modifierAnnee(id: string, annee: AnneeSaisieDto): Observable<AnneeDetailDto> {
    return this.http.put<AnneeDetailDto>(`${this.base}/annees/${id}`, annee);
  }

  supprimerAnnee(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/annees/${id}`);
  }

  changerAnnee(id: string, action: 'ouvrir' | 'cloturer' | 'courante'): Observable<AnneeDetailDto> {
    return this.http.post<AnneeDetailDto>(`${this.base}/annees/${id}/${action}`, null);
  }

  reconduire(id: string, anneeSourceId: string): Observable<AnneeDetailDto> {
    return this.http.post<AnneeDetailDto>(`${this.base}/annees/${id}/reconduire`, { anneeSourceId });
  }

  enregistrerCalendrier(anneeId: string, formationId: string | null, periodes: PeriodeDto[]): Observable<AnneeDetailDto> {
    return this.http.put<AnneeDetailDto>(`${this.base}/annees/${anneeId}/calendrier`, { periodes }, { params: this.params({ formation: formationId }) });
  }

  supprimerCalendrier(anneeId: string, formationId: string): Observable<AnneeDetailDto> {
    return this.http.delete<AnneeDetailDto>(`${this.base}/annees/${anneeId}/calendrier`, { params: { formation: formationId } });
  }

  tarifs(anneeId: string): Observable<TarifDto[]> {
    return this.http.get<TarifDto[]>(`${this.base}/annees/${anneeId}/tarifs`);
  }

  enregistrerTarif(anneeId: string, tarif: TarifDto): Observable<TarifDto> {
    return this.http.put<TarifDto>(`${this.base}/annees/${anneeId}/tarifs`, tarif);
  }

  // --- Groupes ---

  groupes(annee: string): Observable<GroupeDto[]> {
    return this.http.get<GroupeDto[]>(`${this.base}/groupes`, { params: { annee } });
  }

  groupe(id: string): Observable<GroupeDetailDto> {
    return this.http.get<GroupeDetailDto>(`${this.base}/groupes/${id}`);
  }

  enregistrerGroupe(groupe: GroupeSaisieDto): Observable<GroupeDto> {
    return groupe.id
      ? this.http.put<GroupeDto>(`${this.base}/groupes/${groupe.id}`, { code: groupe.code, capacite: groupe.capacite })
      : this.http.post<GroupeDto>(`${this.base}/groupes`, groupe);
  }

  supprimerGroupe(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/groupes/${id}`);
  }

  affecter(groupeId: string, inscriptionId: string, derogation: string | null): Observable<GroupeDetailDto> {
    return this.http.post<GroupeDetailDto>(`${this.base}/groupes/${groupeId}/membres`, { inscriptionId, derogation });
  }

  retirer(groupeId: string, inscriptionId: string): Observable<GroupeDetailDto> {
    return this.http.delete<GroupeDetailDto>(`${this.base}/groupes/${groupeId}/membres/${inscriptionId}`);
  }

  repartir(cible: { anneeId: string; formationId: string; semestre: number; type: TypeGroupe }): Observable<{ affectes: number; sansPlace: number }> {
    return this.http.post<{ affectes: number; sansPlace: number }>(`${this.base}/groupes/repartir`, cible);
  }

  // --- Admissions ---

  campagnes(annee: string): Observable<CampagneDto[]> {
    return this.http.get<CampagneDto[]>(`${this.base}/campagnes`, { params: { annee } });
  }

  enregistrerCampagne(campagne: CampagneSaisieDto): Observable<CampagneDto> {
    return campagne.id
      ? this.http.put<CampagneDto>(`${this.base}/campagnes/${campagne.id}`, campagne)
      : this.http.post<CampagneDto>(`${this.base}/campagnes`, campagne);
  }

  supprimerCampagne(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/campagnes/${id}`);
  }

  candidatures(campagneId: string): Observable<CandidatureResumeDto[]> {
    return this.http.get<CandidatureResumeDto[]>(`${this.base}/campagnes/${campagneId}/candidatures`);
  }

  candidature(id: string): Observable<CandidatureDto> {
    return this.http.get<CandidatureDto>(`${this.base}/candidatures/${id}`);
  }

  doublons(campagneId: string, dossier: CandidatureSaisieDto, exclue: string | null): Observable<DoublonDto[]> {
    return this.http.post<DoublonDto[]>(`${this.base}/campagnes/${campagneId}/doublons`, dossier, { params: this.params({ exclue }) });
  }

  /** À n'appeler qu'après avoir montré les doublons possibles à l'agent. */
  creerCandidature(campagneId: string, dossier: CandidatureSaisieDto): Observable<CandidatureDto> {
    return this.http.post<CandidatureDto>(`${this.base}/campagnes/${campagneId}/candidatures`, dossier, { params: { confirme: true } });
  }

  modifierCandidature(id: string, dossier: CandidatureSaisieDto): Observable<CandidatureDto> {
    return this.http.put<CandidatureDto>(`${this.base}/candidatures/${id}`, dossier);
  }

  supprimerCandidature(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/candidatures/${id}`);
  }

  /** À n'appeler qu'après avoir montré les doublons possibles à l'agent. */
  soumettreCandidature(id: string): Observable<CandidatureDto> {
    return this.http.post<CandidatureDto>(`${this.base}/candidatures/${id}/soumettre`, null, { params: { confirme: true } });
  }

  deposerPiece(id: string, pieceId: string, fichier: File): Observable<CandidatureDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    return this.http.post<CandidatureDto>(`${this.base}/candidatures/${id}/pieces/${pieceId}`, corps);
  }

  controlerPiece(id: string, pieceId: string, conforme: boolean, motif: string | null): Observable<CandidatureDto> {
    return this.http.post<CandidatureDto>(`${this.base}/candidatures/${id}/pieces/${pieceId}/controle`, { conforme, motif });
  }

  telechargerPiece(id: string, pieceId: string, nom: string): void {
    this.telecharger(`candidatures/${id}/pieces/${pieceId}`, nom);
  }

  decider(id: string, decision: DecisionDto): Observable<CandidatureDto> {
    return this.http.post<CandidatureDto>(`${this.base}/candidatures/${id}/decision`, decision);
  }

  /** À n'appeler qu'après avoir montré les étudiants homonymes à l'agent. */
  inscrireAdmis(candidatureId: string): Observable<InscriptionDto> {
    return this.http.post<InscriptionDto>(`${this.base}/candidatures/${candidatureId}/inscrire`, null, { params: { confirme: true } });
  }

  /** Fin de l'adresse publique où les candidats déposent leur dossier. */
  adressePublique(): Observable<{ identifiant: string }> {
    return this.http.get<{ identifiant: string }>(`${this.base}/campagnes/adresse-publique`);
  }

  nouveauCode(candidatureId: string): Observable<AccesCandidatDto> {
    return this.http.post<AccesCandidatDto>(`${this.base}/candidatures/${candidatureId}/nouveau-code`, null);
  }

  // --- Import de classeurs ---

  /** valider : false contrôle le classeur sans rien écrire. */
  importer(cible: CibleImport, fichier: File, valider: boolean): Observable<RapportImportDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    const { type, ...params } = cible;
    return this.http.post<RapportImportDto>(`${this.base}/imports/${type}`, corps, { params: { ...params, valider } });
  }

  imports(cible: CibleImport): Observable<LotImportDto[]> {
    const { type, ...params } = cible;
    return this.http.get<LotImportDto[]>(`${this.base}/imports/${type}`, { params });
  }

  annulerImport(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/imports/${id}/annuler`, null);
  }

  telechargerModele(type: CibleImport['type']): void {
    this.telecharger(`imports/modeles/${type.toUpperCase()}`, `modele-${type}.xlsx`);
  }

  // --- Inscriptions ---

  inscriptions(annee: string, filtres: { recherche: string; formation: string; niveau: number | null; statut: string; page: number }): Observable<InscriptionsDto> {
    return this.http.get<InscriptionsDto>(`${this.base}/inscriptions`, { params: parametres({ annee, ...filtres }) });
  }

  inscription(id: string): Observable<InscriptionDto> {
    return this.http.get<InscriptionDto>(`${this.base}/inscriptions/${id}`);
  }

  reinscrire(saisie: ReinscriptionDto): Observable<InscriptionDto> {
    return this.http.post<InscriptionDto>(`${this.base}/inscriptions`, saisie);
  }

  accorderDerogation(id: string, motif: string, echeance: string): Observable<InscriptionDto> {
    return this.http.post<InscriptionDto>(`${this.base}/inscriptions/${id}/derogation`, { motif, echeance });
  }

  autoriserSansPrerequis(id: string, motif: string): Observable<InscriptionDto> {
    return this.http.post<InscriptionDto>(`${this.base}/inscriptions/${id}/prerequis`, { motif });
  }

  changerNationalite(id: string, nationalite: string): Observable<InscriptionDto> {
    return this.http.put<InscriptionDto>(`${this.base}/inscriptions/${id}/nationalite`, { nationalite });
  }

  validerInscription(id: string): Observable<InscriptionDto> {
    return this.http.post<InscriptionDto>(`${this.base}/inscriptions/${id}/valider`, null);
  }

  annulerInscription(id: string, motif: string): Observable<InscriptionDto> {
    return this.http.post<InscriptionDto>(`${this.base}/inscriptions/${id}/annuler`, { motif });
  }

  choisirOptions(id: string, options: string[]): Observable<InscriptionDto> {
    return this.http.put<InscriptionDto>(`${this.base}/inscriptions/${id}/options`, { options });
  }

  telechargerCertificat(i: InscriptionDto): void {
    this.telecharger(`inscriptions/${i.id}/certificat`, `certificat-${i.matricule}.pdf`);
  }

  telechargerListe(annee: AnneeDto, formation: string | null, niveau: number | null): void {
    this.telecharger('inscriptions/liste', `inscrits-${annee.libelle}.xlsx`, { annee: annee.id, formation, niveau });
  }

  // --- Réinscription en ligne ---

  attendus(annee: string): Observable<AttenduDto[]> {
    return this.http.get<AttenduDto[]>(`${this.base}/reinscriptions`, { params: { annee } });
  }

  autoriserReinscriptions(autorisation: AutorisationDto): Observable<AttenduDto[]> {
    return this.http.post<AttenduDto[]>(`${this.base}/reinscriptions`, autorisation);
  }

  retirerReinscription(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/reinscriptions/${id}`);
  }

  nouveauCodeReinscription(id: string): Observable<AccesCandidatDto> {
    return this.http.post<AccesCandidatDto>(`${this.base}/reinscriptions/${id}/nouveau-code`, null);
  }

  /** Crée un nouveau code pour chacun ; les anciens ne servent plus. */
  telechargerCodes(ids: string[], ensuite: () => void): void {
    telecharger(this.http.post(`${this.base}/reinscriptions/codes`, { ids }, { responseType: 'blob' }), 'codes-reinscription.xlsx', ensuite);
  }

  // --- Cartes d'étudiant ---

  cartes(annee: string, filtres: { recherche: string; formation: string; suivi: SuiviCarte[]; page: number }): Observable<CartesDto> {
    return this.http.get<CartesDto>(`${this.base}/cartes`, { params: parametres({ annee, ...filtres }) });
  }

  /** PDF des cartes choisies ; elles sont alors notées comme imprimées. */
  editerCartes(inscriptions: string[], nom: string, ensuite: () => void): void {
    telecharger(this.http.post(`${this.base}/cartes`, { inscriptions }, { responseType: 'blob' }), nom, ensuite);
  }

  declarerCartePerdue(inscriptionId: string): Observable<void> {
    return this.http.post<void>(`${this.base}/cartes/${inscriptionId}/perdue`, null);
  }

  // --- Sorties et suspensions ---

  departs(): Observable<DepartDto[]> {
    return this.http.get<DepartDto[]>(`${this.base}/departs`);
  }

  chercherEtudiant(matricule: string): Observable<EtudiantTrouveDto> {
    return this.http.get<EtudiantTrouveDto>(`${this.base}/departs/etudiant`, { params: { matricule } });
  }

  enregistrerDepart(saisie: DepartSaisieDto): Observable<DepartDto> {
    return this.http.post<DepartDto>(`${this.base}/departs`, saisie);
  }

  reintegrer(id: string, date: string, decision: string): Observable<DepartDto> {
    return this.http.post<DepartDto>(`${this.base}/departs/${id}/retour`, { date, decision });
  }

  private telecharger(chemin: string, nom: string, valeurs: Record<string, string | number | null> = {}): void {
    telecharger(this.http.get(`${this.base}/${chemin}`, { params: this.params(valeurs), responseType: 'blob' }), nom);
  }

  /** Paramètres d'adresse, sans ceux qui sont vides. */
  private params(valeurs: Record<string, string | number | null>): Record<string, string | number> {
    return Object.fromEntries(Object.entries(valeurs).filter((e): e is [string, string | number] => e[1] !== null && e[1] !== ''));
  }
}
