import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import {
  AnneeScolaireService,
  ClasseService,
  DecisionFinAnneeService,
  DepenseService,
  DroitEcole,
  DroitsEcoleService,
  EleveService,
  EnseignantService,
  FraisService,
  LigneCompteDto,
  StatistiqueDepenseDto,
  StatistiqueFinanciereDto,
  StatutScolarite,
  TypeDecision,
} from '@core';
import { MaJourneeComponent } from '../../ecole/ma-journee/ma-journee.component';
import { TableauDirectionComponent } from './tableau-direction.component';
import { EleveDto } from '@core/models/api/eleve.model';
import { DecisionFinAnneeDto } from '@core/models/api/decision-fin-annee.model';

interface KpiCarte {
  titre: string;
  valeur: number | null;
  icone: string;
  couleur: string;
  fond: string;
  droit?: DroitEcole;
}

@Component({
  selector: 'app-main',
  templateUrl: './main.component.html',
  styleUrls: ['./main.component.scss'],
  imports: [CommonModule, MaJourneeComponent, TableauDirectionComponent, RouterLink, FeatherModule],
})
export class MainComponent implements OnInit {
  chargement = true;
  erreur = '';

  cartes: KpiCarte[] = [
    { titre: 'Élèves actifs', valeur: null, icone: 'users', couleur: '#2e7d32', fond: '#e6f4ea' },
    { titre: 'Classes (année en cours)', valeur: null, icone: 'grid', couleur: '#3f8cff', fond: '#e8f1ff' },
    { titre: 'Enseignants', valeur: null, icone: 'user-check', couleur: '#b26a00', fond: '#fff4e5', droit: 'ENSEIGNANTS_VOIR' },
    { titre: 'Décisions en attente', valeur: null, icone: 'alert-circle', couleur: '#d32f2f', fond: '#fdecea', droit: 'PASSAGE' },
  ];

  decisionsEnAttente: DecisionFinAnneeDto[] = [];
  derniersEleves: EleveDto[] = [];
  anneeLibelle = '';

  readonly TypeDecision = TypeDecision;

  readonly statuts: Record<string, string> = { EN_ATTENTE_DECISION: 'En attente de décision', EN_ATTENTE_PASSAGE: 'En attente de passage', REDOUBLANT: 'Redoublant', SORTI: 'Sorti' };

  /** Élèves en retard de paiement, le plus ancien d'abord. */
  peutVoirAlertesPaiement = false;
  alertesPaiement: LigneCompteDto[] = [];
  chargementAlertesPaiement = true;

  /** Chiffre d'affaires, recouvrement - cf. signalement "ajouter les statistiques de paiement sur le tableau de bord admin/secrétaire". */
  statistiquesFinancieres: StatistiqueFinanciereDto | null = null;
  statistiquesDepenses: StatistiqueDepenseDto | null = null;
  chargementStatistiquesFinancieres = true;

