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
  AuthService,
  ClasseService,
  DecisionFinAnneeService,
  DepenseService,
  EffectifClasseDto,
  EleveService,
  EnseignantService,
  PaiementScolariteService,
  Role,
  SituationPaiementEleveDto,
  StatistiqueDepenseDto,
  StatistiqueFinanciereDto,
  StatistiqueService,
  StatutScolarite,
  TableauBordDto,
  TypeDecision,
} from '@core';
import { EleveDto } from '@core/models/api/eleve.model';
import { DecisionFinAnneeDto } from '@core/models/api/decision-fin-annee.model';

interface KpiCarte {
  titre: string;
  valeur: number | null;
  icone: string;
  couleur: string;
  fond: string;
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
  imports: [CommonModule, RouterLink, NgApexchartsModule, FeatherModule],
})
export class MainComponent implements OnInit {
  chargement = true;
  erreur = '';

  cartes: KpiCarte[] = [
    { titre: 'Élèves actifs', valeur: null, icone: 'users', couleur: '#2e7d32', fond: '#e6f4ea' },
    { titre: 'Classes (année en cours)', valeur: null, icone: 'grid', couleur: '#3f8cff', fond: '#e8f1ff' },
    { titre: 'Enseignants', valeur: null, icone: 'user-check', couleur: '#b26a00', fond: '#fff4e5' },
    { titre: 'Décisions en attente', valeur: null, icone: 'alert-circle', couleur: '#d32f2f', fond: '#fdecea' },
  ];

  decisionsEnAttente: DecisionFinAnneeDto[] = [];
  derniersEleves: EleveDto[] = [];
  anneeLibelle = '';

  readonly TypeDecision = TypeDecision;

  /** Élèves en retard de paiement ou pas encore soldés, toutes classes confondues - cf. signalement "avoir des alertes". */
  peutVoirAlertesPaiement = false;
  alertesPaiement: SituationPaiementEleveDto[] = [];
  chargementAlertesPaiement = true;

  /** Chiffre d'affaires, recouvrement - cf. signalement "ajouter les statistiques de paiement sur le tableau de bord admin/secrétaire". */
  statistiquesFinancieres: StatistiqueFinanciereDto | null = null;
  statistiquesDepenses: StatistiqueDepenseDto | null = null;
  chargementStatistiquesFinancieres = true;

  /** Résultat net = chiffre d'affaires reçu - dépenses enregistrées, pour l'année en cours. */
  get resultatNet(): number {
    return (this.statistiquesFinancieres?.totalRecette ?? 0) - (this.statistiquesDepenses?.totalDepenses ?? 0);
  }

  /** Section "Tableau de bord de direction" (STA-01/STA-03) : réservée à l'administration/la pédagogie. */
  estDirection = false;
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
    private authService: AuthService,
    private statistiqueService: StatistiqueService,
    private paiementScolariteService: PaiementScolariteService,
    private depenseService: DepenseService
  ) {}

  ngOnInit(): void {
    const role = this.authService.sessionValue?.role;
    this.peutVoirAlertesPaiement = role === Role.ADMINISTRATEUR || role === Role.SECRETARIAT || role === Role.RESPONSABLE_PEDAGOGIQUE;

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeLibelle = annee.libelle;
        this.chargerIndicateurs(annee.id);
        if (this.peutVoirAlertesPaiement) {
          this.chargerAlertesPaiement(annee.id);
          this.chargerStatistiquesFinancieres(annee.id);
        } else {
          this.chargementAlertesPaiement = false;
          this.chargementStatistiquesFinancieres = false;
        }
      },
      error: () => {
        this.chargement = false;
        this.chargementAlertesPaiement = false;
        this.chargementStatistiquesFinancieres = false;
        this.erreur = "Impossible de charger l'année scolaire active.";
      },
    });

    this.estDirection = role === Role.ADMINISTRATEUR || role === Role.RESPONSABLE_PEDAGOGIQUE;
    if (this.estDirection) {
      this.chargerTableauBord();
    } else {
      this.chargementStats = false;
    }
  }

  private chargerAlertesPaiement(anneeScolaireId: string): void {
    this.paiementScolariteService.alertes(anneeScolaireId).subscribe({
      next: (alertes) => {
        this.alertesPaiement = alertes;
        this.chargementAlertesPaiement = false;
      },
      error: () => (this.chargementAlertesPaiement = false),
    });
  }

  private chargerStatistiquesFinancieres(anneeScolaireId: string): void {
    forkJoin({
      statistiques: this.paiementScolariteService.statistiques(anneeScolaireId),
      statistiquesDepenses: this.depenseService.statistiques(anneeScolaireId),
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
      enseignants: this.enseignantService.findAll({ size: 1 }).pipe(catchError(() => of(null))),
      decisions: this.decisionFinAnneeService
        .findEnAttente(anneeScolaireId, { size: 5 })
        .pipe(catchError(() => of(null))),
      derniersEleves: this.eleveService
        .findAll({ size: 5, sort: 'dateInscriptionInitiale,desc' })
        .pipe(catchError(() => of(null))),
    }).subscribe((resultats) => {
      this.chargement = false;

      this.cartes[0].valeur = resultats.eleves?.totalElements ?? 0;
      this.cartes[1].valeur = resultats.classes?.totalElements ?? 0;
      this.cartes[2].valeur = resultats.enseignants?.totalElements ?? 0;
      this.cartes[3].valeur = resultats.decisions?.totalElements ?? 0;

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
      default:
        return type;
    }
  }
}
