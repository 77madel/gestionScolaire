import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { confirmer, executer } from '../confirmation';
import { ArchivesDto } from './dossiers.model';
import { DossiersService } from './dossiers.service';

/** Le serveur en refuse davantage à la fois. */
const MAXIMUM = 500;

/** Archivage des dossiers arrivés à l'échéance (EF-DOS-10, ENF-DCP-05, ENF-DCP-06). */
@Component({
  selector: 'app-archives',
  imports: [DatePipe, FormsModule, RouterLink],
  templateUrl: './archives.component.html',
  styleUrls: ['../universite.scss'],
})
export class ArchivesComponent implements OnInit {
  donnees: ArchivesDto | null = null;
  choix = new Set<string>();
  envoi = false;
  erreur = '';

  constructor(private service: DossiersService) {}

  get tous(): boolean {
    return !!this.choix.size && this.choix.size === Math.min(this.donnees!.echus.length, MAXIMUM);
  }

  ngOnInit(): void {
    this.charger();
  }

  basculer(id: string): void {
    if (!this.choix.delete(id)) this.choix.add(id);
  }

  toutBasculer(): void {
    this.choix = new Set(this.tous ? [] : this.donnees!.echus.slice(0, MAXIMUM).map((e) => e.eleveId));
  }

  archiver(): void {
    const n = this.choix.size;
    confirmer(
      n > 1 ? `Archiver ${n} dossiers ?` : 'Archiver ce dossier ?',
      'Archiver',
      "Les coordonnées, la photo, les pièces, les sanctions, les messages et les garants sont effacés pour toujours, et les comptes sont fermés. L'identité, les études, les paiements et les diplômes sont gardés."
    ).subscribe(() => {
      this.envoi = true;
      executer(this.service.archiver([...this.choix]).pipe(finalize(() => (this.envoi = false))), (d) => {
        this.donnees = d;
        this.choix.clear();
      });
    });
  }

  rouvrir(eleveId: string, nom: string): void {
    confirmer(`Rouvrir le dossier de ${nom} ?`, 'Rouvrir', 'Ce qui a été effacé ne revient pas.').subscribe(() => {
      this.envoi = true;
      executer(this.service.rouvrir(eleveId).pipe(finalize(() => (this.envoi = false))), () => this.charger());
    });
  }

  private charger(): void {
    this.service.archives().subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
  }
}
