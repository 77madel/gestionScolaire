import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { AuthService, Role } from '@core';
import { demanderTexte, executer } from '../confirmation';
import { groupesDe, heure } from '../planning/planning.model';
import { minutes } from '../planning/semaine';
import { AppelsLocauxService, maintenant } from './appels-locaux.service';
import { AppelLocal, AppelSaisieDto, FeuilleAppelDto, LigneAppelDto, STATUTS_PRESENCE, StatutPresence } from './presences.model';
import { PresencesService } from './presences.service';
import { DroitsService } from '../droits/droits.service';

/** Appel d'une séance, sur téléphone ou ordinateur (EF-PRE-01 à 04). */
@Component({
  selector: 'app-appel-universite',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './appel.component.html',
  styleUrls: ['../../ecole/appel/appel.component.scss', './appel.component.scss'],
})
export class AppelComponent implements OnInit {
  feuille: FeuilleAppelDto | null = null;
  /** Saisie restée sur cet appareil, reprise à l'ouverture. */
  local: AppelLocal | null = null;
  motif = '';
  enregistrement = false;
  erreur = '';
  readonly statuts = STATUTS_PRESENCE;
  readonly heure = heure;
  readonly groupes = groupesDe;
  readonly personnel: boolean;

  constructor(private locaux: AppelsLocauxService, private service: PresencesService, private route: ActivatedRoute, private router: Router, auth: AuthService, private droits: DroitsService) {
    this.personnel = auth.sessionValue?.role !== Role.ENSEIGNANT;
  }

  ngOnInit(): void {
    this.charger();
  }

  get jour(): string {
    return this.feuille?.seance.debut.slice(0, 10) ?? '';
  }

  private get passee(): boolean {
    return !!this.feuille && maintenant() > this.feuille.limite;
  }

  /** Après le cours, l'enseignant ne peut plus rien changer. */
  get fermee(): boolean {
    return this.passee && !this.personnel;
  }

  get modifiable(): boolean {
    return !!this.feuille?.modifiable && (this.personnel ? this.droits.peut('APPELS_CORRIGER') : !this.passee);
  }

  get motifExige(): boolean {
    return this.passee && this.personnel;
  }

  get aRemplir(): number {
    return this.compter(null);
  }

  get dureeMax(): number {
    const s = this.feuille?.seance;
    return s ? minutes(heure(s.fin)) - minutes(heure(s.debut)) : 0;
  }

  get retardsValides(): boolean {
    return (this.feuille?.lignes ?? []).every((l) => l.statut !== 'RETARD' || l.minutesRetard === null
      || (Number.isInteger(l.minutesRetard) && l.minutesRetard >= 1 && l.minutesRetard <= this.dureeMax));
  }

  compter(statut: StatutPresence | null): number {
    return this.feuille?.lignes.filter((l) => l.statut === statut).length ?? 0;
  }

  choisir(ligne: LigneAppelDto, statut: StatutPresence): void {
    ligne.statut = statut;
    if (statut !== 'RETARD') ligne.minutesRetard = null;
    this.garder();
  }

  /** Reste à noter les absents et les retards. */
  completer(): void {
    this.feuille?.lignes.filter((l) => !l.statut).forEach((l) => (l.statut = 'PRESENT'));
    this.garder();
  }

  garder(): void {
    if (this.feuille) this.local = this.locaux.garder(this.feuille, this.saisie(false));
  }

  enregistrer(remplacer = false): void {
    const feuille = this.feuille;
    if (!feuille) return;
    this.enregistrement = true;
    this.erreur = '';
    this.locaux.enregistrer(feuille, this.saisie(remplacer)).pipe(finalize(() => (this.enregistrement = false))).subscribe({
      next: (enregistree) => {
        Swal.fire(enregistree
          ? { icon: 'success', title: 'Appel enregistré', timer: 1500, showConfirmButton: false }
          : { icon: 'info', title: 'Pas de connexion', text: 'L’appel est gardé sur cet appareil. Il partira tout seul au retour de la connexion.' });
        this.router.navigate(['/ecole/appel'], { queryParams: { jour: this.jour } });
      },
      error: (e: Error) => {
        this.local = this.locaux.local(feuille.seance.id);
        if (this.local) this.local.refus = e.message;
        // Quelqu'un a peut-être modifié l'appel : on lit sa version, sans toucher à la saisie affichée.
        this.service.feuille(feuille.seance.id).subscribe({
          next: ({ version, faitLe, faitPar }) => Object.assign(feuille, { version, faitLe, faitPar }),
          error: () => undefined,
        });
      },
    });
  }

  /** Reprend ce que le serveur a enregistré. */
  abandonner(): void {
    if (this.feuille) this.locaux.oublier(this.feuille.seance.id);
    this.motif = '';
    this.charger();
  }

  effacer(): void {
    const id = this.feuille?.seance.id;
    if (!id) return;
    executer(demanderTexte('Pourquoi effacer cet appel ? Toutes ses valeurs seront perdues.', 'Effacer', 500, 'Ex. fait pour la mauvaise séance').pipe(
      switchMap((motif) => this.service.effacer(id, motif))), () => this.abandonner());
  }

  private charger(): void {
    this.erreur = '';
    const id = this.route.snapshot.paramMap.get('id') ?? '';
    this.locaux.feuille(id).subscribe({
      next: (f) => {
        this.feuille = f;
        this.local = this.locaux.local(id);
        const saisies = new Map(this.local?.saisie.lignes.map((l) => [l.inscriptionId, l]));
        f.lignes.forEach((l) => {
          const saisie = saisies.get(l.inscriptionId);
          if (saisie) Object.assign(l, { statut: saisie.statut, minutesRetard: saisie.minutesRetard });
        });
        this.motif = this.local?.saisie.motif ?? '';
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  /** version : celle que la personne avait sous les yeux en commençant sa saisie. */
  private saisie(remplacer: boolean): AppelSaisieDto {
    return {
      version: this.local?.saisie.version ?? this.feuille?.version ?? 0,
      remplacer,
      motif: this.motif.trim() || null,
      lignes: (this.feuille?.lignes ?? []).flatMap((l) => (l.statut ? [{ inscriptionId: l.inscriptionId, statut: l.statut, minutesRetard: l.minutesRetard }] : [])),
    };
  }
}
