import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { ReglageFinanceDto, STATUT_NORMAL, TrancheDto } from './finances.model';
import { FinancesService } from './finances.service';

/** Chaque université fixe ses statuts, ses échéances, sa caisse, ses relances et ses comptes. */
@Component({
  selector: 'app-reglage-finances',
  imports: [FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './reglage-finances.component.html',
  styleUrls: ['../universite.scss'],
})
export class ReglageFinancesComponent implements OnInit {
  reglage: ReglageFinanceDto | null = null;
  nouveauStatut = '';
  annee: AnneeDto | null = null;
  tranches: TrancheDto[] | null = null;
  envoi = false;
  erreur = '';
  readonly normal = STATUT_NORMAL;
  readonly motsRelance = ['prenom', 'nom', 'matricule', 'formation', 'annee', 'retard', 'reste', 'echeance', 'universite'].map((m) => `{${m}}`).join(' ');
  readonly comptes: { cle: 'journal' | 'compteEtudiants' | 'compteEspeces' | 'compteMobileMoney' | 'compteVirement' | 'compteCheque'; titre: string; max: number }[] = [
    { cle: 'journal', titre: 'Code du journal', max: 10 },
    { cle: 'compteEtudiants', titre: 'Compte des étudiants', max: 20 },
    { cle: 'compteEspeces', titre: 'Espèces', max: 20 },
    { cle: 'compteMobileMoney', titre: 'Mobile money', max: 20 },
    { cle: 'compteVirement', titre: 'Virements', max: 20 },
    { cle: 'compteCheque', titre: 'Chèques', max: 20 },
  ];

  constructor(private finances: FinancesService, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.finances.reglage().subscribe({ next: (r) => (this.reglage = r), error: (e: Error) => (this.erreur = e.message) });
  }

  // --- Échéances de l'année ---

  choisirAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.tranches = null;
    this.finances.tranches(annee.id).subscribe({ next: (t) => (this.tranches = t), error: (e: Error) => (this.erreur = e.message) });
  }

  get tranchesModifiables(): boolean {
    return this.scolarite.estDirection && this.annee?.etat !== 'CLOTUREE';
  }

  get totalParts(): number {
    return (this.tranches ?? []).reduce((somme, t) => somme + (t.part || 0), 0);
  }

  ajouterTranche(): void {
    this.tranches?.push({ echeance: '', part: Math.max(1, 100 - this.totalParts) });
  }

  enregistrerTranches(): void {
    if (!this.annee || !this.tranches) return;
    this.envoi = true;
    executer(this.finances.reglerTranches(this.annee.id, this.tranches).pipe(finalize(() => (this.envoi = false))), (t) => {
      this.tranches = t;
      this.confirmer();
    });
  }

  // --- Autres réglages ---

  ajouterStatut(): void {
    const statut = this.nouveauStatut.replace(/\s+/g, ' ').trim();
    if (this.reglage && statut && !this.reglage.statuts.some((s) => s.toLowerCase() === statut.toLowerCase())) this.reglage.statuts.push(statut);
    this.nouveauStatut = '';
  }

  enregistrer(): void {
    if (!this.reglage) return;
    this.ajouterStatut();
    this.envoi = true;
    executer(this.finances.regler(this.reglage).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.reglage = r;
      this.confirmer();
    });
  }

  private confirmer(): void {
    Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
  }
}
