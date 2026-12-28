import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { CopieDoubleDto, DoubleCorrectionDto, decrireNote, lireNote, virgule } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

/** Choix du second correcteur, écart entre les deux notes, puis note retenue (EF-EVA-10). */
@Component({
  selector: 'app-double-correction',
  imports: [DatePipe, FormsModule, RouterLink],
  templateUrl: './double-correction.component.html',
  styleUrls: ['../universite.scss'],
})
export class DoubleCorrectionComponent implements OnInit {
  detail: DoubleCorrectionDto | null = null;
  correcteurId = '';
  /** Note retenue, telle que tapée, par copie. */
  textes: Record<string, string> = {};
  fortsSeuls = false;
  envoi = false;
  erreur = '';
  readonly virgule = virgule;
  readonly decrire = decrireNote;
  private readonly id: string;

  constructor(private service: EvaluationsService, route: ActivatedRoute) {
    this.id = route.snapshot.paramMap.get('id') ?? '';
  }

  ngOnInit(): void {
    this.service.doubleCorrection(this.id).subscribe({ next: (d) => this.montrer(d), error: (e: Error) => (this.erreur = e.message) });
  }

  get affichees(): CopieDoubleDto[] {
    return (this.detail?.copies ?? []).filter((c) => !this.fortsSeuls || c.ecartFort);
  }

  get forts(): number {
    return this.detail?.copies.filter((c) => c.ecartFort).length ?? 0;
  }

  /** Copies prêtes, pas encore harmonisées, dont l'écart n'est pas signalé. */
  get proches(): CopieDoubleDto[] {
    return (this.detail?.copies ?? []).filter((c) => c.moyenne !== null && c.finale === null && !c.ecartFort);
  }

  lire(c: CopieDoubleDto): { valeur: number | null; erreur: string } {
    return lireNote(this.textes[c.reference] ?? '', this.detail?.bareme ?? 20);
  }

  choisir(): void {
    this.envoyer(this.service.confierSecondeCorrection(this.id, this.correcteurId || null), this.correcteurId ? 'Second correcteur choisi' : 'Double correction arrêtée');
  }

  retenir(c: CopieDoubleDto): void {
    this.envoyer(this.service.harmoniser(this.id, [{ reference: c.reference, valeur: this.lire(c).valeur }]), 'Note retenue');
  }

  retenirMoyennes(): void {
    this.envoyer(this.service.harmoniser(this.id, this.proches.map((c) => ({ reference: c.reference, valeur: c.moyenne }))), 'Moyennes retenues');
  }

  private envoyer(appel: ReturnType<EvaluationsService['harmoniser']>, titre: string): void {
    this.envoi = true;
    appel.pipe(finalize(() => (this.envoi = false))).subscribe({
      next: (d) => {
        this.montrer(d);
        Swal.fire({ icon: 'success', title: titre, timer: 1500, showConfirmButton: false });
      },
      error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message }),
    });
  }

  private montrer(d: DoubleCorrectionDto): void {
    this.detail = d;
    this.correcteurId = d.correcteurId ?? '';
    this.textes = Object.fromEntries(d.copies.map((c) => [c.reference, virgule(c.finale ?? c.moyenne)]));
    if (!this.forts) this.fortsSeuls = false;
  }
}