  /** Chiffres de l'école, pour qui a le droit de voir les statistiques. */
  estDirection = false;
  peutVoirDecisions = false;
  /** Accueil du secrétariat et de l'économe, à la place des chiffres de l'école. */
  maJournee = false;
  pret = false;

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private eleveService: EleveService,
    private classeService: ClasseService,
    private enseignantService: EnseignantService,
    private decisionFinAnneeService: DecisionFinAnneeService,
    private droits: DroitsEcoleService,
    private fraisService: FraisService,
    private depenseService: DepenseService
  ) {}

  ngOnInit(): void {
    this.droits.charger().subscribe(() => this.ouvrir());
  }

  private ouvrir(): void {
    const peut = (droit: DroitEcole) => this.droits.peut(droit);
    this.estDirection = peut('STATISTIQUES');
    // Qui inscrit ou encaisse sans piloter l'école trouve d'abord son propre travail.
    this.maJournee = !this.estDirection && (peut('INSCRIRE') || peut('PAIEMENTS_ENCAISSER'));
    this.pret = true;
    if (this.maJournee) return;

    this.peutVoirAlertesPaiement = peut('PAIEMENTS_ENSEMBLE');
    this.peutVoirDecisions = peut('PASSAGE');
    this.cartes = this.cartes.filter((c) => !c.droit || peut(c.droit));
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeLibelle = annee.libelle;
        this.chargerIndicateurs(annee.id);
        if (this.peutVoirAlertesPaiement) {
          this.chargerAlertesPaiement(annee.id);
          this.chargerStatistiquesFinancieres(annee.id);
        }
      },
      error: () => {
        this.chargement = false;
        this.chargementAlertesPaiement = false;
        this.chargementStatistiquesFinancieres = false;
        this.erreur = "Impossible de charger l'année scolaire active.";
      },
    });
  }

  private chargerAlertesPaiement(anneeScolaireId: string): void {
    this.fraisService.comptes(anneeScolaireId).subscribe({
      next: (comptes) => {
        this.alertesPaiement = comptes.filter((c) => c.joursRetard > 0).sort((a, b) => b.joursRetard - a.joursRetard);
        this.chargementAlertesPaiement = false;
      },
      error: () => (this.chargementAlertesPaiement = false),
    });
  }

  private chargerStatistiquesFinancieres(anneeScolaireId: string): void {
    forkJoin({
      statistiques: this.fraisService.statistiques(anneeScolaireId),
      statistiquesDepenses: this.droits.peut('DEPENSES') ? this.depenseService.statistiques(anneeScolaireId) : of(null),
    }).subscribe({
      next: ({ statistiques, statistiquesDepenses }) => {
        this.statistiquesFinancieres = statistiques;
        this.statistiquesDepenses = statistiquesDepenses;
        this.chargementStatistiquesFinancieres = false;
      },
      error: () => (this.chargementStatistiquesFinancieres = false),
    });
  }

  private chargerIndicateurs(anneeScolaireId: string): void {
    forkJoin({
      eleves: this.eleveService
        .findAll({ statut: StatutScolarite.ACTIF, size: 1 })
        .pipe(catchError(() => of(null))),
      classes: this.classeService
        .findByAnneeScolaire(anneeScolaireId, { size: 1 })
        .pipe(catchError(() => of(null))),
      enseignants: this.droits.peut('ENSEIGNANTS_VOIR') ? this.enseignantService.findAll({ size: 1 }).pipe(catchError(() => of(null))) : of(null),
      decisions: this.peutVoirDecisions
        ? this.decisionFinAnneeService.findEnAttente(anneeScolaireId, { size: 5 }).pipe(catchError(() => of(null)))
        : of(null),
      derniersEleves: this.eleveService
        .findAll({ size: 5, sort: 'dateInscriptionInitiale,desc' })
        .pipe(catchError(() => of(null))),
    }).subscribe((resultats) => {
      this.chargement = false;

      const totaux: Record<string, number | undefined> = {
        'Élèves actifs': resultats.eleves?.totalElements,
        'Classes (année en cours)': resultats.classes?.totalElements,
        Enseignants: resultats.enseignants?.totalElements,
        'Décisions en attente': resultats.decisions?.totalElements,
      };
      this.cartes.forEach((c) => (c.valeur = totaux[c.titre] ?? 0));

      this.decisionsEnAttente = resultats.decisions?.content ?? [];
      this.derniersEleves = resultats.derniersEleves?.content ?? [];
    });
  }

  libelleTypeDecision(type: TypeDecision): string {
    switch (type) {
      case TypeDecision.PASSAGE:
        return 'Passage';
      case TypeDecision.REDOUBLEMENT:
        return 'Redoublement';
      case TypeDecision.SORTIE:
        return 'Sortie';
      case TypeDecision.REORIENTATION:
        return 'Réorientation';
      case TypeDecision.EXCLUSION:
        return 'Exclusion';
      default:
        return type;
    }
  }
}
