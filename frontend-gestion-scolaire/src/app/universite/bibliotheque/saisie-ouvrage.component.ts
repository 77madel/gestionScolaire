import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { executer } from '../confirmation';
import { Diffusion } from '../stages/stages.model';
import { ACCES, GENRES_OUVRAGE, GenreOuvrage, OuvrageDetailDto, OuvrageDto, OuvrageSaisie, saisieDe } from './bibliotheque.model';
import { BibliothequeService } from './bibliotheque.service';

/** Ajoute un ouvrage au catalogue, ou corrige sa notice. */
@Component({
  selector: 'app-saisie-ouvrage',
  imports: [FormsModule, FeatherModule],
  templateUrl: './saisie-ouvrage.component.html',
  styleUrls: ['../universite.scss'],
})
export class SaisieOuvrageComponent implements OnInit {
  @Input() ouvrage: OuvrageDto | null = null;
  @Output() enregistre = new EventEmitter<OuvrageDetailDto>();
  @Output() ferme = new EventEmitter<void>();

  saisie: OuvrageSaisie = saisieDe(null);
  envoi = false;
  readonly genres = Object.entries(GENRES_OUVRAGE) as [GenreOuvrage, string][];
  readonly acces = Object.entries(ACCES) as [Diffusion, string][];

  constructor(private service: BibliothequeService) {}

  ngOnInit(): void {
    this.saisie = saisieDe(this.ouvrage);
  }

  enregistrer(): void {
    this.envoi = true;
    executer(this.service.enregistrer(this.ouvrage?.id ?? null, this.saisie).pipe(finalize(() => (this.envoi = false))), (d) => this.enregistre.emit(d));
  }
}
