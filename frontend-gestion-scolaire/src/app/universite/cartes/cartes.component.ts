import { DatePipe } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EMPTY, Subject, catchError, debounceTime, filter, finalize, switchMap } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EleveService } from '@core';
import { CarteEleveParametrageComponent } from '../../ecole/cartes-eleves/parametrage/carte-eleve-parametrage.component';
import { aujourdHui } from '../bornes-dates';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, executer } from '../confirmation';
import { AnneeDto, CarteDto, CartesDto, SuiviCarte } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { PagesComponent } from '../pages.component';

const SUIVIS: Record<SuiviCarte, { libelle: string; badge: string }> = {
  A_IMPRIMER: { libelle: 'À imprimer', badge: 'badge-statut badge-statut--orange' },
  A_REIMPRIMER: { libelle: 'À réimprimer : dossier modifié', badge: 'badge-statut badge-statut--orange' },
  PERDUE: { libelle: 'À refaire : carte perdue', badge: 'badge-statut badge-statut--rouge' },
  IMPRIMEE: { libelle: 'Imprimée', badge: 'badge-statut badge-statut--vert' },
};

/** Au-delà, le serveur refuse : un fichier trop gros ne s'ouvre pas partout. */
const MAXIMUM_PAR_FICHIER = 100;

/** Cartes d'étudiant : une par inscription validée (EF-DOS-03, EF-DOS-04, PR-11). */
@Component({
  selector: 'app-cartes',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent, CarteEleveParametrageComponent, PagesComponent],
  templateUrl: './cartes.component.html',
  styleUrls: ['../universite.scss'],
})
export class CartesComponent {
  onglet: 'cartes' | 'apparence' = 'cartes';
  annee: AnneeDto | null = null;
  donnees: CartesDto | null = null;
  chargement = false;
  erreur = '';
  recherche = '';
  formationId = '';
  suivi: SuiviCarte | 'TOUTES_A_FAIRE' | '' = '';
  page = 0;
  formations: [string, string][] = [];
  /** Gardées d'une page à l'autre, par inscription. */
  choisies = new Map<string, CarteDto>();
  photoEnCours = '';
  readonly suivis = SUIVIS;
  readonly codesSuivi = Object.keys(SUIVIS) as SuiviCarte[];
  readonly maximum = MAXIMUM_PAR_FICHIER;

  /** Une réponse dépassée par une nouvelle recherche est ignorée. */
  private readonly demandes = new Subject<void>();

  constructor(readonly scolarite: ScolariteService, private eleves: EleveService) {
    this.demandes
      .pipe(
        debounceTime(250),
        filter(() => !!this.annee),
        switchMap(() => {
          this.chargement = true;
          this.erreur = '';
          const suivi: SuiviCarte[] = this.suivi === 'TOUTES_A_FAIRE' ? this.codesSuivi.filter((s) => s !== 'IMPRIMEE') : this.suivi ? [this.suivi] : [];
          return this.scolarite.cartes(this.annee!.id, { recherche: this.recherche.trim(), formation: this.formationId, suivi, page: this.page }).pipe(
            catchError((e: Error) => {
              this.erreur = e.message;
              return EMPTY;
            }),
            finalize(() => (this.chargement = false))
          );
        }),
        takeUntilDestroyed()
      )
      .subscribe((d) => {
        this.donnees = d;
        this.formations = Object.entries(d.formations);
      });
  }

  get modifiable(): boolean {
    return this.scolarite.peut('CARTES_GERER') && !!this.annee && this.annee.etat !== 'CLOTUREE' && this.annee.dateFin >= aujourdHui();
  }

  /** Tant que le site n'est pas en ligne, un téléphone ne peut pas ouvrir l'adresse du QR code. */
  get adresseLocale(): boolean {
    return /^https?:\/\/(localhost|127\.|192\.168\.|10\.)/.test(this.donnees?.adresse ?? '');
  }

  get lignes(): CarteDto[] {
    return this.donnees?.cartes ?? [];
  }

  verOnglet(onglet: 'cartes' | 'apparence'): void {
    this.onglet = onglet;
    // Le réglage de la photo change les cartes que l'on peut éditer.
    if (onglet === 'cartes') this.charger();
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.formationId = '';
    this.filtrer();
  }

  // --- Sélection ---

  selectionnable(c: CarteDto): boolean {
    return this.modifiable && (c.photo || !this.donnees?.photoExigee);
  }

  basculer(c: CarteDto): void {
    if (!this.choisies.delete(c.inscriptionId)) this.choisies.set(c.inscriptionId, c);
  }

  get toutesChoisies(): boolean {
    const possibles = this.lignes.filter((c) => this.selectionnable(c));
    return possibles.length > 0 && possibles.every((c) => this.choisies.has(c.inscriptionId));
  }

  basculerToutes(): void {
    const retirer = this.toutesChoisies;
    this.lignes.filter((c) => this.selectionnable(c)).forEach((c) => (retirer ? this.choisies.delete(c.inscriptionId) : this.choisies.set(c.inscriptionId, c)));
  }

  /** Changer le filtre vide la sélection : on n'imprime pas des cartes qu'on ne voit plus. */
  filtrer(): void {
    this.choisies.clear();
    this.aller(0);
  }

  aller(page: number): void {
    this.page = page;
    this.demandes.next();
  }

  // --- Actions ---

  imprimer(): void {
    const cartes = [...this.choisies.values()];
    const nom = cartes.length === 1 ? `carte-${cartes[0].matricule}.pdf` : 'cartes-etudiant.pdf';
    this.scolarite.editerCartes(cartes.map((c) => c.inscriptionId), nom, () => this.charger());
  }

  declarerPerdue(c: CarteDto): void {
    executer(
      confirmer(`Déclarer perdue la carte de ${c.prenom} ${c.nom} ?`, 'Déclarer perdue', 'Son QR code sera aussitôt refusé. Vous pourrez éditer une nouvelle carte.').pipe(
        switchMap(() => this.scolarite.declarerCartePerdue(c.inscriptionId))
      ),
      () => this.charger()
    );
  }

  changerPhoto(c: CarteDto, champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    champ.value = '';
    if (!fichier) return;
    this.photoEnCours = c.eleveId;
    executer(this.eleves.uploaderPhoto(c.eleveId, fichier).pipe(finalize(() => (this.photoEnCours = ''))), () => this.charger());
  }

  private charger(): void {
    this.choisies.clear();
    this.demandes.next();
  }
}
