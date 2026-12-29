import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AnneeScolaireDto, AnneeScolaireService, AuthService, DroitsEcoleService, FraisService, Role, StatutAnneeScolaire } from '@core';
import { ADeciderComponent } from './a-decider.component';
import { CaissesComponent } from './caisses.component';
import { EncaisserComponent } from './encaisser.component';
import { ImpayesComponent } from './impayes.component';
import { MaCaisseComponent } from './ma-caisse.component';
import { ReductionsComponent } from './reductions.component';
import { StatistiquesFinancieresComponent } from './statistiques-financieres.component';
import { TarifsComponent } from './tarifs.component';

/** Frais et caisse : chacun n'y trouve que ses tâches. */
@Component({
  selector: 'app-finances-ecole',
  imports: [FormsModule, RouterLink, EncaisserComponent, MaCaisseComponent, ADeciderComponent, CaissesComponent, ImpayesComponent, ReductionsComponent, StatistiquesFinancieresComponent, TarifsComponent],
  templateUrl: './finances.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class FinancesEcoleComponent implements OnInit {
  onglets: { cle: string; libelle: string }[] = [];
  onglet = '';
  annees: AnneeScolaireDto[] = [];
  anneeId = '';
  attente = 0;
  erreur = '';
  readonly direction: boolean;

  constructor(private service: FraisService, private anneesService: AnneeScolaireService, private droits: DroitsEcoleService, private route: ActivatedRoute, private router: Router, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  ngOnInit(): void {
    const peut = this.droits.peut.bind(this.droits);
    this.onglets = [
      { cle: 'encaisser', libelle: 'Encaisser', ouvert: peut('PAIEMENTS_ENCAISSER') },
      { cle: 'ma-caisse', libelle: 'Ma caisse', ouvert: peut('PAIEMENTS_ENCAISSER') },
      { cle: 'a-decider', libelle: 'À décider', ouvert: this.direction },
      { cle: 'caisses', libelle: 'Contrôle des caisses', ouvert: peut('CAISSES_CONTROLER') },
      { cle: 'impayes', libelle: 'Impayés', ouvert: peut('PAIEMENTS_ENSEMBLE') },
      { cle: 'reductions', libelle: 'Réductions et aides', ouvert: peut('PAIEMENTS_ENSEMBLE') },
      { cle: 'statistiques', libelle: 'Recettes', ouvert: peut('PAIEMENTS_ENSEMBLE') },
      { cle: 'tarifs', libelle: 'Tarifs et réglages', ouvert: peut('TARIFS_GERER') },
    ].filter((o) => o.ouvert);
    this.route.queryParamMap.subscribe((p) => {
      const demande = p.get('onglet');
      this.onglet = this.onglets.find((o) => o.cle === demande)?.cle ?? this.onglets[0]?.cle ?? '';
    });
    this.anneesService.findAll().subscribe({
      next: (annees) => {
        this.annees = annees;
        this.anneeId = (annees.find((a) => a.statut === StatutAnneeScolaire.ACTIVE) ?? annees[0])?.id ?? '';
        if (!this.anneeId) this.erreur = "Créez d'abord une année scolaire.";
      },
      error: (e: Error) => (this.erreur = e.message),
    });
    this.compter();
  }

  get annee(): AnneeScolaireDto | undefined {
    return this.annees.find((a) => a.id === this.anneeId);
  }

  /** Ce qui attend la direction. */
  compter(): void {
    if (!this.direction) return;
    this.service.aDecider().subscribe({ next: (d) => (this.attente = d.remises.length + d.annulations.length + d.remboursements.length), error: () => undefined });
  }

  ouvrirEleve(eleve: string): void {
    this.router.navigate([], { queryParams: { onglet: 'encaisser', eleve } });
  }
}
