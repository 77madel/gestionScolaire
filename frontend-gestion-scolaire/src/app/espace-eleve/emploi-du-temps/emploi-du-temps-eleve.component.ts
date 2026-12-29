import { Component, OnInit } from '@angular/core';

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
  CreneauEdtService,
  CreneauEdtDto,
  MatiereService,
  MatiereDto,
  EnseignantService,
  EnseignantDto,
  SalleService,
  SalleDto,
  Role,
  JourSemaine,
} from '@core';

import { ChangementsCoursComponent } from '../../ecole/partage/changements-cours.component';

const JOURS_ORDONNES: JourSemaine[] = [
  JourSemaine.LUNDI,
  JourSemaine.MARDI,
  JourSemaine.MERCREDI,
  JourSemaine.JEUDI,
  JourSemaine.VENDREDI,
  JourSemaine.SAMEDI,
];

/** Emploi du temps en self-service (ÉLÈVE ou PARENT) - cf. COM-03. */
@Component({
  selector: 'app-emploi-du-temps-eleve',
  standalone: true,
  imports: [FormsModule, RouterLink, FeatherModule, ChangementsCoursComponent],
  templateUrl: './emploi-du-temps-eleve.component.html',
  styleUrls: ['./emploi-du-temps-eleve.component.scss'],
})
export class EmploiDuTempsEleveComponent implements OnInit {
  readonly jours = JOURS_ORDONNES;

  estParent = false;
  enfants: TuteurDto[] = [];
  eleveId = '';
  eleve: EleveDto | null = null;
  classeNom = '';
  classeId = '';

  chargement = true;
  erreur = '';

  creneaux: CreneauEdtDto[] = [];
  matieres: MatiereDto[] = [];
  enseignants: EnseignantDto[] = [];
  salles: SalleDto[] = [];

  constructor(
    private authService: AuthService,
    private eleveService: EleveService,
    private tuteurService: TuteurService,
    private inscriptionService: InscriptionService,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private creneauEdtService: CreneauEdtService,
    private matiereService: MatiereService,
    private enseignantService: EnseignantService,
    private salleService: SalleService
  ) {}

  ngOnInit(): void {
    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });
    this.enseignantService.findAll({ size: 200 }).subscribe({ next: (p) => (this.enseignants = p.content) });
    this.salleService.findAll().subscribe({ next: (s) => (this.salles = s) });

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
    this.classeNom = this.classeId = '';
    this.creneaux = [];
    this.chargement = false;

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.inscriptionService.historiqueEleve(this.eleveId, { size: 50 }).subscribe({
          next: (page) => {
            const inscriptionActive = page.content.find((i) => i.anneeScolaireId === annee.id);
            if (!inscriptionActive) return;
            this.classeId = inscriptionActive.classeId;
            this.classeService.findById(inscriptionActive.classeId).subscribe({ next: (c) => (this.classeNom = c.nom) });
            this.creneauEdtService.findByClasse(inscriptionActive.classeId, annee.id).subscribe({
              next: (c) => (this.creneaux = c),
            });
          },
        });
      },
    });
  }

  creneauxDuJour(jour: JourSemaine): CreneauEdtDto[] {
    return this.creneaux
      .filter((c) => c.jourSemaine === jour)
      .sort((a, b) => a.heureDebut.localeCompare(b.heureDebut));
  }

  libelleJour(jour: JourSemaine): string {
    return jour.charAt(0) + jour.slice(1).toLowerCase();
  }

  libelleMatiere(matiereId: string): string {
    return this.matieres.find((m) => m.id === matiereId)?.libelle ?? '-';
  }

  nomEnseignant(enseignantId: string): string {
    const e = this.enseignants.find((x) => x.id === enseignantId);
    return e ? `${e.prenom} ${e.nom}` : '-';
  }

  nomSalle(salleId: string): string {
    return this.salles.find((s) => s.id === salleId)?.nom ?? '-';
  }
}
