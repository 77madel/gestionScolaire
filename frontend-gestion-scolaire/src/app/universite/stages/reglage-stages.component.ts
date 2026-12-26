import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { ReglageStageDto } from './stages.model';
import { StagesService } from './stages.service';

/** Chaque université fixe ses règles d'encadrement et de soutenance, et le texte de sa convention. */
@Component({
  selector: 'app-reglage-stages',
  imports: [FormsModule, RouterLink],
  templateUrl: './reglage-stages.component.html',
  styleUrls: ['../universite.scss'],
})
export class ReglageStagesComponent implements OnInit {
  reglage: ReglageStageDto | null = null;
  envoi = false;
  erreur = '';

  constructor(private service: StagesService, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.service.reglage().subscribe({ next: (r) => (this.reglage = r), error: (e: Error) => (this.erreur = e.message) });
  }

  get mots(): string {
    return (this.reglage?.mots ?? []).map((m) => `{${m}}`).join(' ');
  }

  enregistrer(): void {
    if (!this.reglage) return;
    this.envoi = true;
    executer(this.service.regler(this.reglage).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.reglage = r;
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }
}
