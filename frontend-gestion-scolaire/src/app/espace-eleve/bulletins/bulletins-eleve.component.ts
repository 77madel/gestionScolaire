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
  BulletinService,
  BulletinDto,
  Role,
} from '@core';

/** Bulletins en self-service (ÉLÈVE ou PARENT) - cf. COM-03. */
@Component({
  selector: 'app-bulletins-eleve',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './bulletins-eleve.component.html',
  styleUrls: ['./bulletins-eleve.component.scss'],
})
export class BulletinsEleveComponent implements OnInit {
  estParent = false;
  enfants: TuteurDto[] = [];
  eleveId = '';
  eleve: EleveDto | null = null;

  chargement = true;
  erreur = '';

  bulletins: BulletinDto[] = [];

  constructor(
    private authService: AuthService,
    private eleveService: EleveService,
    private tuteurService: TuteurService,
    private bulletinService: BulletinService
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
    this.bulletins = [];
    this.chargement = false;

    this.bulletinService.findByEleve(this.eleveId, { size: 20 }).subscribe({
      next: (page) => (this.bulletins = page.content),
    });
  }

  telechargerBulletin(bulletin: BulletinDto): void {
    this.bulletinService.telecharger(bulletin.id, `bulletin-${this.eleve?.matricule ?? bulletin.id}.pdf`);
  }
}
