import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FicheUniversiteDto, StatistiqueService } from '@core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

/** Une fiche de chiffres par université, pour le super administrateur. */
@Component({
  selector: 'app-universites-plateforme',
  imports: [DatePipe, DecimalPipe, RouterLink],
  templateUrl: './universites.component.html',
  styleUrls: ['../../universite/universite.scss'],
})
export class UniversitesPlateformeComponent implements OnInit {
  universites: FicheUniversiteDto[] = [];
  chargement = true;
  erreur = '';

  constructor(private statistiques: StatistiqueService) {}

  ngOnInit(): void {
    this.statistiques
      .universites()
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (u) => (this.universites = u), error: (e: Error) => (this.erreur = e.message) });
  }
}
