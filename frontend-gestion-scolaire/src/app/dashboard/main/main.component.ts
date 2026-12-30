import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  NgApexchartsModule,
  ApexAxisChartSeries,
  ApexNonAxisChartSeries,
  ApexChart,
  ApexXAxis,
  ApexYAxis,
  ApexPlotOptions,
  ApexDataLabels,
  ApexGrid,
  ApexStates,
} from 'ng-apexcharts';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import {
  AnneeScolaireService,
  ClasseService,
  DecisionFinAnneeService,
  DepenseService,
  DroitEcole,
  DroitsEcoleService,
  EffectifClasseDto,
  EleveService,
  EnseignantService,
  FraisService,
  LigneCompteDto,
  StatistiqueDepenseDto,
  StatistiqueFinanciereDto,
  StatistiqueService,
  StatutScolarite,
  TableauBordDto,
  TypeDecision,
} from '@core';
import { MaJourneeComponent } from '../../ecole/ma-journee/ma-journee.component';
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

interface EffectifsChartOptions {
  series: ApexAxisChartSeries;
  chart: ApexChart;
  xaxis: ApexXAxis;
  yaxis: ApexYAxis;
  plotOptions: ApexPlotOptions;
  dataLabels: ApexDataLabels;
  colors: string[];
  grid: ApexGrid;
}

interface GaugeChartOptions {
  series: ApexNonAxisChartSeries;
  chart: ApexChart;
  plotOptions: ApexPlotOptions;
  labels: string[];
  colors: string[];
  states: ApexStates;
}

@Component({
  selector: 'app-main',
  templateUrl: './main.component.html',
  styleUrls: ['./main.component.scss'],
  imports: [CommonModule, MaJourneeComponent, RouterLink, NgApexchartsModule, FeatherModule],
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

  /** Élèves en retard de paiement, le plus ancien d'abord. */
  peutVoirAlertesPaiement = false;
  alertesPaiement: LigneCompteDto[] = [];
  chargementAlertesPaiement = true;

  /** Chiffre d'affaires, recouvrement - cf. signalement "ajouter les statistiques de paiement sur le tableau de bord admin/secrétaire". */
  statistiquesFinancieres: StatistiqueFinanciereDto | null = null;
  statistiquesDepenses: StatistiqueDepenseDto | null = null;
  chargementStatistiquesFinancieres = true;


  /** Section "Tableau de bord de direction" (STA-01/STA-03) : réservée à l'administration/la pédagogie. */
  estDirection = false;
  peutVoirDecisions = false;
  /** Accueil du secrétariat et de l'économe, à la place des chiffres de l'école. */
  maJournee = false;
  pret = false;
  chargementStats = true;
  erreurStats = '';
  tableauBord: TableauBordDto | null = null;

  effectifsChartOptions: EffectifsChartOptions = {
    series: [{ name: 'Effectif', data: [] }],
    chart: { type: 'bar', height: 260, toolbar: { show: false }, fontFamily: 'inherit' },
    plotOptions: { bar: { horizontal: false, columnWidth: '42%', borderRadius: 8, distributed: true } },
    dataLabels: { enabled: true, style: { fontWeight: 700 } },
    colors: ['#3f8cff', '#2c3a55', '#6c8ae4', '#8aa9f5', '#b7c9f7'],
    xaxis: { categories: [] },
    // Effectif = un nombre entier d'élèves : sans ça, Apex graduait l'axe en décimales (0,2 ; 0,4...) sur les petits effectifs.
    yaxis: { min: 0, forceNiceScale: true, labels: { formatter: (val: number) => Math.round(val).toString() } },
    grid: { borderColor: '#f1f3f7', strokeDashArray: 4 },
  };

  tauxAbsenteismeGauge: GaugeChartOptions = this.construireGauge(0, 'Absentéisme', '#2e7d32');
  tauxReussiteGauge: GaugeChartOptions = this.construireGauge(0, 'Réussite', '#2e7d32');

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private eleveService: EleveService,
    private classeService: ClasseService,
    private enseignantService: EnseignantService,
    private decisionFinAnneeService: DecisionFinAnneeService,
    private droits: DroitsEcoleService,
    private statistiqueService: StatistiqueService,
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

    if (this.estDirection) this.chargerTableauBord();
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

  private chargerTableauBord(): void {
    this.statistiqueService.tableauBord().subscribe({
      next: (donnees) => {
        this.tableauBord = donnees;
        this.chargementStats = false;
        this.effectifsChartOptions = {
          ...this.effectifsChartOptions,
          series: [{ name: 'Effectif', data: donnees.effectifsParNiveau.map((n) => n.effectif) }],
          xaxis: { ...this.effectifsChartOptions.xaxis, categories: donnees.effectifsParNiveau.map((n) => n.niveauLibelle) },
        };
        this.tauxAbsenteismeGauge = this.construireGauge(
          donnees.tauxAbsenteisme,
          'Absentéisme',
          this.couleurAbsenteisme(donnees.tauxAbsenteisme)
        );
        this.tauxReussiteGauge = this.construireGauge(
          donnees.tauxReussite,
          'Réussite',
          this.couleurReussite(donnees.tauxReussite)
        );
      },
      error: () => {
        this.chargementStats = false;
        this.erreurStats = 'Impossible de charger les statistiques.';
      },
    });
  }

  private construireGauge(valeur: number, libelle: string, couleur: string): GaugeChartOptions {
    return {
      series: [valeur],
      chart: { type: 'radialBar', height: 230, fontFamily: 'inherit' },
      plotOptions: {
        radialBar: {
          hollow: { size: '62%' },
          track: { background: '#f1f3f7' },
          dataLabels: {
            name: { show: true, fontSize: '13px', color: '#8a94a6', offsetY: -8 },
            value: {
              show: true,
              fontSize: '26px',
              fontWeight: 700,
              color: '#1f2633',
              offsetY: 8,
              formatter: (val: number) => val + ' %',
            },
          },
        },
      },
      labels: [libelle],
      colors: [couleur],
      states: { hover: { filter: { type: 'none' } } },
    };
  }

  private couleurAbsenteisme(valeur: number): string {
    if (valeur > 10) return '#d32f2f';
    if (valeur > 5) return '#f0ad4e';
    return '#2e7d32';
  }

  private couleurReussite(valeur: number): string {
    if (valeur >= 80) return '#2e7d32';
    if (valeur >= 50) return '#f0ad4e';
    return '#d32f2f';
  }

  tauxOccupation(classe: EffectifClasseDto): number {
    if (!classe.effectifMax) return 0;
    return Math.min(100, Math.round((classe.effectif / classe.effectifMax) * 100));
  }

  exporterPdf(): void {
    this.statistiqueService.exporterPdf();
  }

  exporterExcel(): void {
    this.statistiqueService.exporterExcel();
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
