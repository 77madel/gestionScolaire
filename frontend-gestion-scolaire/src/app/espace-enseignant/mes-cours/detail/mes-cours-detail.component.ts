import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import Swal from 'sweetalert2';
import {
  CoursService,
  CoursAdminService,
  CoursAdminDto,
  ChapitreService,
  ChapitreCrudDto,
  SupportService,
  SupportDto,
  TypeSupport,
  ClasseService,
  MatiereService,
} from '@core';

interface LigneChapitre {
  chapitre: ChapitreCrudDto;
  supports: SupportDto[];
  chargementSupports: boolean;
  afficherAjout: boolean;
  nouveauTitre: string;
  nouveauType: TypeSupport;
  nouveauFichier: File | null;
  nouvelleUrl: string;
  ajoutEnCours: boolean;
  erreurAjout: string;
}

/** Gestion des chapitres et fichiers d'un cours, en self-service pour un compte ENSEIGNANT. */
@Component({
  selector: 'app-mes-cours-detail',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './mes-cours-detail.component.html',
  styleUrls: ['./mes-cours-detail.component.scss'],
})
export class MesCoursDetailComponent implements OnInit {
  readonly TypeSupport = TypeSupport;
  readonly typesSupport = Object.values(TypeSupport);

  cours: CoursAdminDto | null = null;
  nomClasse = '';
  libelleMatiere = '';
  lignes: LigneChapitre[] = [];

  chargement = true;
  erreur = '';

  nouveauChapitreTitre = '';
  ajoutChapitreEnCours = false;

  constructor(
    private route: ActivatedRoute,
    private coursAdminService: CoursAdminService,
    private chapitreService: ChapitreService,
    private supportService: SupportService,
    private coursService: CoursService,
    private classeService: ClasseService,
    private matiereService: MatiereService
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;

    this.coursAdminService.findById(id).subscribe({
      next: (cours) => {
        this.cours = cours;
        this.classeService.findById(cours.classeId).subscribe({ next: (c) => (this.nomClasse = c.nom) });
        this.matiereService.findById(cours.matiereId).subscribe({ next: (m) => (this.libelleMatiere = m.libelle) });
        this.chargerChapitres(id);
      },
      error: () => {
        this.erreur = "Impossible de charger ce cours.";
        this.chargement = false;
      },
    });
  }

  private chargerChapitres(coursId: string): void {
    this.chapitreService.findByCours(coursId).subscribe({
      next: (chapitres) => {
        this.lignes = chapitres.map((chapitre) => this.ligneVide(chapitre));
        this.chargement = false;
        this.lignes.forEach((ligne) => this.chargerSupports(ligne));
      },
      error: () => {
        this.erreur = 'Impossible de charger les chapitres.';
        this.chargement = false;
      },
    });
  }

  private ligneVide(chapitre: ChapitreCrudDto): LigneChapitre {
    return {
      chapitre,
      supports: [],
      chargementSupports: true,
      afficherAjout: false,
      nouveauTitre: '',
      nouveauType: TypeSupport.PDF,
      nouveauFichier: null,
      nouvelleUrl: '',
      ajoutEnCours: false,
      erreurAjout: '',
    };
  }

  private chargerSupports(ligne: LigneChapitre): void {
    ligne.chargementSupports = true;
    this.supportService.findByChapitre(ligne.chapitre.id).subscribe({
      next: (supports) => {
        ligne.supports = supports;
        ligne.chargementSupports = false;
      },
      error: () => {
        ligne.chargementSupports = false;
      },
    });
  }

