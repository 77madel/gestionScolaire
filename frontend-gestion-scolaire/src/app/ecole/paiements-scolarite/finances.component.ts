import { Component, OnInit, effect, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AnneeScolaireDto, AnneeScolaireService, AuthService, CaisseHorsLigneService, DroitsEcoleService, FraisService, Role, StatutAnneeScolaire, estCoupure } from '@core';
import { HorsConnexionService } from '../../core/service/hors-connexion.service';
import { ADeciderComponent } from './a-decider.component';
import { CaisseSansInternetComponent } from './caisse-sans-internet.component';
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
  imports: [FeatherModule, FormsModule, RouterLink, CaisseSansInternetComponent, EncaisserComponent, MaCaisseComponent, ADeciderComponent, CaissesComponent, ImpayesComponent, ReductionsComponent, StatistiquesFinancieresComponent, TarifsComponent],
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
  /** Le serveur ne répond pas : seules les espèces se reçoivent encore. */
  readonly coupe = signal(false);
  readonly direction: boolean;

  constructor(private service: FraisService, private anneesService: AnneeScolaireService, private droits: DroitsEcoleService, private route: ActivatedRoute, private router: Router, private caisse: CaisseHorsLigneService,
              reseau: HorsConnexionService, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
    effect(() => {
      const coupe = reseau.coupe();
      untracked(() => (coupe ? this.coupe.set(true) : this.charger()));
    });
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
  }

  charger(): void {
    this.erreur = '';
    this.anneesService.findAll().subscribe({
      next: (annees) => {
        this.coupe.set(false);
        this.annees = annees;
        this.anneeId = (annees.find((a) => a.id === this.anneeId) ?? annees.find((a) => a.statut === StatutAnneeScolaire.ACTIVE) ?? annees[0])?.id ?? '';
        if (!this.anneeId) this.erreur = "Créez d'abord une année scolaire.";
        else if (this.droits.peut('PAIEMENTS_ENCAISSER')) this.caisse.preparer().subscribe({ error: () => undefined });
        this.compter();
      },
      error: (e: Error) => (estCoupure(e) ? this.coupe.set(true) : (this.erreur = e.message)),
    });
  }

  get peutEncaisser(): boolean {
    return this.droits.peut('PAIEMENTS_ENCAISSER');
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
