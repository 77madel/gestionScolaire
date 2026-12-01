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
  DevoirService,
  DevoirDto,
  DevoirSoumissionService,
  DevoirSoumissionDto,
  StatutSoumission,
} from '@core';

interface LigneSoumission {
  soumission: DevoirSoumissionDto;
  afficherCorrection: boolean;
  note: number | null;
  appreciation: string;
  fichier: File | null;
  enregistrement: boolean;
  erreur: string;
}

/** Gestion des devoirs (et de leur correction) en self-service pour un compte ENSEIGNANT. */
@Component({
  selector: 'app-devoirs-enseignant',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './devoirs-enseignant.component.html',
  styleUrls: ['./devoirs-enseignant.component.scss'],
})
export class DevoirsEnseignantComponent implements OnInit {
  readonly StatutSoumission = StatutSoumission;

  private enseignant: EnseignantDto | null = null;
  private anneeScolaireId = '';

  classes: ClasseDto[] = [];
  matieres: MatiereDto[] = [];
  affectations: AffectationEnseignantDto[] = [];
  devoirs: DevoirDto[] = [];

  chargement = true;
  erreur = '';

  afficherFormulaire = false;
  affectationIndex = '';
  titre = '';
  consignes = '';
  dateLimite = '';
  fichierConsigne: File | null = null;
  enregistrement = false;
  erreurFormulaire = '';

  devoirOuvertId: string | null = null;
  chargementSoumissions = false;
  lignesSoumissions: LigneSoumission[] = [];

  constructor(
    private authService: AuthService,
    private enseignantService: EnseignantService,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private matiereService: MatiereService,
    private affectationEnseignantService: AffectationEnseignantService,
    private devoirService: DevoirService,
    private devoirSoumissionService: DevoirSoumissionService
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
    this.devoirService.findByEnseignant(this.enseignant.id).subscribe({
      next: (d) => {
        this.devoirs = d;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger vos devoirs.';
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
    this.consignes = '';
    this.dateLimite = '';
    this.fichierConsigne = null;
    this.erreurFormulaire = '';
  }

  annulerFormulaire(): void {
    this.afficherFormulaire = false;
  }

  fichierConsigneSelectionne(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.fichierConsigne = input.files?.[0] ?? null;
  }

  creerDevoir(): void {
    if (!this.enseignant || this.affectationIndex === '' || !this.titre.trim()) {
      this.erreurFormulaire = 'La classe/matière et le titre sont obligatoires.';
      return;
    }
    const affectation = this.affectations[Number(this.affectationIndex)];
    this.enregistrement = true;
    this.erreurFormulaire = '';

    this.devoirService.create({
      titre: this.titre.trim(),
      consignes: this.consignes.trim() || undefined,
      matiereId: affectation.matiereId,
      classeId: affectation.classeId,
      enseignantId: this.enseignant.id,
      anneeScolaireId: this.anneeScolaireId,
      dateLimite: this.dateLimite || undefined,
      fichier: this.fichierConsigne ?? undefined,
    }).subscribe({
      next: (cree) => {
        this.devoirs = [cree, ...this.devoirs];
        this.enregistrement = false;
        this.afficherFormulaire = false;
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreurFormulaire = err?.message || 'La création a échoué.';
      },
    });
  }

  supprimer(devoir: DevoirDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer le devoir "${devoir.titre}" ?`,
      text: 'Les soumissions des élèves seront également supprimées.',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.devoirService.delete(devoir.id).subscribe({
        next: () => {
          this.devoirs = this.devoirs.filter((d) => d.id !== devoir.id);
          if (this.devoirOuvertId === devoir.id) this.devoirOuvertId = null;
        },
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }

  basculerDevoir(devoir: DevoirDto): void {
    if (this.devoirOuvertId === devoir.id) {
      this.devoirOuvertId = null;
      return;
    }
    this.devoirOuvertId = devoir.id;
    this.chargementSoumissions = true;
    this.lignesSoumissions = [];
    this.devoirSoumissionService.findByDevoir(devoir.id).subscribe({
      next: (soumissions) => {
        this.lignesSoumissions = soumissions.map((s) => this.ligneVide(s));
        this.chargementSoumissions = false;
      },
      error: () => {
        this.chargementSoumissions = false;
      },
    });
  }

  private ligneVide(soumission: DevoirSoumissionDto): LigneSoumission {
    return {
      soumission,
      afficherCorrection: false,
      note: soumission.note,
      appreciation: soumission.appreciation ?? '',
      fichier: null,
      enregistrement: false,
      erreur: '',
    };
  }

  basculerCorrection(ligne: LigneSoumission): void {
    ligne.afficherCorrection = !ligne.afficherCorrection;
    ligne.erreur = '';
  }

  fichierCorrigeSelectionne(event: Event, ligne: LigneSoumission): void {
    const input = event.target as HTMLInputElement;
    ligne.fichier = input.files?.[0] ?? null;
  }

  corriger(ligne: LigneSoumission): void {
    ligne.enregistrement = true;
    ligne.erreur = '';
    this.devoirSoumissionService.corriger(ligne.soumission.id, ligne.note, ligne.appreciation, ligne.fichier ?? undefined).subscribe({
      next: (maj) => {
        ligne.soumission = maj;
        ligne.enregistrement = false;
        ligne.afficherCorrection = false;
        ligne.fichier = null;
      },
      error: (err) => {
        ligne.enregistrement = false;
        ligne.erreur = err?.message || 'La correction a échoué.';
      },
    });
  }

  initiales(nomComplet: string): string {
    return nomComplet
      .split(' ')
      .filter((partie) => partie.length > 0)
      .map((partie) => partie[0].toUpperCase())
      .slice(0, 2)
      .join('');
  }

  voirReponse(soumission: DevoirSoumissionDto): void {
    this.devoirSoumissionService.voirReponse(soumission);
  }

  telechargerReponse(soumission: DevoirSoumissionDto): void {
    this.devoirSoumissionService.telechargerReponse(soumission);
  }
}
