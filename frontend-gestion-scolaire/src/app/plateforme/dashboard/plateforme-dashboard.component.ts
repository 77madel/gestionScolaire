import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { NgApexchartsModule, ApexAxisChartSeries, ApexChart, ApexXAxis, ApexPlotOptions, ApexDataLabels, ApexGrid } from 'ng-apexcharts';
import { JournalAuditDto, Role, StatistiqueService, StatistiquesPlateformeDto } from '@core';

interface KpiCarte {
  titre: string;
  valeur: string | number | null;
  icone: string;
  couleur: string;
  fond: string;
}

interface ComptesParRoleChartOptions {
  series: ApexAxisChartSeries;
  chart: ApexChart;
  xaxis: ApexXAxis;
  plotOptions: ApexPlotOptions;
  dataLabels: ApexDataLabels;
  colors: string[];
  grid: ApexGrid;
}

/** Libellés courts pour l'axe du graphique - cf. LIBELLES_ROLE dans sidebar.component.ts. */
const LIBELLES_ROLE_COURT: Record<Role, string> = {
  [Role.ADMINISTRATEUR]: 'Admin.',
  [Role.SECRETARIAT]: 'Secrétariat',
  [Role.RESPONSABLE_PEDAGOGIQUE]: 'Pédagogie',
  [Role.ENSEIGNANT]: 'Enseignants',
  [Role.ELEVE]: 'Élèves',
  [Role.PARENT]: 'Parents',
  [Role.BIBLIOTHECAIRE]: 'Biblioth.',
  [Role.SUPER_ADMIN]: 'Super admin',
};

/**
 * Dashboard du rôle plateforme SUPER_ADMIN : agrégats tous établissements confondus (cf. STA-xx /
 * StatistiqueController.plateforme côté backend). Jamais de détail par établissement ou par élève.
 */
@Component({
  selector: 'app-plateforme-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule, NgApexchartsModule],
  templateUrl: './plateforme-dashboard.component.html',
  styleUrls: ['./plateforme-dashboard.component.scss'],
})
export class PlateformeDashboardComponent implements OnInit {
  chargement = true;
  erreur = '';
  stats: StatistiquesPlateformeDto | null = null;

  cartes: KpiCarte[] = [
    { titre: 'Établissements actifs', valeur: null, icone: 'briefcase', couleur: '#2e7d32', fond: '#e6f4ea' },
    { titre: 'Comptes (toutes écoles)', valeur: null, icone: 'users', couleur: '#3f8cff', fond: '#e8f1ff' },
    { titre: 'Élèves (toutes écoles)', valeur: null, icone: 'user-check', couleur: '#b26a00', fond: '#fff4e5' },
    { titre: 'Paiements enregistrés', valeur: null, icone: 'credit-card', couleur: '#1baf7a', fond: '#e4f8f1' },
    { titre: 'Connexions échouées (24h)', valeur: null, icone: 'alert-triangle', couleur: '#d32f2f', fond: '#fdecea' },
  ];

  // Palette catégorielle validée (cf. skill dataviz) - ordre fixe, jamais recyclé par rôle.
  private readonly PALETTE_ROLES = ['#2a78d6', '#008300', '#e87ba4', '#eda100', '#1baf7a', '#eb6834'];

  comptesParRoleChartOptions: ComptesParRoleChartOptions = {
    series: [{ name: 'Comptes', data: [] }],
    chart: { type: 'bar', height: 280, toolbar: { show: false }, fontFamily: 'inherit' },
    plotOptions: { bar: { horizontal: false, columnWidth: '45%', borderRadius: 8, distributed: true } },
    dataLabels: { enabled: true, style: { fontWeight: 700 } },
    colors: this.PALETTE_ROLES,
    xaxis: { categories: [] },
    grid: { borderColor: '#f1f3f7', strokeDashArray: 4 },
  };

  constructor(private statistiqueService: StatistiqueService) {}

  ngOnInit(): void {
    this.statistiqueService.plateforme().subscribe({
      next: (stats) => {
        this.stats = stats;
        this.cartes[0].valeur = `${stats.nombreEtablissementsActifs} / ${stats.nombreEtablissements}`;
        this.cartes[1].valeur = stats.comptesParRole.reduce((somme, c) => somme + c.total, 0);
        this.cartes[2].valeur = stats.nombreEleves;
        this.cartes[3].valeur = `${stats.nombrePaiements} (${this.formaterMontant(stats.montantTotalPaiements)})`;
        this.cartes[4].valeur = stats.connexionsEchoueesDernieres24h;

        this.comptesParRoleChartOptions = {
          ...this.comptesParRoleChartOptions,
          series: [{ name: 'Comptes', data: stats.comptesParRole.map((c) => c.total) }],
          xaxis: { ...this.comptesParRoleChartOptions.xaxis, categories: stats.comptesParRole.map((c) => LIBELLES_ROLE_COURT[c.role]) },
        };

        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les statistiques plateforme.';
        this.chargement = false;
      },
    });
  }

  libelleAction(entree: JournalAuditDto): string {
    const nomUtilisateur = entree.utilisateurPrenom || entree.utilisateurNom
      ? `${entree.utilisateurPrenom ?? ''} ${entree.utilisateurNom ?? ''}`.trim()
      : 'Système';
    return `${nomUtilisateur} — ${entree.action} (${entree.entiteConcernee})`;
  }

  private formaterMontant(montant: number): string {
    return new Intl.NumberFormat('fr-FR').format(montant);
  }
}
