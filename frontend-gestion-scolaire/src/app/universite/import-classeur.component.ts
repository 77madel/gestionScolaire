import { DatePipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, Output } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import { confirmer, executer } from './confirmation';
import { CibleImport, LotImportDto, RapportImportDto } from './scolarite.model';
import { ScolariteService } from './scolarite.service';

/** Import d'un classeur en trois temps : choix du fichier, contrôle ligne par ligne, puis validation (PR-08). */
@Component({
  selector: 'app-import-classeur',
  imports: [DatePipe, FeatherModule],
  templateUrl: './import-classeur.component.html',
  styleUrls: ['./universite.scss'],
})
export class ImportClasseurComponent implements OnChanges {
  @Input({ required: true }) cible!: CibleImport;
  /** Les données de la page ont changé. */
  @Output() readonly change = new EventEmitter<void>();
  @Output() readonly fermer = new EventEmitter<void>();
  fichier: File | null = null;
  rapport: RapportImportDto | null = null;
  lots: LotImportDto[] = [];
  enCours = false;
  erreur = '';

  constructor(readonly scolarite: ScolariteService) {}

  ngOnChanges(): void {
    this.recommencer();
    this.chargerLots();
  }

  /** Vrai une fois les lignes écrites : le rapport affiché n'est plus un simple contrôle. */
  get importe(): boolean {
    return !!this.rapport?.importId;
  }

  choisir(champ: HTMLInputElement): void {
    this.recommencer();
    this.fichier = champ.files?.[0] ?? null;
    champ.value = '';
    if (this.fichier) this.envoyer(false);
  }

  envoyer(valider: boolean): void {
    if (!this.fichier) return;
    this.enCours = true;
    this.erreur = '';
    this.scolarite
      .importer(this.cible, this.fichier, valider)
      .pipe(finalize(() => (this.enCours = false)))
      .subscribe({
        next: (r) => {
          this.rapport = r;
          if (r.importId) {
            this.chargerLots();
            this.change.emit();
          }
        },
        error: (e: Error) => {
          this.rapport = null;
          this.erreur = e.message;
        },
      });
  }

  annuler(lot: LotImportDto): void {
    executer(
      confirmer(`Annuler l'import « ${lot.fichier} » ?`, "Annuler l'import", `Les ${lot.lignes} dossier(s) créés sont effacés, avec ce qui y a été corrigé depuis.`).pipe(
        switchMap(() => this.scolarite.annulerImport(lot.id))
      ),
      () => {
        this.recommencer();
        this.chargerLots();
        this.change.emit();
      }
    );
  }

  private recommencer(): void {
    this.fichier = null;
    this.rapport = null;
    this.erreur = '';
  }

  private chargerLots(): void {
    this.scolarite.imports(this.cible).subscribe({ next: (l) => (this.lots = l), error: (e: Error) => (this.erreur = e.message) });
  }
}
