import { Component, OnInit } from '@angular/core';

import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AppelsHorsLigneService,
  AuthService,
  aujourdhui,
  EnseignantService,
  EnseignantDto,
  AnneeScolaireService,
  ClasseService,
  ClasseDto,
  MatiereService,
  MatiereDto,
  AffectationEnseignantService,
  AffectationEnseignantDto,
  CreneauEdtService,
  CreneauEdtDto,
  SalleService,
  SalleDto,
  estCoupure,
} from '@core';

interface LigneClasse {
  classeId: string;
  nomClasse: string;
  matieres: string[];
  volumeHoraire: number;
}

/** Tableau de bord en self-service pour un compte ENSEIGNANT : vue d'ensemble de sa charge, ses classes et ses cours du jour. */
@Component({
  selector: 'app-tableau-de-bord-enseignant',
  standalone: true,
  imports: [RouterLink, FeatherModule],
  templateUrl: './tableau-de-bord-enseignant.component.html',
  styleUrls: ['./tableau-de-bord-enseignant.component.scss'],
})
export class TableauDeBordEnseignantComponent implements OnInit {
  enseignant: EnseignantDto | null = null;
  anneeLibelle = '';

  chargement = true;
  erreur = '';
  /** Sans connexion, l'appel et les notes marchent encore. */
  coupe = false;

  classes: ClasseDto[] = [];
  matieres: MatiereDto[] = [];
  salles: SalleDto[] = [];
  affectations: AffectationEnseignantDto[] = [];
  creneauxAujourdhui: CreneauEdtDto[] = [];
  lignesClasses: LigneClasse[] = [];

  constructor(
    private authService: AuthService,
    private enseignantService: EnseignantService,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private matiereService: MatiereService,
    private affectationEnseignantService: AffectationEnseignantService,
    private creneauEdtService: CreneauEdtService,
    private salleService: SalleService,
    private appels: AppelsHorsLigneService
  ) {}

  ngOnInit(): void {
    const session = this.authService.sessionValue;
    if (!session) return;

    // La semaine et la page d'appel sont gardées sur l'appareil : l'appel marchera même si la connexion tombe ensuite.
    this.appels.duJour(aujourdhui()).subscribe({ next: () => import('../../ecole/appel/appel.routes'), error: () => undefined });

    this.matiereService.findAll().subscribe({ next: (m) => { this.matieres = m; this.construireLignesClasses(); } });
    this.salleService.findAll().subscribe({ next: (s) => (this.salles = s) });

    this.enseignantService.findParUtilisateur(session.userId).subscribe({
      next: (enseignant) => {
        this.enseignant = enseignant;
        this.anneeScolaireService.findActive().subscribe({
          next: (annee) => {
            this.anneeLibelle = annee.libelle;

            this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({ next: (p) => { this.classes = p.content; this.construireLignesClasses(); } });

            this.affectationEnseignantService.findByEnseignant(enseignant.id, annee.id).subscribe({
              next: (affectations) => {
                this.affectations = affectations;
                this.construireLignesClasses();
                this.chargement = false;
              },
              error: () => {
                this.erreur = 'Impossible de charger vos affectations.';
                this.chargement = false;
              },
            });

            this.creneauEdtService.findAujourdhuiEnseignant(enseignant.id, annee.id).subscribe({
              next: (c) => (this.creneauxAujourdhui = c.sort((a, b) => a.heureDebut.localeCompare(b.heureDebut))),
            });
          },
          error: () => {
            this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
            this.chargement = false;
          },
        });
      },
      error: (e: Error) => {
        this.coupe = estCoupure(e);
        if (!this.coupe) this.erreur = "Aucun profil enseignant n'est lié à votre compte.";
        this.chargement = false;
      },
    });
  }

  /** Refait à chaque réponse : les noms des classes et des matières peuvent arriver après les affectations. */
  private construireLignesClasses(): void {
    const parClasse = new Map<string, AffectationEnseignantDto[]>();
    for (const affectation of this.affectations) {
      const liste = parClasse.get(affectation.classeId) ?? [];
      liste.push(affectation);
      parClasse.set(affectation.classeId, liste);
    }

    this.lignesClasses = Array.from(parClasse.entries()).map(([classeId, affectations]) => ({
      classeId,
      nomClasse: this.nomClasse(classeId),
      matieres: affectations.map((a) => this.libelleMatiere(a.matiereId)),
      volumeHoraire: affectations.reduce((somme, a) => somme + a.volumeHoraire, 0),
    }));
  }

  get nombreClasses(): number {
    return new Set(this.affectations.map((a) => a.classeId)).size;
  }

  get nombreMatieres(): number {
    return new Set(this.affectations.map((a) => a.matiereId)).size;
  }

  get volumeHoraireTotal(): number {
    return this.affectations.reduce((somme, a) => somme + a.volumeHoraire, 0);
  }

  nomClasse(classeId: string): string {
    return this.classes.find((c) => c.id === classeId)?.nom ?? '...';
  }

  libelleMatiere(matiereId: string): string {
    return this.matieres.find((m) => m.id === matiereId)?.libelle ?? '...';
  }

  nomSalle(salleId: string): string {
    return this.salles.find((s) => s.id === salleId)?.nom ?? '-';
  }

  initiales(): string {
    return `${this.enseignant?.prenom?.[0] ?? ''}${this.enseignant?.nom?.[0] ?? ''}`.toUpperCase();
  }
}
