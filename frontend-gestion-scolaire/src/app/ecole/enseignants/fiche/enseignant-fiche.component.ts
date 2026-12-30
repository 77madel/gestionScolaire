import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import {
  AffectationEnseignantDto,
  AffectationEnseignantService,
  AnneeScolaireService,
  ClasseDto,
  ClasseService,
  CreneauEdtDto,
  CreneauEdtService,
  EnseignantDto,
  EnseignantService,
  JourSemaine,
  MatiereDto,
  MatiereService,
  SalleDto,
  SalleService,
  SiDroitEcoleDirective,
  TYPES_PERSONNEL,
} from '@core';
import { DossierPersonnelComponent } from '../../personnel/dossier-personnel.component';

const JOURS_ORDONNES: JourSemaine[] = [
  JourSemaine.LUNDI,
  JourSemaine.MARDI,
  JourSemaine.MERCREDI,
  JourSemaine.JEUDI,
  JourSemaine.VENDREDI,
  JourSemaine.SAMEDI,
];

/** Fiche complète, en lecture seule, consultée depuis la liste des enseignants - cf. demande "cliquer pour voir toutes les informations". */
@Component({
  selector: 'app-enseignant-fiche',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule, SiDroitEcoleDirective, DossierPersonnelComponent],
  templateUrl: './enseignant-fiche.component.html',
  styleUrls: ['./enseignant-fiche.component.scss'],
})
export class EnseignantFicheComponent implements OnInit {
  readonly jours = JOURS_ORDONNES;
  readonly situations = TYPES_PERSONNEL;

  ongletActif: 'identite' | 'affectations' | 'emploi' | 'dossier' = 'identite';

  enseignant: EnseignantDto | null = null;
  chargement = true;
  erreur = '';
  anneeLibelle = '';

  classes: ClasseDto[] = [];
  matieres: MatiereDto[] = [];
  salles: SalleDto[] = [];
  affectations: AffectationEnseignantDto[] = [];
  creneaux: CreneauEdtDto[] = [];

  constructor(
    private route: ActivatedRoute,
    private enseignantService: EnseignantService,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private matiereService: MatiereService,
    private salleService: SalleService,
    private affectationService: AffectationEnseignantService,
    private creneauEdtService: CreneauEdtService,
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id') as string;
    if (this.route.snapshot.queryParamMap.get('onglet') === 'dossier') this.ongletActif = 'dossier';

    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });
    this.salleService.findAll().subscribe({ next: (s) => (this.salles = s) });

    this.enseignantService.findById(id).subscribe({
      next: (enseignant) => {
        this.enseignant = enseignant;
        this.anneeScolaireService.findActive().subscribe({
          next: (annee) => {
            this.anneeLibelle = annee.libelle;
            this.classeService.findByAnneeScolaire(annee.id, { size: 200 }).subscribe({ next: (p) => (this.classes = p.content) });
            forkJoin({
              affectations: this.affectationService.findByEnseignant(id, annee.id).pipe(catchError(() => of([] as AffectationEnseignantDto[]))),
              creneaux: this.creneauEdtService.findByEnseignant(id, annee.id).pipe(catchError(() => of([] as CreneauEdtDto[]))),
            }).subscribe(({ affectations, creneaux }) => {
              this.affectations = affectations;
              this.creneaux = creneaux;
              this.chargement = false;
            });
          },
          error: () => {
            this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
            this.chargement = false;
          },
        });
      },
      error: () => {
        this.erreur = 'Enseignant introuvable.';
        this.chargement = false;
      },
    });
  }

  verOnglet(onglet: 'identite' | 'affectations' | 'emploi' | 'dossier'): void {
    this.ongletActif = onglet;
  }

  get volumeHoraireTotal(): number {
    return this.affectations.reduce((total, a) => total + (a.volumeHoraire || 0), 0);
  }

  creneauxDuJour(jour: JourSemaine): CreneauEdtDto[] {
    return this.creneaux.filter((c) => c.jourSemaine === jour).sort((a, b) => a.heureDebut.localeCompare(b.heureDebut));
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
