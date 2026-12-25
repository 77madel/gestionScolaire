import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, of, switchMap } from 'rxjs';
import { bornesNaissance } from '../bornes-dates';
import { confirmer, demanderTexte, executer } from '../confirmation';
import {
  CandidatureDto,
  CandidatureSaisieDto,
  DecisionDto,
  DoublonDto,
  ETATS_PIECE,
  LIBELLES_LIEN_GARANT,
  LienGarant,
  PieceDeposeeDto,
  STATUTS_CANDIDATURE,
} from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';

/** Rien n'est présélectionné : une valeur sensible non saisie doit rester vide (PR-06). */
const DOSSIER_VIDE: CandidatureSaisieDto = {
  nom: '', prenom: '', dateNaissance: null, lieuNaissance: null, sexe: null, nationalite: null, telephone: null, email: null,
  adresse: null, garantNom: null, garantLien: null, garantTelephone: null, diplome: null, diplomeNumero: null, diplomeSerie: null,
  diplomeAnnee: null, diplomeMention: null, diplomeMoyenne: null, matriculeExistant: null,
};

/** Dossier d'un candidat : saisie, pièces, décision, puis inscription. */
@Component({
  selector: 'app-candidature',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './candidature.component.html',
  styleUrls: ['../universite.scss'],
})
export class CandidatureComponent implements OnInit {
  campagneId = '';
  candidature: CandidatureDto | null = null;
  dossier: CandidatureSaisieDto = { ...DOSSIER_VIDE };
  decision: DecisionDto | null = null;
  chargement = false;
  enregistrement = false;
  enregistre = false;
  erreur = '';
  readonly statuts = STATUTS_CANDIDATURE;
  readonly etatsPiece = ETATS_PIECE;
  readonly liens = LIBELLES_LIEN_GARANT;
  readonly codesLien = Object.keys(LIBELLES_LIEN_GARANT) as LienGarant[];
  readonly naissance = bornesNaissance();
  readonly anneeCourante = new Date().getFullYear();

  constructor(readonly scolarite: ScolariteService, private route: ActivatedRoute, private router: Router) {}

  ngOnInit(): void {
    this.campagneId = this.route.snapshot.paramMap.get('campagneId') ?? '';
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.chargement = true;
      this.scolarite
        .candidature(id)
        .pipe(finalize(() => (this.chargement = false)))
        .subscribe({ next: (c) => this.afficher(c), error: (e: Error) => (this.erreur = e.message) });
    }
  }

  get modifiable(): boolean {
    return this.scolarite.peutGerer && (!this.candidature || this.candidature.statut === 'BROUILLON' || this.candidature.statut === 'SOUMISE');
  }

  get peutDecider(): boolean {
    return this.scolarite.peutDecider && !!this.candidature && this.candidature.statut !== 'BROUILLON' && !this.candidature.inscriptionId;
  }

  enregistrer(): void {
    const c = this.candidature;
    const dossier = this.nettoyer();
    const action = c
      ? this.scolarite.modifierCandidature(c.id, dossier)
      : this.apresDoublons(this.scolarite.doublons(this.campagneId, dossier, null), 'Créer quand même').pipe(
          switchMap(() => this.scolarite.creerCandidature(this.campagneId, dossier))
        );
    this.enregistrement = true;
    this.erreur = '';
    action.pipe(finalize(() => (this.enregistrement = false))).subscribe({
      next: (r) => {
        if (c) {
          this.afficher(r);
          this.enregistre = true;
        } else {
          this.router.navigate(['/universite/candidatures', r.id]);
        }
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  soumettre(c: CandidatureDto): void {
    executer(
      this.apresDoublons(this.scolarite.doublons(this.campagneId, c.dossier, c.id), 'Envoyer quand même').pipe(
        switchMap(() => this.scolarite.soumettreCandidature(c.id))
      ),
      (r) => this.afficher(r)
    );
  }

  supprimer(c: CandidatureDto): void {
    executer(confirmer('Supprimer ce brouillon ?', 'Supprimer').pipe(switchMap(() => this.scolarite.supprimerCandidature(c.id))), () =>
      this.router.navigate(['/universite/admissions', this.campagneId])
    );
  }

  // --- Pièces ---

  deposer(c: CandidatureDto, piece: PieceDeposeeDto, champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    champ.value = '';
    if (fichier) executer(this.scolarite.deposerPiece(c.id, piece.pieceId, fichier), (r) => this.majPieces(r));
  }

  accepter(c: CandidatureDto, piece: PieceDeposeeDto): void {
    executer(this.scolarite.controlerPiece(c.id, piece.pieceId, true, null), (r) => this.majPieces(r));
  }

  rejeter(c: CandidatureDto, piece: PieceDeposeeDto): void {
    executer(
      demanderTexte(`Pourquoi rejeter « ${piece.intitule} » ?`, 'Rejeter', 500, 'Ex. document illisible').pipe(
        switchMap((motif) => this.scolarite.controlerPiece(c.id, piece.pieceId, false, motif))
      ),
      (r) => this.majPieces(r)
    );
  }

  // --- Décision ---

  ouvrirDecision(decision: DecisionDto['decision']): void {
    this.erreur = '';
    this.decision = { decision, motif: null, equivalence: null, creditsReconnus: null };
  }

  decider(c: CandidatureDto): void {
    if (!this.decision) return;
    executer(this.scolarite.decider(c.id, this.decision), (r) => this.afficher(r));
  }

  inscrire(c: CandidatureDto): void {
    // Un autre dossier du même candidat ne gêne pas : seul un étudiant au même nom risque un second matricule.
    const homonymes = this.scolarite
      .doublons(this.campagneId, c.dossier, c.id)
      .pipe(switchMap((liste) => of(liste.filter((d) => d.origine === 'ETUDIANT'))));
    executer(
      this.apresDoublons(homonymes, 'Créer un nouvel étudiant').pipe(switchMap(() => this.scolarite.inscrireAdmis(c.id))),
      (i) => this.router.navigate(['/universite/inscriptions', i.id])
    );
  }

  /** N'émet que si aucun doublon n'est trouvé, ou si l'agent confirme après les avoir vus. */
  private apresDoublons(recherche: Observable<DoublonDto[]>, bouton: string): Observable<unknown> {
    return recherche.pipe(
      switchMap((doublons) =>
        doublons.length
          ? confirmer('Ce dossier ressemble à un autre', bouton,
              doublons.map((d) => `${d.origine === 'ETUDIANT' ? 'Étudiant' : 'Candidature'} ${d.reference} : ${d.prenom} ${d.nom}`).join(' ; '))
          : of(undefined)
      )
    );
  }

  private nettoyer(): CandidatureSaisieDto {
    return Object.fromEntries(Object.entries(this.dossier).map(([cle, valeur]) => [cle, valeur === '' ? null : valeur])) as unknown as CandidatureSaisieDto;
  }

  /** Les pièces changent sans toucher à une saisie en cours dans le formulaire. */
  private majPieces(c: CandidatureDto): void {
    this.candidature = c;
  }

  private afficher(c: CandidatureDto): void {
    this.candidature = c;
    this.campagneId = c.campagne.id;
    this.dossier = { ...c.dossier };
    this.decision = null;
    this.enregistre = false;
  }
}
