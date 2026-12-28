import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { NATURES, NatureDemande, ReglageDemandeDto, SERVICES, ServiceDemande, TypeDemandeDto, erreurCircuit, servicesAjoutables } from './demandes.model';
import { DemandesService } from './demandes.service';

/** Chaque université choisit les demandes qu'elle accepte, leurs délais et les services qui répondent. */
@Component({
  selector: 'app-reglage-demandes',
  imports: [FormsModule, RouterLink, FeatherModule],
  templateUrl: './reglage-demandes.component.html',
  styleUrls: ['../universite.scss'],
})
export class ReglageDemandesComponent implements OnInit {
  reglage: ReglageDemandeDto | null = null;
  envoi = false;
  erreur = '';
  readonly services = SERVICES;
  readonly natures = Object.entries(NATURES) as [NatureDemande, string][];
  readonly ajoutables = servicesAjoutables;
  readonly erreurCircuit = erreurCircuit;

  constructor(private demandes: DemandesService, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.demandes.reglage().subscribe({ next: (r) => (this.reglage = r), error: (e: Error) => (this.erreur = e.message) });
  }

  get circuitsValides(): boolean {
    return !!this.reglage && this.reglage.types.every((t) => !erreurCircuit(t));
  }

  ajouterType(): void {
    this.reglage?.types.push({ id: null, intitule: '', nature: 'SIMPLE', delaiJours: 5, circuit: ['SCOLARITE'], piece: null, actif: true, utilise: false });
  }

  ajouterService(t: TypeDemandeDto, liste: HTMLSelectElement): void {
    if (liste.value) t.circuit.push(liste.value as ServiceDemande);
    liste.value = '';
  }

  /** Une autre nature n'accepte pas forcément les mêmes services. */
  changerNature(t: TypeDemandeDto): void {
    if (t.nature !== 'CONTESTATION') t.circuit = t.circuit.filter((s) => s !== 'ENSEIGNANT');
  }

  enregistrer(): void {
    if (!this.reglage) return;
    this.envoi = true;
    executer(this.demandes.regler(this.reglage).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.reglage = r;
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }
}
