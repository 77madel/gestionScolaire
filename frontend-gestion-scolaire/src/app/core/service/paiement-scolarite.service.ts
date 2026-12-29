import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PaiementScolariteDto, SituationPaiementDto, SituationPaiementEleveDto } from '../models/api/paiement-scolarite.model';
import { StatistiqueFinanciereDto } from '../models/api/statistique-financiere.model';
import Swal from 'sweetalert2';

/**
 * L'endpoint PDF du reçu est protégé par JWT : un simple lien <a href> n'enverrait pas le
 * jeton. On récupère donc le fichier via HttpClient (l'intercepteur ajoute le Bearer
 * token) puis on déclenche le téléchargement via une URL blob locale - cf. CarteEleveService.
 */
@Injectable({ providedIn: 'root' })
export class PaiementScolariteService {
  private readonly base = `${environment.apiUrl}/paiements-scolarite`;

  constructor(private http: HttpClient) {}

  findByEleveEtAnnee(eleveId: string, anneeScolaireId: string): Observable<PaiementScolariteDto[]> {
    const params = new HttpParams().set('eleveId', eleveId).set('anneeScolaireId', anneeScolaireId);
    return this.http.get<PaiementScolariteDto[]>(this.base, { params });
  }

  /** numeroRecu n'est jamais fourni par le client : il est toujours attribué par le serveur. */
  enregistrer(payload: Pick<PaiementScolariteDto, 'eleveId' | 'anneeScolaireId' | 'type' | 'montant' | 'datePaiement' | 'statut'>): Observable<PaiementScolariteDto> {
    return this.http.post<PaiementScolariteDto>(this.base, payload);
  }

  demanderAnnulation(id: string, motif: string): Observable<PaiementScolariteDto> {
    return this.http.post<PaiementScolariteDto>(`${this.base}/${id}/annulation`, { motif });
  }

  repondreAnnulation(id: string, reponse: 'accepter' | 'refuser'): Observable<PaiementScolariteDto> {
    return this.http.post<PaiementScolariteDto>(`${this.base}/${id}/annulation/${reponse}`, {});
  }

  /** Relie les différents types de paiement entre eux et signale un éventuel retard - cf. situation(). */
  situation(eleveId: string, anneeScolaireId: string): Observable<SituationPaiementDto> {
    const params = new HttpParams().set('eleveId', eleveId).set('anneeScolaireId', anneeScolaireId);
    return this.http.get<SituationPaiementDto>(`${this.base}/situation`, { params });
  }

  /** Même situation consolidée, pour tous les élèves inscrits d'une classe à la fois - vue d'ensemble. */
  situationParClasse(classeId: string, anneeScolaireId: string): Observable<SituationPaiementEleveDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<SituationPaiementEleveDto[]>(`${this.base}/situation/classe/${classeId}`, { params });
  }

  /** Élèves en retard de paiement ou pas encore soldés, toutes classes confondues. */
  alertes(anneeScolaireId: string): Observable<SituationPaiementEleveDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<SituationPaiementEleveDto[]>(`${this.base}/alertes`, { params });
  }

  /** Chiffre d'affaires, recouvrement et comparaison avec les années précédentes. */
  statistiques(anneeScolaireId: string): Observable<StatistiqueFinanciereDto> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<StatistiqueFinanciereDto>(`${this.base}/statistiques`, { params });
  }

  telechargerRecu(id: string, nomFichier: string): void {
    this.http.get(`${this.base}/${id}/recu/pdf`, { responseType: 'blob' }).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = nomFichier;
        // Le lien doit être dans la page pour que certains navigateurs (Firefox) lancent le
        // téléchargement, et l'URL ne doit être libérée qu'après son démarrage.
        document.body.appendChild(lien);
        lien.click();
        lien.remove();
        setTimeout(() => window.URL.revokeObjectURL(url), 1000);
      },
      error: (err) => Swal.fire({
        icon: 'error',
        title: 'Téléchargement impossible',
        // Message transmis par ErrorInterceptor (raison renvoyée par le serveur quand il y en a une).
        text: `Le reçu n'a pas pu être généré${err?.message ? ' : ' + err.message : '.'}`,
      }),
    });
  }
}
