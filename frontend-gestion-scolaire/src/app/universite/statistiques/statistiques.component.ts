import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Subject, catchError, of, switchMap } from 'rxjs';
import { aujourdHui, decaler } from '../bornes-dates';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { AnneeDto } from '../scolarite.model';
import { DroitsService } from '../droits/droits.service';
import { ScolariteService } from '../scolarite.service';
import { ChiffreDto, DOMAINES, DomaineStatistique, StatistiqueDto, evolution, formater } from './statistiques.model';
import { StatistiquesService } from './statistiques.service';
import { TableauStatistiqueComponent } from './tableau-statistique.component';

/** Tableaux de bord de l'université, un onglet par domaine (EF-PIL-01 à 07). */
@Component({
  selector: 'app-statistiques',
  imports: [FormsModule, RouterLink, ChoixAnneeComponent, TableauStatistiqueComponent],
  templateUrl: './statistiques.component.html',
  styleUrls: ['../universite.scss'],
})
export class StatistiquesComponent implements OnInit {
  annee: AnneeDto | null = null;
  domaine: DomaineStatistique = 'EFFECTIFS';
  du = '';
  au = '';
  statistique: StatistiqueDto | null = null;
  erreur = '';
  readonly domaines;
  readonly formater = formater;

  private readonly demandes = new Subject<void>();
  private readonly destroyRef = inject(DestroyRef);

  constructor(private service: StatistiquesService, private route: ActivatedRoute, private router: Router, readonly scolarite: ScolariteService, droits: DroitsService) {
    // Le responsable pédagogique ne suit pas les paiements des étudiants.
    // Les heures et les salles portent sur toute l'université : un compte limité ne les a pas.
    const limite = droits.perimetre().length > 0;
    this.domaines = DOMAINES.filter((d) => (d.code !== 'FINANCES' || scolarite.peut('FINANCES_VOIR')) && !(limite && (d.code === 'HEURES' || d.code === 'SALLES')));
  }

  ngOnInit(): void {
    this.demandes
      .pipe(
        switchMap(() =>
          this.service.domaine(this.domaine, this.annee!.id, this.periode).pipe(
            catchError((e: Error) => {
              this.erreur = e.message;
              return of(null);
            })
          )
        ),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((s) => (this.statistique = s));
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((p) => {
      this.domaine = this.domaines.find((d) => d.code === p.get('domaine'))?.code ?? 'EFFECTIFS';
      this.charger();
    });
  }

  choisir(domaine: DomaineStatistique): void {
    this.router.navigate([], { relativeTo: this.route, queryParams: { domaine } });
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    // Les quatre dernières semaines de l'année choisie, comme le serveur.
    const jour = aujourdHui();
    this.au = jour > annee.dateFin ? annee.dateFin : jour < annee.dateDebut ? annee.dateDebut : jour;
    const debut = decaler(this.au, { jours: -27 });
    this.du = debut < annee.dateDebut ? annee.dateDebut : debut;
    this.charger();
  }

  charger(): void {
    if (!this.annee || (this.domaine === 'SALLES' && !(this.du && this.au))) return;
    this.erreur = '';
    this.statistique = null;
    this.demandes.next();
  }

  exporter(classeur: boolean): void {
    this.service.exporter(this.domaine, this.annee!.id, this.periode, classeur);
  }

  comparaison(c: ChiffreDto): string {
    const ecart = evolution(c);
    return ecart ? `${ecart === 'comme' ? 'Comme' : `${ecart} par rapport à`} ${this.statistique!.anneePrecedente} (${formater(c.precedent, c.format)})` : '';
  }

  private get periode(): Record<string, string> {
    return this.domaine === 'SALLES' ? { du: this.du, au: this.au } : {};
  }
}
