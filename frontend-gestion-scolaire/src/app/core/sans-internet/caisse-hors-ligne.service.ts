import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { TypeFrais } from '../frais/frais.model';
import { AuthService } from '../service/auth.service';
import { InscriptionsHorsLigneService } from './inscriptions-hors-ligne.service';
import { maintenant } from './memoire-appareil';
import { SaisieGardee, SaisiesGardees } from './saisies-gardees';
import { EleveCaisseDto, PreparationCaisseDto, RecuEnvoyeDto, RecuSansInternetDto, SuiviCaisseDto } from './sans-internet.model';

const CLE_APPAREIL = 'doniso.ecole.appareil';

/** Reçu donné sur cet appareil, avec ce qu'il faut pour l'imprimer de nouveau. */
export interface RecuGarde extends SaisieGardee {
  envoi: RecuEnvoyeDto;
  numeroRecu: string;
  matricule: string | null;
  classe: string;
  /** Reste après ce versement, d'après le dernier compte connu ; null : inconnu. */
  reste: number | null;
}

/** Élève à encaisser sans réseau ; inscription : sa fiche n'est pas encore partie. */
export interface EleveAEncaisser extends EleveCaisseDto { inscription: boolean }

/** Espèces reçues sans réseau : chaque appareil a sa série de reçus (A, B, C…), numérotée sans trou. */
@Injectable({ providedIn: 'root' })
export class CaisseHorsLigneService extends SaisiesGardees<RecuGarde> {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/caisses/sans-internet`;

  constructor(auth: AuthService, private fiches: InscriptionsHorsLigneService) {
    super(auth, 'caisse');
    // Le reçu d'un nouvel élève part juste après sa fiche.
    fiches.change$.subscribe(() => this.envoyer());
  }

  /** La caisse a déjà servi sur cet appareil : on la tient prête. */
  get connue(): boolean {
    return this.memoire.noms('preparation').length > 0;
  }

  preparer(): Observable<PreparationCaisseDto> {
    navigator.storage?.persist?.().catch(() => false);
    return this.avecCopie('preparation', this.http.post<PreparationCaisseDto>(`${this.base}/preparer`, { appareil: this.appareil, nom: this.nomAppareil }));
  }

  get preparation(): PreparationCaisseDto | null {
    return this.memoire.lire<PreparationCaisseDto>('preparation');
  }

  /** Ce qui reste dû tient compte des reçus pas encore partis. */
  chercher(texte: string): EleveAEncaisser[] {
    const mots = simplifier(texte).split(/\s+/).filter(Boolean);
    if (!mots.length) return [];
    const recus = this.enAttente;
    const nouveaux: EleveAEncaisser[] = this.fiches.enAttente.map((f) => ({
      id: f.id, matricule: '', nom: f.fiche.nom, prenom: f.fiche.prenom, classe: f.classe.nom, reste: 0, sansTarif: true, enAttente: true, inscription: true,
    }));
    return [...nouveaux, ...(this.preparation?.eleves ?? []).map((e) => ({ ...e, inscription: false }))]
      .filter((e) => mots.every((m) => simplifier(`${e.prenom} ${e.nom} ${e.matricule}`).includes(m))).slice(0, 15)
      .map((e) => ({ ...e, reste: Math.max(0, e.reste - recus.filter((r) => r.envoi.eleveId === e.id).reduce((s, r) => s + r.envoi.montant, 0)) }));
  }

  encaisser(eleve: EleveAEncaisser, montant: number, type: TypeFrais | null): RecuGarde {
    const p = this.preparation as PreparationCaisseDto;
    const saisiLe = maintenant();
    const numero = this.numeroSuivant(p);
    const id = crypto.randomUUID();
    const recu: RecuGarde = {
      id, saisiLe, refus: null, numeroRecu: `RECU-${saisiLe.slice(0, 4)}-${p.serie}-${String(numero).padStart(4, '0')}`, matricule: eleve.matricule || null, classe: eleve.classe,
      reste: eleve.sansTarif ? null : eleve.reste - montant,
      envoi: {
        id, appareil: this.appareil, numero, eleveId: eleve.inscription ? null : eleve.id, inscriptionAttendue: eleve.inscription ? eleve.id : null, eleveNom: `${eleve.prenom} ${eleve.nom}`,
        anneeScolaireId: p.anneeScolaireId as string, type, montant, saisiLe,
      },
    };
    this.garder(recu);
    this.change$.next();
    this.envoyer();
    return recu;
  }

  /** Le numéro est pris avant le reçu : même un arrêt brutal n'en donne jamais deux pareils. */
  private numeroSuivant(p: PreparationCaisseDto): number {
    const cle = `${CLE_APPAREIL}.${p.anneeScolaireId}`;
    const numero = Math.max(p.dernier, Number(localStorage.getItem(cle) ?? 0), ...this.enAttente.map((r) => r.envoi.numero)) + 1;
    localStorage.setItem(cle, String(numero));
    return numero;
  }

  protected override peutPartir(r: RecuGarde): boolean {
    return !r.envoi.inscriptionAttendue || !this.fiches.enAttente.some((f) => f.id === r.envoi.inscriptionAttendue);
  }

  /** Reçu par le serveur, même s'il reste à vérifier : il s'y trouve désormais, visible par la direction. */
  protected override transmettre(r: RecuGarde): Observable<RecuSansInternetDto> {
    return this.http.post<RecuSansInternetDto>(this.base, r.envoi).pipe(tap(() => { this.oublier(r); this.change$.next(); }));
  }

  // --- Reçus à vérifier ---

  suivi(): Observable<SuiviCaisseDto> {
    return this.http.get<SuiviCaisseDto>(this.base);
  }

  reprendre(id: string, montant: number | null): Observable<RecuSansInternetDto> {
    return this.http.post<RecuSansInternetDto>(`${this.base}/${id}/reprendre`, { montant }).pipe(
      map((r) => {
        if (r.statut === 'A_VERIFIER') throw new Error(r.motif ?? 'Ce reçu reste à vérifier.');
        return r;
      })
    );
  }

  annuler(id: string, motif: string): Observable<RecuSansInternetDto> {
    return this.http.post<RecuSansInternetDto>(`${this.base}/${id}/annuler`, { motif });
  }

  // --- Appareil ---

  private get appareil(): string {
    const connu = localStorage.getItem(CLE_APPAREIL);
    if (connu) return connu;
    const id = crypto.randomUUID();
    localStorage.setItem(CLE_APPAREIL, id);
    return id;
  }

  private get nomAppareil(): string {
    const agent = navigator.userAgent;
    return /Android/.test(agent) ? 'Téléphone Android' : /iPhone|iPad/.test(agent) ? 'iPhone ou iPad' : /Windows/.test(agent) ? 'Ordinateur Windows' : /Mac/.test(agent) ? 'Mac' : 'Ordinateur';
  }
}

export function simplifier(texte: string): string {
  return texte.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
}
