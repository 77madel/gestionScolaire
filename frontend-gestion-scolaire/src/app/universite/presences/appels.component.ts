import { DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Subscription } from 'rxjs';
import { AuthService, Role } from '@core';
import { aujourdHui, decaler } from '../bornes-dates';
import { groupesDe, heure } from '../planning/planning.model';
import { AppelsLocauxService, maintenant } from './appels-locaux.service';
import { AppelLocal, SeanceAppelDto } from './presences.model';
import { PresencesService } from './presences.service';

/** Séances du jour et état de leur appel : celles de l'enseignant connecté, ou toutes pour le personnel. */
@Component({
  selector: 'app-appels-universite',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './appels.component.html',
  styleUrls: ['../../ecole/appel/appel.component.scss'],
})
export class AppelsComponent implements OnInit, OnDestroy {
  jour = aujourdHui();
  /** Les feuilles à imprimer se préparent quelques jours avant. */
  readonly max = decaler(aujourdHui(), { jours: 7 });
  seances: SeanceAppelDto[] | null = null;
  enAttente: AppelLocal[] = [];
  erreur = '';
  readonly enseignant: boolean;
  readonly heure = heure;
  readonly groupes = groupesDe;
  private adresse?: Subscription;
  private minuterie?: ReturnType<typeof setInterval>;

  constructor(private locaux: AppelsLocauxService, readonly service: PresencesService, private route: ActivatedRoute, auth: AuthService) {
    this.enseignant = auth.sessionValue?.role === Role.ENSEIGNANT;
  }

  ngOnInit(): void {
    // Prépare l'écran de l'appel : il s'ouvrira même si la connexion tombe.
    import('./appel.component').catch(() => undefined);
    this.locaux.envoyer();
    this.enAttente = this.locaux.enAttente;
    this.adresse = this.route.queryParamMap.subscribe((adresse) => {
      this.jour = adresse.get('jour') ?? aujourdHui();
      this.charger();
    });
    this.minuterie = setInterval(() => {
      const avant = this.enAttente.length;
      this.enAttente = this.locaux.enAttente;
      if (this.enAttente.length < avant) this.charger();
    }, 2000);
  }

  ngOnDestroy(): void {
    clearInterval(this.minuterie);
    this.adresse?.unsubscribe();
  }

  aller(jours: number): void {
    this.jour = decaler(this.jour, { jours });
    this.charger();
  }

  charger(): void {
    if (!this.jour) return;
    this.erreur = '';
    this.seances = null;
    const jour = this.jour;
    this.locaux.seances(jour).subscribe({
      next: (s) => {
        if (jour === this.jour) this.seances = s;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  etat(s: SeanceAppelDto): { libelle: string; badge: string } {
    const attente = this.enAttente.find((a) => a.seanceId === s.seance.id);
    if (attente) return attente.refus ? { libelle: 'Envoi refusé', badge: 'badge-statut badge-statut--rouge' } : { libelle: 'En attente d’envoi', badge: 'badge-statut badge-statut--orange' };
    if (s.faitLe) return { libelle: 'Appel fait', badge: 'badge-statut badge-statut--vert' };
    if (!this.ouvert(s)) return { libelle: 'À venir', badge: 'badge-statut badge-statut--gris' };
    return this.ferme(s) ? { libelle: 'Pas fait à temps', badge: 'badge-statut badge-statut--rouge' } : { libelle: 'À faire', badge: 'badge-statut badge-statut--bleu' };
  }

  ferme(s: SeanceAppelDto): boolean {
    return maintenant() > s.limite;
  }

  /** Après le cours, l'enseignant relit l'appel ; le personnel peut encore le saisir ou le corriger, avec un motif. */
  action(s: SeanceAppelDto): string {
    if (!this.ouvert(s) || (this.enseignant && this.ferme(s) && !s.faitLe)) return '';
    if (!s.faitLe) return this.ferme(s) ? 'Saisir l’appel' : 'Faire l’appel';
    return this.enseignant && this.ferme(s) ? 'Voir l’appel' : 'Voir ou corriger';
  }

  ouvert(s: SeanceAppelDto): boolean {
    return maintenant() >= s.ouverture;
  }
}
