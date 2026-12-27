import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { switchMap } from 'rxjs';
import { EnseignantDto, EnseignantService } from '@core';
import { aujourdHui, decaler } from '../bornes-dates';
import { confirmer, executer } from '../confirmation';
import { IndisponibiliteDto, JOURS_SEMAINE, JourFerieDto } from './planning.model';
import { PlanningService } from './planning.service';
import { SiDroitDirective } from '../droits/si-droit.directive';

/** Jours sans cours et indisponibilités des enseignants (EF-EDT-04). */
@Component({
  selector: 'app-contraintes',
  imports: [SiDroitDirective, DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './contraintes.component.html',
  styleUrls: ['../universite.scss'],
})
export class ContraintesComponent implements OnInit {
  joursFeries: JourFerieDto[] = [];
  indisponibilites: IndisponibiliteDto[] = [];
  enseignants: EnseignantDto[] = [];
  erreur = '';
  ferie = this.nouveauFerie();
  indisponibilite = this.nouvelleIndisponibilite();
  readonly jours = JOURS_SEMAINE;
  readonly min = decaler(aujourdHui(), { mois: -12 });
  readonly max = decaler(aujourdHui(), { mois: 18 });

  constructor(private service: PlanningService, private enseignantService: EnseignantService) {}

  ngOnInit(): void {
    this.charger();
    this.enseignantService.findAll({ size: 1000 }).subscribe({
      next: (page) => (this.enseignants = page.content.filter((e) => e.statut === 'ACTIF').sort((a, b) => a.nom.localeCompare(b.nom))),
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  ajouterFerie(): void {
    executer(this.service.ajouterJourFerie({ ...this.ferie, fin: this.ferie.fin || this.ferie.debut }), () => {
      this.ferie = this.nouveauFerie();
      this.charger();
    });
  }

  ajouterIndisponibilite(): void {
    const i = this.indisponibilite;
    executer(this.service.ajouterIndisponibilite({ ...i, heureDebut: i.heureDebut || null, heureFin: i.heureFin || null }), () => {
      this.indisponibilite = this.nouvelleIndisponibilite();
      this.charger();
    });
  }

  supprimer(type: 'jours-feries' | 'indisponibilites', id: string | undefined): void {
    if (id) executer(confirmer('Supprimer cette ligne ?', 'Supprimer').pipe(switchMap(() => this.service.supprimerContrainte(type, id))), () => this.charger());
  }

  private charger(): void {
    this.service.joursFeries().subscribe({ next: (j) => (this.joursFeries = j), error: (e: Error) => (this.erreur = e.message) });
    this.service.indisponibilites().subscribe({ next: (i) => (this.indisponibilites = i), error: (e: Error) => (this.erreur = e.message) });
  }

  private nouveauFerie(): JourFerieDto {
    return { libelle: '', debut: '', fin: '' };
  }

  private nouvelleIndisponibilite(): IndisponibiliteDto {
    return { enseignantId: '', debut: '', fin: '', jour: null, heureDebut: '', heureFin: '', motif: '' };
  }
}
