import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { ACCES, MemoireACataloguerDto, OuvrageDetailDto } from './bibliotheque.model';
import { BibliothequeService } from './bibliotheque.service';
import { ListeOuvragesComponent } from './liste-ouvrages.component';
import { SaisieOuvrageComponent } from './saisie-ouvrage.component';

/** Catalogue de la bibliothèque, et mémoires qui attendent leur cote. */
@Component({
  selector: 'app-catalogue',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, ListeOuvragesComponent, SaisieOuvrageComponent],
  templateUrl: './catalogue.component.html',
  styleUrls: ['../universite.scss'],
})
export class CatalogueComponent implements OnInit {
  memoires: MemoireACataloguerDto[] = [];
  memoire: MemoireACataloguerDto | null = null;
  cote = '';
  sujets = '';
  nouveau = false;
  envoi = false;
  erreur = '';
  readonly acces = ACCES;

  constructor(private service: BibliothequeService, private router: Router, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    if (this.scolarite.tientBibliotheque) this.service.memoires().subscribe({ next: (m) => (this.memoires = m), error: (e: Error) => (this.erreur = e.message) });
  }

  choisir(m: MemoireACataloguerDto): void {
    this.memoire = m;
    this.cote = '';
    this.sujets = '';
  }

  cataloguer(): void {
    if (!this.memoire) return;
    this.envoi = true;
    executer(this.service.cataloguer(this.memoire.id, this.cote, this.sujets || null).pipe(finalize(() => (this.envoi = false))), (d) => this.ouvrir(d));
  }

  ouvrir(d: OuvrageDetailDto): void {
    this.router.navigate(['/universite/bibliotheque', d.ouvrage.id]);
  }
}