  ajouterChapitre(): void {
    if (!this.cours || !this.nouveauChapitreTitre.trim()) return;
    this.ajoutChapitreEnCours = true;
    this.chapitreService.create({
      titre: this.nouveauChapitreTitre.trim(),
      ordre: this.lignes.length + 1,
      coursId: this.cours.id,
      chapitreParentId: null,
    }).subscribe({
      next: (chapitre) => {
        this.lignes = [...this.lignes, this.ligneVide(chapitre)];
        this.nouveauChapitreTitre = '';
        this.ajoutChapitreEnCours = false;
      },
      error: (err) => {
        this.ajoutChapitreEnCours = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'ajout du chapitre a échoué." });
      },
    });
  }

  supprimerChapitre(ligne: LigneChapitre): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer le chapitre "${ligne.chapitre.titre}" ?`,
      text: 'Les fichiers de ce chapitre seront également supprimés.',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.chapitreService.delete(ligne.chapitre.id).subscribe({
        next: () => (this.lignes = this.lignes.filter((l) => l.chapitre.id !== ligne.chapitre.id)),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }

  basculerAjoutSupport(ligne: LigneChapitre): void {
    ligne.afficherAjout = !ligne.afficherAjout;
    ligne.nouveauTitre = '';
    ligne.nouveauType = TypeSupport.PDF;
    ligne.nouveauFichier = null;
    ligne.nouvelleUrl = '';
    ligne.erreurAjout = '';
  }

  fichierSelectionne(event: Event, ligne: LigneChapitre): void {
    const input = event.target as HTMLInputElement;
    ligne.nouveauFichier = input.files?.[0] ?? null;
  }

  ajouterSupport(ligne: LigneChapitre): void {
    if (!ligne.nouveauTitre.trim()) {
      ligne.erreurAjout = 'Le titre est obligatoire.';
      return;
    }
    const estLien = ligne.nouveauType === TypeSupport.LIEN;
    if (estLien && !ligne.nouvelleUrl.trim()) {
      ligne.erreurAjout = "L'URL est obligatoire pour un lien.";
      return;
    }
    if (!estLien && !ligne.nouveauFichier) {
      ligne.erreurAjout = 'Un fichier est obligatoire.';
      return;
    }

    ligne.ajoutEnCours = true;
    ligne.erreurAjout = '';
    this.supportService.ajouter({
      chapitreId: ligne.chapitre.id,
      titre: ligne.nouveauTitre.trim(),
      type: ligne.nouveauType,
      fichier: estLien ? undefined : ligne.nouveauFichier ?? undefined,
      url: estLien ? ligne.nouvelleUrl.trim() : undefined,
      ordre: ligne.supports.length + 1,
    }).subscribe({
      next: (support) => {
        ligne.supports = [...ligne.supports, support];
        ligne.ajoutEnCours = false;
        this.basculerAjoutSupport(ligne);
      },
      error: (err) => {
        ligne.ajoutEnCours = false;
        ligne.erreurAjout = err?.message || "L'ajout du fichier a échoué.";
      },
    });
  }

  supprimerSupport(ligne: LigneChapitre, support: SupportDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer "${support.titre}" ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.supportService.delete(support.id).subscribe({
        next: () => (ligne.supports = ligne.supports.filter((s) => s.id !== support.id)),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }

  voirSupport(support: SupportDto): void {
    this.coursService.voirSupport(support);
  }

  telechargerSupport(support: SupportDto): void {
    this.coursService.ouvrirSupport(support);
  }

  iconeType(type: TypeSupport): string {
    switch (type) {
      case TypeSupport.PDF: return 'file-text';
      case TypeSupport.VIDEO: return 'video';
      case TypeSupport.LIEN: return 'link';
      case TypeSupport.EXERCICE: return 'edit-3';
      default: return 'file';
    }
  }

  libelleType(type: TypeSupport): string {
    switch (type) {
      case TypeSupport.PDF: return 'PDF';
      case TypeSupport.VIDEO: return 'Vidéo';
      case TypeSupport.LIEN: return 'Lien';
      case TypeSupport.DOCUMENT: return 'Document';
      case TypeSupport.EXERCICE: return 'Exercice';
      default: return type;
    }
  }
}
