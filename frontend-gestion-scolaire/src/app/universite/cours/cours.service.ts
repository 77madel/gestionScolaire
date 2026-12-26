import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { telecharger } from '../telechargement';
import { CahierSaisie, Champs, CoursDto, DepotDto, DevoirDetailDto, DevoirDto, EspaceCoursDto, ReglageCoursDto, SupportDto } from './cours.model';

/** API des cours. L'étudiant et l'enseignant n'ont pas les mêmes adresses. */
@Injectable({ providedIn: 'root' })
export class CoursService {
  private readonly base = `${environment.apiUrl}/universite/cours`;
  private readonly miens = `${environment.apiUrl}/universite/mes-cours`;

  constructor(private http: HttpClient) {}

  // --- Lecture ---

  suivis(): Observable<CoursDto[]> {
    return this.http.get<CoursDto[]>(this.miens);
  }

  enseignes(): Observable<CoursDto[]> {
    return this.http.get<CoursDto[]>(`${this.base}/miens`);
  }

  semestre(annee: string, formation: string, semestre: number): Observable<CoursDto[]> {
    return this.http.get<CoursDto[]>(this.base, { params: { annee, formation, semestre } });
  }

  espace(annee: string, ec: string, etudiant: boolean): Observable<EspaceCoursDto> {
    return this.http.get<EspaceCoursDto>(`${etudiant ? this.miens : this.base}/${annee}/${ec}`);
  }

  fichierSupport(s: SupportDto, etudiant: boolean): void {
    this.fichier(`${etudiant ? this.miens : this.base}/supports/${s.id}/fichier`, s.nomFichier!);
  }

  sujet(d: DevoirDto, etudiant: boolean): void {
    this.fichier(`${etudiant ? this.miens : this.base}/devoirs/${d.id}/fichier`, d.nomFichier!);
  }

  // --- Enseignant ---

  /** Sans identifiant, le document est ajouté au cours. */
  enregistrerSupport(cours: CoursDto, id: string | null, champs: Champs, fichier: File | null): Observable<EspaceCoursDto> {
    return this.http.post<EspaceCoursDto>(id ? `${this.base}/supports/${id}` : `${this.adresse(cours)}/supports`, formulaire(champs, fichier));
  }

  retirerSupport(id: string): Observable<EspaceCoursDto> {
    return this.http.delete<EspaceCoursDto>(`${this.base}/supports/${id}`);
  }

  enregistrerCahier(cours: CoursDto, id: string | null, saisie: CahierSaisie): Observable<EspaceCoursDto> {
    return id ? this.http.put<EspaceCoursDto>(`${this.base}/cahier/${id}`, saisie) : this.http.post<EspaceCoursDto>(`${this.adresse(cours)}/cahier`, saisie);
  }

  retirerDuCahier(id: string): Observable<EspaceCoursDto> {
    return this.http.delete<EspaceCoursDto>(`${this.base}/cahier/${id}`);
  }

  creerDevoir(cours: CoursDto, champs: Champs, fichier: File | null): Observable<EspaceCoursDto> {
    return this.http.post<EspaceCoursDto>(`${this.adresse(cours)}/devoirs`, formulaire(champs, fichier));
  }

  devoir(id: string): Observable<DevoirDetailDto> {
    return this.http.get<DevoirDetailDto>(`${this.base}/devoirs/${id}`);
  }

  modifierDevoir(id: string, champs: Champs, fichier: File | null): Observable<DevoirDetailDto> {
    return this.http.post<DevoirDetailDto>(`${this.base}/devoirs/${id}`, formulaire(champs, fichier));
  }

  retirerDevoir(id: string): Observable<EspaceCoursDto> {
    return this.http.delete<EspaceCoursDto>(`${this.base}/devoirs/${id}`);
  }

  travail(d: DepotDto): void {
    this.fichier(`${this.base}/depots/${d.id}/fichier`, `${d.matricule}_${d.nomFichier}`);
  }

  repondre(depotId: string, retour: string): Observable<DevoirDetailDto> {
    return this.http.post<DevoirDetailDto>(`${this.base}/depots/${depotId}/retour`, { retour });
  }

  // --- Étudiant ---

  remettre(devoirId: string, commentaire: string, fichier: File): Observable<EspaceCoursDto> {
    return this.http.post<EspaceCoursDto>(`${this.miens}/devoirs/${devoirId}/depot`, formulaire({ commentaire }, fichier));
  }

  monTravail(d: DepotDto): void {
    this.fichier(`${this.miens}/depots/${d.id}/fichier`, d.nomFichier);
  }

  accuse(d: DepotDto): void {
    this.fichier(`${this.miens}/depots/${d.id}/accuse`, `accuse-${d.numero}.pdf`);
  }

  // --- Réglages ---

  reglage(): Observable<ReglageCoursDto> {
    return this.http.get<ReglageCoursDto>(`${this.base}/reglage`);
  }

  regler(reglage: ReglageCoursDto): Observable<ReglageCoursDto> {
    return this.http.put<ReglageCoursDto>(`${this.base}/reglage`, reglage);
  }

  private adresse(cours: CoursDto): string {
    return `${this.base}/${cours.anneeId}/${cours.ecId}`;
  }

  private fichier(adresse: string, nom: string): void {
    telecharger(this.http.get(adresse, { responseType: 'blob' }), nom);
  }
}

export function formulaire(champs: Champs, fichier: File | null): FormData {
  const corps = new FormData();
  for (const [nom, valeur] of Object.entries(champs)) {
    if (valeur !== null && valeur !== '') corps.append(nom, String(valeur));
  }
  if (fichier) corps.append('fichier', fichier);
  return corps;
}
