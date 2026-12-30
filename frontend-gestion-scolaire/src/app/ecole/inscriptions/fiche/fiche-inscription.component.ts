import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { catchError, finalize, forkJoin, of, switchMap } from 'rxjs';
import {
  AnneeScolaireDto,
  AnneeScolaireService,
  ClasseDto,
  ClasseService,
  EleveDto,
  EleveService,
  EtablissementDto,
  EtablissementService,
  InscriptionDto,
  InscriptionService,
  NiveauDto,
  NiveauService,
  PieceJustificativeDto,
  PieceJustificativeService,
  TuteurDto,
  TuteurService,
  DossierInscriptionDto,
  ORIGINES_INSCRIPTION,
  PIECES,
  STATUTS_DOSSIER,
  STATUTS_PIECE,
  TYPES_INSCRIPTION,
  TypePieceJustificative,
  confirmer,
  demanderTexte,
  executer,
  montrerDocument,
  naissance,
} from '@core';
import { ChoixFichierComponent } from '../../partage/choix-fichier.component';
import { DossierInscriptionComponent } from '../dossier-inscription.component';

/** Fiche d'inscription complète d'un élève (identité, scolarité, tuteurs, pièces) - imprimable. */
@Component({
  selector: 'app-fiche-inscription',
  imports: [CommonModule, FormsModule, RouterLink, ChoixFichierComponent, DossierInscriptionComponent],
  templateUrl: './fiche-inscription.component.html',
  styleUrls: ['../../_ui-ecole.scss', './fiche-inscription.component.scss'],
})
export class FicheInscriptionComponent implements OnInit, OnDestroy {
  ongletActif: 'fiche' | 'pieces' = 'fiche';

  inscription: InscriptionDto | null = null;
  eleve: EleveDto | null = null;
  classe: ClasseDto | null = null;
  niveau: NiveauDto | null = null;
  anneeScolaire: AnneeScolaireDto | null = null;
  etablissement: EtablissementDto | null = null;
  tuteurs: TuteurDto[] = [];
  photoUrl: string | null = null;
  logoUrl: string | null = null;

  chargement = true;
  erreur = '';
  dateEdition = new Date();

  // --- Pièces justificatives ---
  dossier: DossierInscriptionDto | null = null;
  pieces: PieceJustificativeDto[] = [];
  autreType = TypePieceJustificative.AUTRE;
  envoi = false;
  readonly types = TYPES_INSCRIPTION;
  readonly origines = ORIGINES_INSCRIPTION;
  readonly statuts = STATUTS_DOSSIER;
  readonly libelles = PIECES;
  readonly statutsPiece = STATUTS_PIECE;
  readonly toutesPieces = Object.values(TypePieceJustificative);
  readonly naissance = naissance;

  constructor(
    private route: ActivatedRoute,
    private inscriptionService: InscriptionService,
    private eleveService: EleveService,
    private classeService: ClasseService,
    private niveauService: NiveauService,
    private anneeScolaireService: AnneeScolaireService,
    private etablissementService: EtablissementService,
    private tuteurService: TuteurService,
    private pieceService: PieceJustificativeService,
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) {
      this.erreur = 'Inscription introuvable.';
      this.chargement = false;
      return;
    }

    this.inscriptionService
      .findById(id)
      .pipe(
        switchMap((inscription) => {
          this.inscription = inscription;
          this.chargerPieces();
          this.chargerDossier();
          return forkJoin({
            eleve: this.eleveService.findById(inscription.eleveId),
            classe: this.classeService.findById(inscription.classeId),
            annee: this.anneeScolaireService.findById(inscription.anneeScolaireId),
            etablissement: this.etablissementService.getConfiguration().pipe(catchError(() => of(null))),
            tuteurs: this.tuteurService.findByEleve(inscription.eleveId).pipe(catchError(() => of([]))),
          });
        }),
        switchMap(({ eleve, classe, annee, etablissement, tuteurs }) => {
          this.eleve = eleve;
          this.classe = classe;
          this.anneeScolaire = annee;
          this.etablissement = etablissement;
          this.tuteurs = tuteurs;
          return this.niveauService.findById(classe.niveauId).pipe(catchError(() => of(null)));
        }),
      )
      .subscribe({
        next: (niveau) => {
          this.niveau = niveau;
          this.chargement = false;
          if (this.eleve?.photo) {
            this.eleveService.obtenirPhoto(this.eleve.id).subscribe({
              next: (blob) => (this.photoUrl = URL.createObjectURL(blob)),
              error: () => {},
            });
          }
          if (this.etablissement?.logo) {
            this.etablissementService.obtenirLogo(this.etablissement.id).subscribe({
              next: (blob) => (this.logoUrl = URL.createObjectURL(blob)),
              error: () => {},
            });
          }
        },
        error: () => {
          this.erreur = 'Impossible de charger les informations de la fiche.';
          this.chargement = false;
        },
      });
  }

  ngOnDestroy(): void {
    if (this.photoUrl) URL.revokeObjectURL(this.photoUrl);
    if (this.logoUrl) URL.revokeObjectURL(this.logoUrl);
  }

  verOnglet(onglet: 'fiche' | 'pieces'): void {
    this.ongletActif = onglet;
  }

  /** L'onglet "Pièces" n'est pas imprimable : on bascule sur la fiche avant de lancer l'impression. */
  imprimer(): void {
    this.ongletActif = 'fiche';
    setTimeout(() => window.print(), 0);
  }

  chargerDossier(): void {
    if (!this.inscription) return;
    // Un enseignant voit la fiche, pas la file de la direction : sans dossier, le bandeau n'apparaît pas.
    this.inscriptionService.dossier(this.inscription.id).subscribe({
      next: (d) => {
        this.dossier = d;
        if (this.inscription) this.inscription = { ...this.inscription, statut: d.statut, motifStatut: d.motif };
      },
      error: () => (this.dossier = null),
    });
  }

  // ---------- Pièces justificatives ----------

  chargerPieces(): void {
    if (!this.inscription) return;
    this.pieceService.findByInscription(this.inscription.id).subscribe({
      next: (pieces) => (this.pieces = pieces),
      error: () => {},
    });
  }

  joindre(type: TypePieceJustificative, fichier: File): void {
    if (!this.inscription) return;
    this.envoi = true;
    executer(this.pieceService.uploader(this.inscription.id, type, fichier).pipe(finalize(() => (this.envoi = false))), () => this.actualiser());
  }

  accepterPiece(p: PieceJustificativeDto): void {
    executer(this.pieceService.controler(p.id, 'ACCEPTEE'), () => this.actualiser());
  }

  refuserPiece(p: PieceJustificativeDto): void {
    executer(demanderTexte('Pourquoi refuser cette pièce ?', 'Refuser', 255, 'Ex. Illisible').pipe(switchMap((m) => this.pieceService.controler(p.id, 'REFUSEE', m))), () => this.actualiser());
  }

  voirPiece(p: PieceJustificativeDto): void {
    executer(this.pieceService.previsualiser(p.id), (contenu) => montrerDocument(contenu, p.nomFichierOriginal));
  }

  supprimerPiece(p: PieceJustificativeDto): void {
    executer(confirmer('Supprimer ce document ?', 'Supprimer', p.nomFichierOriginal).pipe(switchMap(() => this.pieceService.delete(p.id))), () => this.actualiser());
  }

  private actualiser(): void {
    this.chargerPieces();
    this.chargerDossier();
  }
}
