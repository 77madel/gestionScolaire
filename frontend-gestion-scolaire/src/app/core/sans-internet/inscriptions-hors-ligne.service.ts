import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, tap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { RessemblanceDto } from '../models/api/eleve.model';
import { DemandePreinscriptionDto } from '../models/api/preinscription.model';
import { AuthService } from '../service/auth.service';
import { maintenant } from './memoire-appareil';
import { SaisieGardee, SaisiesGardees } from './saisies-gardees';
import { ClasseInscriptionDto, FicheEnregistreeDto, FicheSaisieDto, PreparationInscriptionDto } from './sans-internet.model';

export interface FicheGardee extends SaisieGardee {
  classe: ClasseInscriptionDto;
  fiche: DemandePreinscriptionDto;
  eleveId: string | null;
  nouveau: boolean;
  /** Élèves déjà enregistrés qui lui ressemblent : la personne choisit. */
  doublons: RessemblanceDto[];
}

/** Inscriptions saisies par le secrétariat, même sans réseau : elles partent ensuite à la validation de la direction. */
@Injectable({ providedIn: 'root' })
export class InscriptionsHorsLigneService extends SaisiesGardees<FicheGardee> {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/inscriptions/sans-internet`;

  constructor(auth: AuthService) {
    super(auth, 'inscriptions');
  }

  preparer(): Observable<PreparationInscriptionDto> {
    return this.avecCopie('classes', this.http.get<PreparationInscriptionDto>(this.base));
  }

  enregistrer(classe: ClasseInscriptionDto, fiche: DemandePreinscriptionDto): Observable<'envoye' | 'garde' | 'choix'> {
    const gardee: FicheGardee = { id: crypto.randomUUID(), classe, fiche, eleveId: null, nouveau: false, doublons: [], saisiLe: maintenant(), refus: null };
    return this.confier(gardee).pipe(
      map((r) => (r === 'envoye' && this.enAttente.some((f) => f.id === gardee.id) ? 'choix' : r)),
      // Refusée tout de suite : elle est encore à l'écran, à corriger.
      catchError((e: Error) => { this.oublier(gardee); return throwError(() => e); })
    );
  }

  /** La personne a comparé : c'est cet élève déjà enregistré, ou bien un autre. */
  trancher(gardee: FicheGardee, eleveId: string | null): Observable<'envoye' | 'garde'> {
    return this.confier({ ...gardee, eleveId, nouveau: !eleveId, doublons: [], refus: null });
  }

  protected override peutPartir(f: FicheGardee): boolean {
    return !f.doublons.length;
  }

  protected override transmettre(f: FicheGardee): Observable<FicheEnregistreeDto> {
    const envoi: FicheSaisieDto = { id: f.id, saisiLe: f.saisiLe, classeId: f.classe.id, eleveId: f.eleveId, nouveau: f.nouveau, fiche: f.fiche };
    return this.http.post<FicheEnregistreeDto>(this.base, envoi).pipe(
      tap((r) => {
        if (r.inscriptionId) this.oublier(f);
        else this.garder({ ...f, doublons: r.doublons });
        this.change$.next();
      })
    );
  }
}
