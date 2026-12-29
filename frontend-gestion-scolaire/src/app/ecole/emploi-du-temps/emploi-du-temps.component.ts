import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AnneeScolaireDto, AnneeScolaireService, DroitsEcoleService, StatutAnneeScolaire } from '@core';
import { DisponibilitesComponent } from './disponibilites.component';
import { HorairesComponent } from './horaires.component';
import { PreparerComponent } from './preparer.component';
import { RemplacementsComponent } from './remplacements.component';
import { SemaineComponent } from './semaine.component';

/** Emploi du temps d'une école : le voir, le préparer, et noter ce qui change un jour. */
@Component({
  selector: 'app-emploi-du-temps',
  imports: [FormsModule, RouterLink, SemaineComponent, PreparerComponent, RemplacementsComponent, HorairesComponent, DisponibilitesComponent],
  templateUrl: './emploi-du-temps.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class EmploiDuTempsComponent implements OnInit {
  onglets: { cle: string; libelle: string }[] = [];
  onglet = '';
  annees: AnneeScolaireDto[] = [];
  anneeId = '';
  erreur = '';

  constructor(private anneesService: AnneeScolaireService, private droits: DroitsEcoleService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    const peut = this.droits.peut.bind(this.droits);
    this.onglets = [
      { cle: 'semaine', libelle: 'La semaine', ouvert: peut('EDT_VOIR') },
      { cle: 'preparer', libelle: 'Préparer', ouvert: peut('EDT_GERER') },
      { cle: 'remplacements', libelle: 'Absences et remplacements', ouvert: peut('ENSEIGNANTS_ABSENCES') },
      { cle: 'disponibilites', libelle: 'Disponibilités', ouvert: peut('EDT_GERER') },
      { cle: 'horaires', libelle: 'Horaires', ouvert: peut('EDT_GERER') },
    ].filter((o) => o.ouvert);
    this.route.queryParamMap.subscribe((p) => (this.onglet = this.onglets.find((o) => o.cle === p.get('onglet'))?.cle ?? this.onglets[0]?.cle ?? ''));
    this.anneesService.findAll().subscribe({
      next: (annees) => {
        this.annees = annees;
        this.anneeId = (annees.find((a) => a.statut === StatutAnneeScolaire.ACTIVE) ?? annees[0])?.id ?? '';
        if (!this.anneeId) this.erreur = "Créez d'abord une année scolaire.";
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get annee(): AnneeScolaireDto | undefined {
    return this.annees.find((a) => a.id === this.anneeId);
  }
}
