import { DatePipe } from '@angular/common';
import { Component, Input, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable, finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { aujourdHui } from '../bornes-dates';
import { demanderTexte, executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { SanctionDto, SanctionSaisieDto, TYPES_SANCTION, TypeSanction, aDesDates } from './dossiers.model';
import { DossiersService } from './dossiers.service';

/** Sanctions disciplinaires : d'un étudiant, ou de toute l'université sans eleveId (EF-DOS-08). */
@Component({
  selector: 'app-sanctions-dossier',
  imports: [DatePipe, FormsModule, RouterLink],
  templateUrl: './sanctions-dossier.component.html',
  styleUrls: ['../universite.scss'],
})
export class SanctionsDossierComponent implements OnInit {
  @Input() eleveId: string | null = null;
  @Input() matricule = '';
  /** Faux pour un dossier archivé. */
  @Input() modifiable = true;
  sanctions: SanctionDto[] | null = null;
  recherche = '';
  saisie: SanctionSaisieDto | null = null;
  envoi = false;
  erreur = '';
  readonly jour = aujourdHui();
  readonly types = TYPES_SANCTION;
  readonly codes = Object.keys(TYPES_SANCTION) as TypeSanction[];
  readonly aDesDates = aDesDates;

  constructor(readonly service: DossiersService, readonly scolarite: ScolariteService) {}

  get affichees(): SanctionDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.sanctions ?? []).filter((s) => `${s.etudiant} ${s.matricule} ${this.types[s.type]}`.toLowerCase().includes(mot));
  }

  ngOnInit(): void {
    this.service.sanctions(this.eleveId).subscribe({ next: (s) => (this.sanctions = s), error: (e: Error) => (this.erreur = e.message) });
  }

  nouvelle(): void {
    this.saisie = { eleveId: this.eleveId!, type: null, precision: '', instance: '', decideeLe: '', faits: '', decision: '', debut: null, fin: null };
  }

  enregistrer(): void {
    this.lancer(this.service.sanctionner(this.saisie!), (s) => {
      this.sanctions = [s, ...this.sanctions!];
      this.saisie = null;
      const exclusion = s.type === 'EXCLUSION_TEMPORAIRE' || s.type === 'EXCLUSION_DEFINITIVE';
      Swal.fire({
        icon: 'success', title: 'Sanction enregistrée',
        text: exclusion ? "L'étudiant n'est pas encore bloqué : enregistrez aussi son départ dans « Sorties et suspensions »." : "L'étudiant est prévenu qu'une décision est dans son dossier, sans le détail.",
      });
    });
  }

  joindre(sanction: SanctionDto, champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    champ.value = '';
    if (fichier) this.lancer(this.service.joindreDecision(sanction.id, fichier), (s) => this.remplacer(s));
  }

  annuler(sanction: SanctionDto): void {
    demanderTexte('Pourquoi annuler cette sanction ?', 'Annuler la sanction', 500).subscribe((motif) =>
      this.lancer(this.service.annulerSanction(sanction.id, motif), (s) => this.remplacer(s))
    );
  }

  private remplacer(sanction: SanctionDto): void {
    this.sanctions = this.sanctions!.map((s) => (s.id === sanction.id ? sanction : s));
  }

  private lancer<T>(action: Observable<T>, ensuite: (resultat: T) => void): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), ensuite);
  }
}
