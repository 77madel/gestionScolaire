import { Component, OnInit } from '@angular/core';

import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AuthService,
  EnseignantService,
  EnseignantDto,
  AnneeScolaireService,
  ClasseService,
  ClasseDto,
  MatiereService,
  MatiereDto,
  SalleService,
  SalleDto,
  CreneauEdtService,
  CreneauEdtDto,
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

/** Emploi du temps en self-service pour un compte ENSEIGNANT : uniquement ses propres créneaux, toutes classes confondues. */
@Component({
  selector: 'app-emploi-du-temps-enseignant',
  standalone: true,
  imports: [RouterLink, FeatherModule, ChangementsCoursComponent],
  templateUrl: './emploi-du-temps-enseignant.component.html',
  styleUrls: ['./emploi-du-temps-enseignant.component.scss'],
})
export class EmploiDuTempsEnseignantComponent implements OnInit {
  readonly jours = JOURS_ORDONNES;

  enseignant: EnseignantDto | null = null;

  chargement = true;
  erreur = '';

  classes: ClasseDto[] = [];
  matieres: MatiereDto[] = [];
  salles: SalleDto[] = [];
  creneaux: CreneauEdtDto[] = [];

  constructor(
    private authService: AuthService,
    private enseignantService: EnseignantService,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private matiereService: MatiereService,
    private salleService: SalleService,
    private creneauEdtService: CreneauEdtService
  ) {}

  ngOnInit(): void {
    const session = this.authService.sessionValue;
    if (!session) return;

    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });
    this.salleService.findAll().subscribe({ next: (s) => (this.salles = s) });

    this.enseignantService.findParUtilisateur(session.userId).subscribe({
      next: (enseignant) => {
        this.enseignant = enseignant;
        this.anneeScolaireService.findActive().subscribe({
          next: (annee) => {
            this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({ next: (p) => (this.classes = p.content) });

            this.creneauEdtService.findByEnseignant(enseignant.id, annee.id).subscribe({
              next: (c) => {
                this.creneaux = c;
                this.chargement = false;
              },
              error: () => {
                this.erreur = "Impossible de charger votre emploi du temps.";
                this.chargement = false;
              },
            });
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

  nomClasse(classeId: string): string {
    return this.classes.find((c) => c.id === classeId)?.nom ?? '-';
  }

  nomSalle(salleId: string): string {
    return this.salles.find((s) => s.id === salleId)?.nom ?? '-';
  }

  initiales(): string {
    return `${this.enseignant?.prenom?.[0] ?? ''}${this.enseignant?.nom?.[0] ?? ''}`.toUpperCase();
  }
}
