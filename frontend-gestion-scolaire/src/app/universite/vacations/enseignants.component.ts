import { DecimalPipe } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { AnneeDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { EnseignantServiceDto, STATUTS_ENSEIGNANT, StatutEnseignant, manque } from './vacations.model';
import { VacationsService } from './vacations.service';

/** Statut, charge et dossier de chaque enseignant pour une année (EF-ENS-01 à 03). */
@Component({
  selector: 'app-enseignants-universite',
  imports: [DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './enseignants.component.html',
  styleUrls: ['../universite.scss'],
})
export class EnseignantsUniversiteComponent {
  enseignants: EnseignantServiceDto[] | null = null;
  statut: StatutEnseignant | 'SANS' | '' = '';
  aSuivre = false;
  recherche = '';
  chargement = false;
  erreur = '';
  readonly statuts = STATUTS_ENSEIGNANT;
  readonly codesStatut = Object.keys(STATUTS_ENSEIGNANT) as StatutEnseignant[];

  constructor(private service: VacationsService, readonly scolarite: ScolariteService) {}

  charger(annee: AnneeDto): void {
    this.enseignants = null;
    this.erreur = '';
    this.chargement = true;
    this.service.enseignants(annee.id).pipe(finalize(() => (this.chargement = false))).subscribe({
      next: (e) => (this.enseignants = e),
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get affiches(): EnseignantServiceDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.enseignants ?? []).filter(
      (e) =>
        (!this.statut || (e.statut ?? 'SANS') === this.statut) &&
        (!this.aSuivre || this.alertes(e).length > 0) &&
        `${e.nom} ${e.matricule} ${e.specialite ?? ''} ${e.grade ?? ''}`.toLowerCase().includes(mot)
    );
  }

  alertes(e: EnseignantServiceDto): string[] {
    return [
      ...(e.statut ? [] : ['Statut à renseigner']),
      ...(e.heuresMax !== null && e.service > e.heuresMax ? [`Charge maximale dépassée (${e.heuresMax} h)`] : []),
      ...(e.alerteContrat ? [e.alerteContrat] : []),
      ...(e.manquantes?.length ? [`Manque : ${manque(e.manquantes)}`] : []),
    ];
  }
}
