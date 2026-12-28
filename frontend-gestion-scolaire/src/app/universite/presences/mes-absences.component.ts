import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { executer } from '../confirmation';
import { BilanAbsencesComponent } from './bilan-absences.component';
import { FormulaireJustificatifComponent } from './formulaire-justificatif.component';
import { JustificatifSaisie, MesAbsencesDto, STATUTS_JUSTIFICATIF } from './presences.model';
import { PresencesService } from './presences.service';

/** Absences de l'étudiant connecté et dépôt de ses justificatifs (EF-PRE-05 à 07). */
@Component({
  selector: 'app-mes-absences',
  imports: [DatePipe, FeatherModule, BilanAbsencesComponent, FormulaireJustificatifComponent],
  templateUrl: './mes-absences.component.html',
  styleUrls: ['../universite.scss'],
})
export class MesAbsencesComponent implements OnInit {
  donnees: MesAbsencesDto | null = null;
  formulaire = false;
  envoi = false;
  erreur = '';
  readonly statuts = STATUTS_JUSTIFICATIF;

  constructor(readonly service: PresencesService) {}

  ngOnInit(): void {
    this.charger();
  }

  deposer(saisie: JustificatifSaisie): void {
    this.envoi = true;
    executer(this.service.deposer(saisie).pipe(finalize(() => (this.envoi = false))), () => {
      this.formulaire = false;
      this.charger();
      Swal.fire({ icon: 'success', title: 'Justificatif envoyé', text: 'La scolarité va l’examiner. Vous serez prévenu ici de sa décision.' });
    });
  }

  private charger(): void {
    this.service.mesAbsences().subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
  }
}
