import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { aujourdHui, decaler } from '../bornes-dates';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { ETATS_ENQUETE, EnqueteDto, EnqueteSaisieDto, portee } from './avis.model';
import { AvisService } from './avis.service';

/** Périodes où les étudiants donnent leur avis sur leurs cours (EF-ENS-09). */
@Component({
  selector: 'app-enquetes',
  imports: [DatePipe, FormsModule, RouterLink, ChoixAnneeComponent],
  templateUrl: './enquetes.component.html',
  styleUrls: ['../universite.scss'],
})
export class EnquetesComponent implements OnInit {
  annee: AnneeDto | null = null;
  enquetes: EnqueteDto[] | null = null;
  formations: FormationDto[] = [];
  saisie: EnqueteSaisieDto | null = null;
  envoi = false;
  erreur = '';
  readonly etats = ETATS_ENQUETE;
  readonly portee = portee;
  readonly aujourdHui = aujourdHui();

  constructor(private service: AvisService, private universite: UniversiteService, private router: Router) {}

  ngOnInit(): void {
    this.universite.formations().subscribe({ next: (f) => (this.formations = f), error: (e: Error) => (this.erreur = e.message) });
  }

  charger(annee: AnneeDto): void {
    this.annee = annee;
    this.enquetes = null;
    this.saisie = null;
    this.erreur = '';
    this.service.enquetes(annee.id).subscribe({ next: (e) => (this.enquetes = e), error: (e: Error) => (this.erreur = e.message) });
  }

  nouvelle(): void {
    this.saisie = { annee: this.annee!.id, titre: '', formation: null, semestre: null, debut: this.aujourdHui, fin: decaler(this.aujourdHui, { jours: 14 }) };
  }

  finMax(debut: string): string {
    return debut ? decaler(debut, { mois: 3 }) : '';
  }

  creer(): void {
    this.envoi = true;
    executer(this.service.creer(this.saisie!).pipe(finalize(() => (this.envoi = false))), (e) => this.router.navigate(['/universite/avis', e.id]));
  }
}
