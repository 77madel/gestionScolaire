import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import { Bornes, bornesCampagne } from '../bornes-dates';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, executer } from '../confirmation';
import { AnneeDto, CampagneDto, CampagneSaisieDto, niveauxDe, totalClassement } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';

/** Pièces proposées à la création ; la liste se modifie librement. */
const PIECES_HABITUELLES = ['Copie légalisée du diplôme', 'Relevé de notes du diplôme', 'Extrait d’acte de naissance'];

/** Campagnes d'admission de l'année choisie. */
@Component({
  selector: 'app-campagnes',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './campagnes.component.html',
  styleUrls: ['../universite.scss'],
})
export class CampagnesComponent implements OnInit {
  annee: AnneeDto | null = null;
  campagnes: CampagneDto[] = [];
  formations: FormationDto[] = [];
  chargement = false;
  enregistrement = false;
  erreur = '';
  saisie: CampagneSaisieDto | null = null;
  bornes: Bornes = { min: '', max: '' };
  adresse = '';
  copiee = false;
  readonly totalClassement = totalClassement;

  constructor(readonly scolarite: ScolariteService, private universite: UniversiteService) {}

  ngOnInit(): void {
    this.scolarite.adressePublique().subscribe({
      next: (a) => (this.adresse = `${window.location.origin}/#/candidature/${a.identifiant}`),
      error: (e: Error) => (this.erreur = e.message),
    });
    this.universite.formations().subscribe({
      next: (f) => (this.formations = f.filter((x) => !x.archivee)),
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get enLigne(): boolean {
    return this.campagnes.some((c) => c.enLigne);
  }

  copier(): void {
    navigator.clipboard?.writeText(this.adresse).then(() => (this.copiee = true));
  }

  get modifiable(): boolean {
    return this.scolarite.peut('ADMISSIONS_GERER') && !!this.annee && this.annee.etat !== 'CLOTUREE';
  }

  get niveaux(): number[] {
    return niveauxDe(this.formations.find((f) => f.id === this.saisie?.formationId)?.nombreSemestres ?? 2);
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.bornes = bornesCampagne(annee);
    this.saisie = null;
    this.charger();
  }

  charger(): void {
    if (!this.annee) return;
    this.chargement = true;
    this.scolarite
      .campagnes(this.annee.id)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (c) => (this.campagnes = c), error: (e: Error) => (this.erreur = e.message) });
  }

  nouvelle(): void {
    if (!this.annee) return;
    this.erreur = '';
    this.saisie = {
      anneeId: this.annee.id, formationId: '', niveau: 1, debut: '', fin: '', capacite: 100,
      pieces: PIECES_HABITUELLES.map((intitule) => ({ intitule, obligatoire: true })),
      enLigne: false,
      classement: { moyenne: 100, mention: 0, serie: 0, anciennete: 0, seriesPreferees: null },
    };
  }

  modifier(campagne: CampagneDto): void {
    this.erreur = '';
    this.saisie = { ...campagne, pieces: campagne.pieces.map((p) => ({ ...p })), classement: { ...campagne.classement } };
  }

  ajouterPiece(): void {
    this.saisie?.pieces.push({ intitule: '', obligatoire: true });
  }

  enregistrer(): void {
    if (!this.saisie) return;
    this.enregistrement = true;
    this.erreur = '';
    this.scolarite
      .enregistrerCampagne(this.saisie)
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({
        next: () => {
          this.saisie = null;
          this.charger();
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  supprimer(campagne: CampagneDto): void {
    executer(
      confirmer(`Supprimer la campagne « ${campagne.formationIntitule} » ?`, 'Supprimer').pipe(
        switchMap(() => this.scolarite.supprimerCampagne(campagne.id))
      ),
      () => this.charger()
    );
  }
}
