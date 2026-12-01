import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AuthService,
  EleveService,
  EleveDto,
  TuteurService,
  TuteurDto,
  InscriptionService,
  AnneeScolaireService,
  ClasseService,
  Role,
} from '@core';

/** Dossier personnel en self-service (ÉLÈVE ou PARENT) - cf. COM-03. */
@Component({
  selector: 'app-dossier',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './dossier.component.html',
  styleUrls: ['./dossier.component.scss'],
})
export class DossierComponent implements OnInit {
  estParent = false;
  enfants: TuteurDto[] = [];
  eleveId = '';
  eleve: EleveDto | null = null;
  classeNom = '';

  chargement = true;
  erreur = '';

  constructor(
    private authService: AuthService,
    private eleveService: EleveService,
    private tuteurService: TuteurService,
    private inscriptionService: InscriptionService,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService
  ) {}

  ngOnInit(): void {
    this.estParent = this.authService.sessionValue?.role === Role.PARENT;
    if (this.estParent) {
      this.tuteurService.moi().subscribe({
        next: (enfants) => {
          this.enfants = enfants;
          if (enfants.length) {
            this.selectionnerEnfant(enfants[0].eleveId);
          } else {
            this.chargement = false;
            this.erreur = "Aucun dossier élève n'est rattaché à ce compte.";
          }
        },
        error: () => {
          this.chargement = false;
          this.erreur = 'Impossible de charger vos enfants.';
        },
      });
    } else {
      this.eleveService.moi().subscribe({
        next: (eleve) => this.chargerPourEleve(eleve),
        error: () => {
          this.chargement = false;
          this.erreur = "Aucun dossier élève n'est rattaché à ce compte.";
        },
      });
    }
  }

  selectionnerEnfant(eleveId: string): void {
    this.chargement = true;
    this.erreur = '';
    this.eleveService.findById(eleveId).subscribe({
      next: (eleve) => this.chargerPourEleve(eleve),
      error: () => {
        this.chargement = false;
        this.erreur = "Impossible de charger le dossier de l'élève.";
      },
    });
  }

  private chargerPourEleve(eleve: EleveDto): void {
    this.eleve = eleve;
    this.eleveId = eleve.id;
    this.classeNom = '';
    this.chargement = false;

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.inscriptionService.historiqueEleve(this.eleveId, { size: 50 }).subscribe({
          next: (page) => {
            const inscriptionActive = page.content.find((i) => i.anneeScolaireId === annee.id);
            if (!inscriptionActive) return;
            this.classeService.findById(inscriptionActive.classeId).subscribe({ next: (c) => (this.classeNom = c.nom) });
          },
        });
      },
    });
  }

  initiales(): string {
    return `${this.eleve?.prenom?.[0] ?? ''}${this.eleve?.nom?.[0] ?? ''}`.toUpperCase();
  }

  badgeStatut(): string {
    switch (this.eleve?.statutScolarite) {
      case 'ACTIF': return 'vert';
      case 'SORTI': return 'gris';
      case 'REDOUBLANT': return 'orange';
      default: return 'bleu';
    }
  }
}
