import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { catchError, forkJoin, of, switchMap } from 'rxjs';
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
  TypeInscription,
  TypePieceJustificative,
} from '@core';
import Swal from 'sweetalert2';

/** Fiche d'inscription complète d'un élève (identité, scolarité, tuteurs, pièces) - imprimable. */
@Component({
  selector: 'app-fiche-inscription',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './fiche-inscription.component.html',
  styleUrls: ['./fiche-inscription.component.scss'],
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
  readonly TypePieceJustificative = TypePieceJustificative;
  pieces: PieceJustificativeDto[] = [];
  typeSelectionne: TypePieceJustificative = TypePieceJustificative.EXTRAIT_NAISSANCE;
  fichierSelectionne: File | null = null;
  uploadEnCours = false;
  uploadErreur = '';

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

  libelleType(type: TypeInscription): string {
    switch (type) {
      case TypeInscription.NOUVELLE: return 'Nouvelle inscription';
      case TypeInscription.REINSCRIPTION: return 'Réinscription';
      case TypeInscription.REDOUBLEMENT: return 'Redoublement';
      default: return type;
    }
  }

  // ---------- Pièces justificatives ----------

  libelleTypePiece(type: TypePieceJustificative): string {
    switch (type) {
      case TypePieceJustificative.EXTRAIT_NAISSANCE: return 'Extrait de naissance';
      case TypePieceJustificative.BULLETIN_ANTERIEUR: return 'Bulletin antérieur';
      case TypePieceJustificative.CERTIFICAT_SCOLARITE: return 'Certificat de scolarité';
      default: return 'Autre';
    }
  }

  chargerPieces(): void {
    if (!this.inscription) return;
    this.pieceService.findByInscription(this.inscription.id).subscribe({
      next: (pieces) => (this.pieces = pieces),
      error: () => {},
    });
  }

  onFichierSelectionne(event: Event): void {
    const input = event.target as HTMLInputElement;
    const fichier = input.files?.[0] ?? null;
    this.uploadErreur = '';
    // Même limite que PieceJustificativeServiceImpl.TAILLE_MAX : feedback immédiat sans aller-retour serveur.
    if (fichier && fichier.size > 5 * 1024 * 1024) {
      this.uploadErreur = 'Le fichier dépasse la taille maximale autorisée (5 Mo).';
      this.fichierSelectionne = null;
      input.value = '';
      return;
    }
    this.fichierSelectionne = fichier;
  }

  uploaderPiece(): void {
    if (!this.inscription || !this.fichierSelectionne) return;
    this.uploadEnCours = true;
    this.uploadErreur = '';
    this.pieceService.uploader(this.inscription.id, this.typeSelectionne, this.fichierSelectionne).subscribe({
      next: () => {
        this.uploadEnCours = false;
        this.fichierSelectionne = null;
        this.chargerPieces();
        Swal.fire({ icon: 'success', title: 'Document ajouté', timer: 1500, showConfirmButton: false });
      },
      error: (err) => {
        this.uploadEnCours = false;
        this.uploadErreur = err?.message || "Échec de l'envoi du document.";
      },
    });
  }

  voirPiece(piece: PieceJustificativeDto): void {
    this.pieceService.previsualiser(piece.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        Swal.fire({
          title: piece.nomFichierOriginal,
          html: `<iframe src="${url}" style="width:100%;height:65vh;border:0"></iframe>`,
          width: 640,
          showCancelButton: true,
          confirmButtonText: 'Télécharger',
          cancelButtonText: 'Fermer',
          didClose: () => window.URL.revokeObjectURL(url),
        }).then((result) => {
          if (!result.isConfirmed) return;
          const lien = document.createElement('a');
          lien.href = url;
          lien.download = piece.nomFichierOriginal;
          lien.click();
        });
      },
      error: () => {
        Swal.fire({ icon: 'error', title: 'Erreur', text: 'Impossible de charger le document.' });
      },
    });
  }

  supprimerPiece(piece: PieceJustificativeDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer ce document ?',
      text: piece.nomFichierOriginal,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.pieceService.delete(piece.id).subscribe({
        next: () => this.chargerPieces(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
