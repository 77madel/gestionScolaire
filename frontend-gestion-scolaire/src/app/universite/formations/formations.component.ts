import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, forkJoin, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { confirmer } from '../confirmation';
import { Diplome, FormationDto, LIBELLES_DIPLOME, SEMESTRES_PAR_DIPLOME, UniteDto } from '../universite.model';
import { UniversiteService } from '../universite.service';

@Component({
  selector: 'app-formations-universite',
  imports: [FormsModule, RouterLink, FeatherModule],
  templateUrl: './formations.component.html',
  styleUrls: ['../universite.scss'],
})
export class FormationsComponent implements OnInit {
  formations: FormationDto[] = [];
  unites: UniteDto[] = [];
  chargement = true;
  enregistrement = false;
  erreur = '';
  saisie: FormationDto | null = null;
  readonly libelles = LIBELLES_DIPLOME;
  readonly diplomes = Object.keys(LIBELLES_DIPLOME) as Diplome[];

  constructor(readonly universite: UniversiteService) {}

  ngOnInit(): void {
    this.charger();
  }

  get unitesPossibles(): UniteDto[] {
    return this.unites.filter((u) => !u.archivee || u.id === this.saisie?.uniteId);
  }

  charger(): void {
    forkJoin({ formations: this.universite.formations(), unites: this.universite.unites() })
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({
        next: ({ formations, unites }) => {
          this.formations = formations;
          this.unites = unites;
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  nouvelle(): void {
    this.erreur = '';
    this.saisie = {
      uniteId: '', code: '', intitule: '', diplome: 'LICENCE', domaine: null, mention: null, specialite: null,
      nombreSemestres: SEMESTRES_PAR_DIPLOME.LICENCE, archivee: false,
    };
  }

  modifier(formation: FormationDto): void {
    this.erreur = '';
    this.saisie = { ...formation };
  }

  /** Le nombre de semestres habituel du diplôme n'est proposé qu'à la création. */
  choisirDiplome(diplome: Diplome): void {
    if (this.saisie && !this.saisie.id) {
      this.saisie.nombreSemestres = SEMESTRES_PAR_DIPLOME[diplome];
    }
  }

  enregistrer(): void {
    if (!this.saisie) return;
    this.enregistrement = true;
    this.erreur = '';
    this.universite
      .enregistrerFormation(this.saisie)
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({
        next: () => {
          this.saisie = null;
          this.charger();
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  archiver(formation: FormationDto): void {
    this.executer(this.universite.archiverFormation(formation.id as string, !formation.archivee));
  }

  supprimer(formation: FormationDto): void {
    this.executer(
      confirmer(`Supprimer « ${formation.intitule} » ?`, 'Supprimer').pipe(
        switchMap(() => this.universite.supprimerFormation(formation.id as string))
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
