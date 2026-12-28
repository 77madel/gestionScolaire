import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AuthService, Role } from '@core';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { GENRES, MemoireDto, STATUTS_MEMOIRE, StatutMemoire } from './stages.model';
import { StagesService } from './stages.service';

/** Mémoires d'une année ; pour un enseignant, ceux qu'il dirige ou dont il est juré. */
@Component({
  selector: 'app-memoires',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './memoires.component.html',
  styleUrls: ['../universite.scss'],
})
export class MemoiresComponent implements OnInit {
  memoires: MemoireDto[] | null = null;
  statut: StatutMemoire | '' = '';
  recherche = '';
  erreur = '';
  readonly genres = GENRES;
  readonly statuts = STATUTS_MEMOIRE;
  readonly etapes = Object.entries(STATUTS_MEMOIRE) as [StatutMemoire, { libelle: string }][];
  readonly enseignant: boolean;

  constructor(private service: StagesService, auth: AuthService) {
    this.enseignant = auth.sessionValue?.role === Role.ENSEIGNANT;
  }

  ngOnInit(): void {
    if (this.enseignant) this.charger();
  }

  charger(anneeId?: string): void {
    this.erreur = '';
    this.service.listerMemoires(anneeId).subscribe({ next: (m) => (this.memoires = m), error: (e: Error) => (this.erreur = e.message) });
  }

  get lignes(): MemoireDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.memoires ?? []).filter((m) => (!this.statut || m.statut === this.statut) && `${m.etudiant} ${m.matricule} ${m.theme} ${m.directeur ?? ''}`.toLowerCase().includes(mot));
  }
}
