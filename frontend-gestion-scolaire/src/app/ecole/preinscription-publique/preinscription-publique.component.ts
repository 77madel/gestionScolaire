import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EMPTY, Observable, catchError, finalize } from 'rxjs';
import {
  AccesPreinscriptionDto, AccueilPreinscriptionDto, DemandePreinscriptionDto, FORMULAIRE, LANGUES_FAMILLE, PIECES, PreinscriptionService, SuiviPreinscriptionDto, TypePieceJustificative,
  confirmer, executer,
} from '@core';
import { ChoixFichierComponent } from '../partage/choix-fichier.component';

/** Page publique : une famille dépose sa demande depuis son téléphone, envoie les pièces et suit la réponse (INS-09). */
@Component({
  selector: 'app-preinscription-publique',
  imports: [DatePipe, FORMULAIRE, FeatherModule, ChoixFichierComponent],
  templateUrl: './preinscription-publique.component.html',
  styleUrls: ['../_ui-ecole.scss', './preinscription-publique.component.scss'],
})
export class PreinscriptionPubliqueComponent implements OnInit {
  ecole = '';
  accueil: AccueilPreinscriptionDto | null = null;
  demande: DemandePreinscriptionDto | null = null;
  annee: number | null = null;
  /** Vient d'être créé : la famille doit noter son code avant de continuer. */
  nouvelAcces: AccesPreinscriptionDto | null = null;
  acces: AccesPreinscriptionDto = { numero: '', code: '' };
  suivi: SuiviPreinscriptionDto | null = null;
  chargement = true;
  enCours = false;
  erreur = '';
  readonly pieces = PIECES;
  readonly langues = LANGUES_FAMILLE;
  readonly liens = ['Père', 'Mère', 'Oncle', 'Tante', 'Grand-père', 'Grand-mère', 'Frère', 'Sœur', 'Tuteur légal'];
  readonly aujourdHui = new Date().toISOString().slice(0, 10);
  readonly anneeEnCours = new Date().getFullYear();

  constructor(private service: PreinscriptionService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.ecole = this.route.snapshot.paramMap.get('ecole') as string;
    this.service
      .accueil(this.ecole)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({
        next: (a) => {
          this.accueil = a;
          const memoire = sessionStorage.getItem(this.cle);
          if (memoire) {
            this.acces = JSON.parse(memoire) as AccesPreinscriptionDto;
            this.ouvrir();
          }
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  commencer(): void {
    this.erreur = '';
    this.demande = {
      nom: '', prenom: '', dateNaissance: '', naissanceApproximative: false, lieuNaissance: null, sexe: '' as 'M', nationalite: 'Malienne', nomPere: null, nomMere: null, adresse: null,
      commune: null, niveauId: '', etablissementOrigine: null, tuteurNom: '', tuteurPrenom: '', tuteurLien: '', tuteurTelephone: '', tuteurWhatsapp: null, tuteurEmail: null,
      tuteurLangue: 'Français', accordDonnees: false, accordPhoto: false,
    };
  }

  deposer(): void {
    const d = this.demande;
    if (!d) return;
    if (d.naissanceApproximative) d.dateNaissance = `${this.annee}-01-01`;
    this.attendre(this.service.deposer(this.ecole, { ...d, tuteurEmail: d.tuteurEmail?.trim() || null })).subscribe((a) => {
      this.demande = null;
      this.nouvelAcces = a;
      this.memoriser(a);
    });
  }

  ouvrir(): void {
    this.attendre(this.service.suivre(this.ecole, this.acces)).subscribe((s) => {
      this.memoriser(this.acces);
      this.nouvelAcces = null;
      this.suivi = s;
    });
  }

  joindre(type: TypePieceJustificative, fichier: File): void {
    this.enCours = true;
    executer(this.service.joindre(this.ecole, this.acces, type, fichier).pipe(finalize(() => (this.enCours = false))), (s) => (this.suivi = s));
  }

  /** Un seul téléphone peut servir pour plusieurs enfants. */
  quitter(): void {
    confirmer('Fermer cette demande ?', 'Fermer', 'Votre numéro et votre code servent à y revenir.').subscribe(() => {
      sessionStorage.removeItem(this.cle);
      this.acces = { numero: '', code: '' };
      this.suivi = null;
    });
  }

  get piecesProposees(): TypePieceJustificative[] {
    return [...new Set([...(this.accueil?.pieces ?? []), TypePieceJustificative.JUGEMENT_SUPPLETIF, TypePieceJustificative.AUTRE, ...(this.suivi?.piecesDeposees ?? [])])];
  }

  private attendre<T>(action: Observable<T>): Observable<T> {
    this.enCours = true;
    this.erreur = '';
    return action.pipe(
      finalize(() => (this.enCours = false)),
      catchError((e: Error) => {
        this.erreur = e.message;
        return EMPTY;
      })
    );
  }

  /** Gardé jusqu'à la fermeture de l'onglet seulement : le téléphone ou l'ordinateur est souvent partagé. */
  private memoriser(acces: AccesPreinscriptionDto): void {
    this.acces = { ...acces };
    sessionStorage.setItem(this.cle, JSON.stringify(acces));
  }

  private get cle(): string {
    return `preinscription:${this.ecole}`;
  }
}
