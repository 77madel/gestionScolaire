import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { confirmer } from '../confirmation';
import { LIBELLES_TYPE_UNITE, TypeUnite, UniteDto } from '../universite.model';
import { UniversiteService } from '../universite.service';

/** Facultés, instituts et écoles, avec leurs départements. */
@Component({
  selector: 'app-structure-universite',
  imports: [FormsModule, RouterLink, FeatherModule],
  templateUrl: './structure.component.html',
  styleUrls: ['../universite.scss'],
})
export class StructureComponent implements OnInit {
  unites: UniteDto[] = [];
  chargement = true;
  enregistrement = false;
  erreur = '';
  /** Copie de l'unité en cours de saisie, null si le formulaire est fermé. */
  saisie: UniteDto | null = null;
  readonly libelles = LIBELLES_TYPE_UNITE;
  readonly types = Object.keys(LIBELLES_TYPE_UNITE) as TypeUnite[];

  constructor(readonly universite: UniversiteService) {}

  ngOnInit(): void {
    this.charger();
  }

  /** Unités principales suivies chacune de ses départements. */
  get lignes(): UniteDto[] {
    return this.principales.flatMap((u) => [u, ...this.unites.filter((d) => d.parentId === u.id)]);
  }

  get principales(): UniteDto[] {
    return this.unites.filter((u) => !u.parentId);
  }

  get parentsPossibles(): UniteDto[] {
    return this.principales.filter((u) => (!u.archivee || u.id === this.saisie?.parentId) && u.id !== this.saisie?.id);
  }

  charger(): void {
    this.universite
      .unites()
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (u) => (this.unites = u), error: (e: Error) => (this.erreur = e.message) });
  }

  nouvelle(type: TypeUnite, parentId: string | null = null): void {
    this.erreur = '';
    this.saisie = { type, parentId, code: '', intitule: '', archivee: false };
  }

  modifier(unite: UniteDto): void {
    this.erreur = '';
    this.saisie = { ...unite };
  }

  enregistrer(): void {
    if (!this.saisie) return;
    const unite = { ...this.saisie, parentId: this.saisie.type === 'DEPARTEMENT' ? this.saisie.parentId : null };
    this.enregistrement = true;
    this.erreur = '';
    this.universite
      .enregistrerUnite(unite)
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({
        next: () => {
          this.saisie = null;
          this.charger();
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  archiver(unite: UniteDto): void {
    this.executer(this.universite.archiverUnite(unite.id as string, !unite.archivee));
  }

  supprimer(unite: UniteDto): void {
    this.executer(
      confirmer(`Supprimer « ${unite.intitule} » ?`, 'Supprimer').pipe(
        switchMap(() => this.universite.supprimerUnite(unite.id as string))
      )
    );
  }

  private executer(action: Observable<unknown>): void {
    action.subscribe({
      next: () => this.charger(),
      error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message }),
    });
  }
}
