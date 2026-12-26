import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { confirmer, executer } from '../confirmation';
import { nomSession } from '../jurys/jurys.model';
import { DemandeDto, DemandeSaisie, MesDemandesDto, ResultatContestableDto, SERVICES, STATUTS_DEMANDE, estComplete, estOuverte, saisieVide } from './demandes.model';
import { DemandesService } from './demandes.service';

/** Demandes et réclamations de l'étudiant connecté (EF-REC-01, 02, 04 et 06). */
@Component({
  selector: 'app-mes-demandes',
  imports: [DatePipe, DecimalPipe, FormsModule, FeatherModule],
  templateUrl: './mes-demandes.component.html',
  styleUrls: ['../universite.scss'],
})
export class MesDemandesComponent implements OnInit {
  donnees: MesDemandesDto | null = null;
  saisie: DemandeSaisie = saisieVide();
  formulaire = false;
  envoi = false;
  erreur = '';
  readonly services = SERVICES;
  readonly statuts = STATUTS_DEMANDE;
  readonly estOuverte = estOuverte;
  readonly nomSession = nomSession;

  constructor(readonly service: DemandesService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    // « Contester une note », depuis les résultats.
    this.charger(() => {
      if (this.route.snapshot.queryParamMap.has('contester')) this.ouvrir(this.donnees?.types.findIndex((t) => t.nature === 'CONTESTATION') ?? -1);
    });
  }

  get complete(): boolean {
    return estComplete(this.saisie);
  }

  get resultat(): ResultatContestableDto | undefined {
    return this.donnees?.resultats.find((r) => r.pvId === this.saisie.pvId);
  }

  get resultatsOuverts(): ResultatContestableDto[] {
    return this.donnees?.resultats.filter((r) => r.ouverte) ?? [];
  }

  /** Dernier résultat dont le délai est passé : il explique pourquoi rien n'est contestable. */
  get dernierFerme(): ResultatContestableDto | undefined {
    return this.donnees?.resultats.find((r) => !r.ouverte);
  }

  ouvrir(type = -1): void {
    this.saisie = { ...saisieVide(), type: this.donnees?.types[type] ?? null };
    this.choisirSeulResultat();
    this.formulaire = true;
  }

  choisirSeulResultat(): void {
    this.saisie.ecId = null;
    this.saisie.pvId = this.resultatsOuverts.length === 1 ? this.resultatsOuverts[0].pvId : null;
  }

  deposer(): void {
    if (!this.complete) return;
    this.envoi = true;
    executer(this.service.deposer(this.saisie).pipe(finalize(() => (this.envoi = false))), (d) => {
      this.formulaire = false;
      this.charger();
      Swal.fire({ icon: 'success', title: `Demande ${d.numero} envoyée`, text: `Réponse prévue au plus tard le ${d.echeance.split('-').reverse().join('/')}.` });
    });
  }

  retirer(d: DemandeDto): void {
    executer(confirmer(`Retirer la demande ${d.numero} ?`, 'Retirer', 'Elle ne sera plus traitée. Tu pourras en déposer une autre.').pipe(switchMap(() => this.service.retirer(d.id))), () => this.charger());
  }

  private charger(ensuite: () => void = () => undefined): void {
    this.service.mesDemandes().subscribe({
      next: (d) => {
        this.donnees = d;
        ensuite();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }
}
