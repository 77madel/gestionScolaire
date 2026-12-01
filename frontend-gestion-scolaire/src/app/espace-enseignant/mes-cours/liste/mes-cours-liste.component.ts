import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import Swal from 'sweetalert2';
import {
  AuthService,
  EnseignantService,
  EnseignantDto,
  AnneeScolaireService,
  ClasseService,
  ClasseDto,
  MatiereService,
  MatiereDto,
  AffectationEnseignantService,
  AffectationEnseignantDto,
  CoursAdminService,
  CoursAdminDto,
} from '@core';

/** Gestion des cours (et de leurs fichiers) en self-service pour un compte ENSEIGNANT. */
@Component({
  selector: 'app-mes-cours-liste',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './mes-cours-liste.component.html',
  styleUrls: ['./mes-cours-liste.component.scss'],
})
export class MesCoursListeComponent implements OnInit {
  private enseignant: EnseignantDto | null = null;
  private anneeScolaireId = '';

  classes: ClasseDto[] = [];
  matieres: MatiereDto[] = [];
  affectations: AffectationEnseignantDto[] = [];
  cours: CoursAdminDto[] = [];

  chargement = true;
  erreur = '';

  afficherFormulaire = false;
  affectationIndex = '';
  titre = '';
  description = '';
  enregistrement = false;
  erreurFormulaire = '';

  constructor(
    private authService: AuthService,
    private enseignantService: EnseignantService,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private matiereService: MatiereService,
    private affectationEnseignantService: AffectationEnseignantService,
    private coursAdminService: CoursAdminService
  ) {}

  ngOnInit(): void {
    const session = this.authService.sessionValue;
    if (!session) return;

    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });

    this.enseignantService.findParUtilisateur(session.userId).subscribe({
      next: (enseignant) => {
        this.enseignant = enseignant;
        this.anneeScolaireService.findActive().subscribe({
          next: (annee) => {
            this.anneeScolaireId = annee.id;
            this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({ next: (p) => (this.classes = p.content) });
            this.affectationEnseignantService.findByEnseignant(enseignant.id, annee.id).subscribe({ next: (a) => (this.affectations = a) });
            this.charger();
          },
          error: () => {
            this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
            this.chargement = false;
          },
        });
      },
      error: () => {
        this.erreur = "Aucun profil enseignant n'est lié à votre compte.";
        this.chargement = false;
      },
    });
  }

  private charger(): void {
    if (!this.enseignant) return;
    this.chargement = true;
    this.coursAdminService.findByEnseignant(this.enseignant.id).subscribe({
      next: (c) => {
        this.cours = c;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger vos cours.';
        this.chargement = false;
      },
    });
  }

  nomClasse(classeId: string): string {
    return this.classes.find((c) => c.id === classeId)?.nom ?? '-';
  }

  libelleMatiere(matiereId: string): string {
    return this.matieres.find((m) => m.id === matiereId)?.libelle ?? '-';
  }

  ouvrirFormulaire(): void {
    this.afficherFormulaire = true;
    this.affectationIndex = '';
    this.titre = '';
    this.description = '';
    this.erreurFormulaire = '';
  }

  annulerFormulaire(): void {
    this.afficherFormulaire = false;
  }

  creerCours(): void {
    if (!this.enseignant || this.affectationIndex === '' || !this.titre.trim()) {
      this.erreurFormulaire = 'La classe/matière et le titre sont obligatoires.';
      return;
    }
    const affectation = this.affectations[Number(this.affectationIndex)];
    this.enregistrement = true;
    this.erreurFormulaire = '';

    this.coursAdminService.create({
      titre: this.titre.trim(),
      description: this.description.trim() || null,
      matiereId: affectation.matiereId,
      classeId: affectation.classeId,
      enseignantId: this.enseignant.id,
      anneeScolaireId: this.anneeScolaireId,
      actif: true,
    }).subscribe({
      next: (cree) => {
        this.cours = [cree, ...this.cours];
        this.enregistrement = false;
        this.afficherFormulaire = false;
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreurFormulaire = err?.message || 'La création a échoué.';
      },
    });
  }

  basculerActif(cours: CoursAdminDto): void {
    this.coursAdminService.update(cours.id, { ...cours, actif: !cours.actif }).subscribe({
      next: (maj) => {
        const index = this.cours.findIndex((c) => c.id === cours.id);
        if (index >= 0) this.cours[index] = maj;
      },
      error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La mise à jour a échoué.' }),
    });
  }

  supprimer(cours: CoursAdminDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer le cours "${cours.titre}" ?`,
      text: 'Les chapitres et fichiers associés seront également supprimés.',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.coursAdminService.delete(cours.id).subscribe({
        next: () => (this.cours = this.cours.filter((c) => c.id !== cours.id)),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
