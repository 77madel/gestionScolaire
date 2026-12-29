import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { environment } from '../../../environments/environment';

/** Une université vue par le SUPER_ADMIN : des totaux, jamais un étudiant ni une note. */
export interface FicheUniversiteDto {
  id: string;
  nom: string;
  active: boolean;
  /** Années ouvertes, dont viennent les étudiants et les inscriptions en attente ; null s'il n'y en a pas. */
  annees: string | null;
  etudiants: number;
  inscriptionsEnAttente: number;
  facultes: number;
  departements: number;
  formations: number;
  enseignants: number;
  comptes: number;
  derniereConnexion: string | null;
}

export type FiltreUniversites = 'TOUTES' | 'SURVEILLER' | 'DESACTIVEES';

const JOURS_SANS_CONNEXION = 30;

/** Ce qui laisse penser qu'une université active a besoin d'aide. */
export function alertes(u: FicheUniversiteDto, maintenant = new Date()): string[] {
  if (!u.active) return [];
  const jours = u.derniereConnexion ? Math.floor((maintenant.getTime() - new Date(u.derniereConnexion).getTime()) / 86_400_000) : null;
  return [
    ...(u.annees ? [] : ['Aucune année ouverte']),
    ...(jours === null ? ['Jamais connectée'] : jours >= JOURS_SANS_CONNEXION ? [`Sans connexion depuis ${jours} jours`] : []),
  ];
}

export function filtrer(universites: FicheUniversiteDto[], filtre: FiltreUniversites, recherche: string): FicheUniversiteDto[] {
  const simple = (texte: string) => texte.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().trim();
  return universites.filter((u) => simple(u.nom).includes(simple(recherche))
    && (filtre === 'TOUTES' || (filtre === 'DESACTIVEES' ? !u.active : alertes(u).length > 0)));
}

/** Un résumé de la plateforme, puis une fiche de chiffres par université, pour le super administrateur. */
@Component({
  selector: 'app-universites-plateforme',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './universites.component.html',
  styleUrls: ['../universite.scss', './universites.scss'],
})
export class UniversitesPlateformeComponent implements OnInit {
  universites: FicheUniversiteDto[] = [];
  resume: { titre: string; valeur: number; detail: string; icone: string }[] = [];
  filtres: { code: FiltreUniversites; libelle: string; nombre: number }[] = [];
  filtre: FiltreUniversites = 'TOUTES';
  recherche = '';
  chargement = true;
  erreur = '';
  readonly alertes = alertes;

  constructor(private http: HttpClient) {}

  ngOnInit(): void {
    this.http
      .get<FicheUniversiteDto[]>(`${environment.apiUrl}/statistiques/plateforme/universites`)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (u) => this.afficher(u), error: (e: Error) => (this.erreur = e.message) });
  }

  get visibles(): FicheUniversiteDto[] {
    return filtrer(this.universites, this.filtre, this.recherche);
  }

  initiales(nom: string): string {
    return nom.split(/[\s'’-]+/).filter((mot) => mot.length > 2).slice(0, 2).map((mot) => mot[0]).join('').toUpperCase();
  }

  private afficher(universites: FicheUniversiteDto[]): void {
    this.universites = universites;
    const total = (champ: 'etudiants' | 'inscriptionsEnAttente' | 'enseignants' | 'comptes' | 'formations') => universites.reduce((somme, u) => somme + u[champ], 0);
    const actives = universites.filter((u) => u.active).length;
    this.resume = [
      { titre: 'Universités actives', valeur: actives, detail: `sur ${universites.length} inscrites`, icone: 'home' },
      { titre: 'Étudiants inscrits', valeur: total('etudiants'), detail: `${total('inscriptionsEnAttente')} inscriptions en attente`, icone: 'users' },
      { titre: 'Enseignants', valeur: total('enseignants'), detail: `pour ${total('formations')} formations`, icone: 'user-check' },
      { titre: 'Comptes actifs', valeur: total('comptes'), detail: 'tous rôles confondus', icone: 'key' },
    ];
    this.filtres = [
      { code: 'TOUTES', libelle: 'Toutes', nombre: universites.length },
      { code: 'SURVEILLER', libelle: 'À surveiller', nombre: filtrer(universites, 'SURVEILLER', '').length },
      { code: 'DESACTIVEES', libelle: 'Désactivées', nombre: universites.length - actives },
    ];
  }
}
