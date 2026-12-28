import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize } from 'rxjs';
import { AuthService, Role } from '@core';
import { executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { DemandeDto, SERVICES, STATUTS_DEMANDE, estOuverte } from './demandes.model';
import { DemandesService } from './demandes.service';

type Filtre = 'A_TRAITER' | 'OUVERTES' | 'TOUTES';

/** Chaque service répond à son tour aux demandes des étudiants (EF-REC-03 à 05). */
@Component({
  selector: 'app-demandes',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './demandes.component.html',
  styleUrls: ['../universite.scss'],
})
export class DemandesComponent implements OnInit {
  demandes: DemandeDto[] | null = null;
  filtre: Filtre = 'A_TRAITER';
  recherche = '';
  ouverte: string | null = null;
  reponse = '';
  fichier: File | null = null;
  envoi = false;
  erreur = '';
  readonly services = SERVICES;
  readonly statuts = STATUTS_DEMANDE;
  readonly estOuverte = estOuverte;
  readonly enseignant: boolean;

  constructor(readonly service: DemandesService, readonly scolarite: ScolariteService, auth: AuthService) {
    this.enseignant = auth.sessionValue?.role === Role.ENSEIGNANT;
  }

  ngOnInit(): void {
    this.service.lister().subscribe({
      next: (d) => {
        this.demandes = d;
        // La direction n'a souvent rien à traiter elle-même : elle suit ce qui est en cours.
        if (!d.some((x) => x.aTraiter)) this.filtre = 'OUVERTES';
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get lignes(): DemandeDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.demandes ?? []).filter((d) => (this.filtre === 'TOUTES' || (this.filtre === 'OUVERTES' ? estOuverte(d) : d.aTraiter) || d.id === this.ouverte)
      && `${d.numero} ${d.etudiant} ${d.matricule} ${d.type}`.toLowerCase().includes(mot));
  }

  /** Le service qui a la demande en ce moment. */
  chez(d: DemandeDto): string {
    const etape = d.etapes.find((e) => e.enCours);
    return etape ? SERVICES[etape.service] : '';
  }

  basculer(d: DemandeDto): void {
    this.ouverte = this.ouverte === d.id ? null : d.id;
    this.reponse = '';
    this.fichier = null;
  }

  prendre(d: DemandeDto): void {
    this.agir(this.service.prendre(d.id), false);
  }

  repondre(d: DemandeDto, favorable: boolean): void {
    this.agir(d.aDecider ? this.service.decider(d.id, favorable, this.reponse, this.fichier) : this.service.donnerAvis(d.id, favorable, this.reponse), true);
  }

  private agir(action: Observable<DemandeDto>, terminee: boolean): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (d) => {
      this.demandes = (this.demandes ?? []).map((x) => (x.id === d.id ? d : x));
      if (terminee) this.basculer(d);
    });
  }
}
