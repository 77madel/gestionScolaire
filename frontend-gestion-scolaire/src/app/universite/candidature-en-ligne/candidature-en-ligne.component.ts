import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EMPTY, Observable, Subject, catchError, concatMap, debounceTime, finalize, switchMap, tap } from 'rxjs';
import { ChampsDossierComponent } from '../admissions/champs-dossier.component';
import { MentionDonneesComponent } from '../confidentialite/mention-donnees.component';
import { confirmer, executer } from '../confirmation';
import { AccesCandidatDto, CandidatureSaisieDto, DOSSIER_VIDE, ETATS_PIECE, PieceDeposeeDto, STATUTS_CANDIDATURE, sansVides } from '../scolarite.model';
import {
  AccueilCandidatureDto,
  CampagnePubliqueDto,
  CandidatureEnLigneService,
  DossierEnLigneDto,
  OuvertureDto,
} from './candidature-en-ligne.service';

/** Délai après la dernière frappe avant d'enregistrer. */
const DELAI_ENREGISTREMENT_MS = 1000;

/** Page publique : choisir une formation, remplir son dossier, l'envoyer et suivre la décision (EF-ADM-02). */
@Component({
  selector: 'app-candidature-en-ligne',
  imports: [DatePipe, FormsModule, FeatherModule, ChampsDossierComponent, MentionDonneesComponent],
  templateUrl: './candidature-en-ligne.component.html',
  styleUrls: ['../universite.scss', './candidature-en-ligne.component.scss'],
})
export class CandidatureEnLigneComponent implements OnInit {
  accueil: AccueilCandidatureDto | null = null;
  campagne: CampagnePubliqueDto | null = null;
  ouverture: OuvertureDto | null = null;
  /** Vient d'être créé : le candidat doit noter son code avant de continuer. */
  nouvelAcces: AccesCandidatDto | null = null;
  acces: AccesCandidatDto = { numero: '', code: '' };
  suivi: DossierEnLigneDto | null = null;
  dossier: CandidatureSaisieDto = { ...DOSSIER_VIDE };
  chargement = true;
  enCours = false;
  etatSaisie: '' | 'en-attente' | 'enregistre' = '';
  erreur = '';
  readonly statuts = STATUTS_CANDIDATURE;
  readonly etatsPiece = ETATS_PIECE;
  universite = '';
  private readonly saisie = new Subject<void>();
  private readonly destroyRef = inject(DestroyRef);

  constructor(private service: CandidatureEnLigneService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.universite = this.route.snapshot.paramMap.get('universite') as string;
    this.service
      .accueil(this.universite)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({
        next: (a) => {
          this.accueil = a;
          this.reprendreSession();
        },
        error: (e: Error) => (this.erreur = e.message),
      });
    // L'un après l'autre : un enregistrement ancien ne doit pas arriver après un plus récent.
    this.saisie
      .pipe(
        debounceTime(DELAI_ENREGISTREMENT_MS),
        concatMap(() => this.enregistrer().pipe(catchError(() => EMPTY))),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe();
  }

  // --- Ouverture et reprise ---

  choisir(campagne: CampagnePubliqueDto): void {
    this.erreur = '';
    this.campagne = campagne;
    this.ouverture = { campagneId: campagne.id, nom: '', prenom: '', telephone: '', email: null };
  }

  ouvrir(): void {
    if (!this.ouverture) return;
    this.attendre(this.service.ouvrir(this.universite, { ...this.ouverture, email: this.ouverture.email || null })).subscribe((acces) => {
      this.ouverture = null;
      this.nouvelAcces = acces;
      this.memoriser(acces);
    });
  }

  reprendre(): void {
    this.attendre(this.service.dossier(this.universite, this.acces)).subscribe((d) => {
      this.memoriser(this.acces);
      this.nouvelAcces = null;
      this.afficher(d);
    });
  }

  quitter(): void {
    sessionStorage.removeItem(this.cle);
    this.acces = { numero: '', code: '' };
    this.suivi = null;
    this.etatSaisie = '';
    this.erreur = '';
  }

  // --- Dossier ---

  /** Appelé à chaque frappe ; une coupure ne fait perdre que le dernier champ. */
  modifie(): void {
    this.etatSaisie = 'en-attente';
    this.saisie.next();
  }

  deposer(piece: PieceDeposeeDto, champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    champ.value = '';
    // Les réponses du serveur ne touchent pas aux champs : le candidat est peut-être en train d'écrire.
    if (fichier) executer(this.service.deposer(this.universite, this.acces, piece.pieceId, fichier), (d) => (this.suivi = d));
  }

  envoyer(): void {
    executer(
      this.enregistrer().pipe(
        switchMap(() => confirmer('Envoyer votre dossier ?', 'Envoyer', 'Vous ne pourrez plus le modifier ensuite.')),
        switchMap(() => this.service.envoyer(this.universite, this.acces))
      ),
      (d) => this.afficher(d)
    );
  }

  get modifiable(): boolean {
    return this.suivi?.statut === 'BROUILLON';
  }

  /** Avant l'envoi, toute pièce se dépose ; après, seulement une pièce rejetée. */
  peutDeposer(piece: PieceDeposeeDto): boolean {
    return this.modifiable || (this.suivi?.statut === 'SOUMISE' && piece.etat === 'REJETEE');
  }

  private enregistrer(): Observable<DossierEnLigneDto> {
    return this.service.enregistrer(this.universite, this.acces, sansVides(this.dossier)).pipe(
      tap({
        next: (d) => {
          this.suivi = d;
          this.etatSaisie = 'enregistre';
          this.erreur = '';
        },
        error: (e: Error) => (this.erreur = e.message),
      })
    );
  }

  private afficher(d: DossierEnLigneDto): void {
    this.suivi = d;
    this.dossier = { ...d.dossier };
    this.campagne = null;
    this.erreur = '';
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

  // --- Session : gardée jusqu'à la fermeture de l'onglet seulement, l'ordinateur étant souvent partagé ---

  private get cle(): string {
    return `candidature:${this.universite}`;
  }

  private memoriser(acces: AccesCandidatDto): void {
    this.acces = { ...acces };
    sessionStorage.setItem(this.cle, JSON.stringify(acces));
  }

  private reprendreSession(): void {
    const memoire = sessionStorage.getItem(this.cle);
    if (memoire) {
      this.acces = JSON.parse(memoire) as AccesCandidatDto;
      this.reprendre();
    }
  }
}
