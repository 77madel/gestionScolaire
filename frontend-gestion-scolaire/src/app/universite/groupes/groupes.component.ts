import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, map, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { AnneeDto, GroupeDetailDto, GroupeDto, GroupeSaisieDto, TypeGroupe } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';

/** Groupes d'une formation pour l'année choisie, et répartition des inscrits. */
@Component({
  selector: 'app-groupes-universite',
  imports: [FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './groupes.component.html',
  styleUrls: ['../universite.scss'],
})
export class GroupesComponent implements OnInit {
  annee: AnneeDto | null = null;
  formations: FormationDto[] = [];
  groupes: GroupeDto[] = [];
  formationId = '';
  chargement = false;
  enregistrement = false;
  erreur = '';
  saisie: GroupeSaisieDto | null = null;
  detail: GroupeDetailDto | null = null;
  etudiantChoisi = '';
  readonly types: TypeGroupe[] = ['CM', 'TD', 'TP'];

  constructor(readonly scolarite: ScolariteService, private universite: UniversiteService) {}

  ngOnInit(): void {
    this.universite.formations().subscribe({
      next: (formations) => {
        this.formations = formations.filter((f) => !f.archivee);
        this.formationId = this.formations[0]?.id ?? '';
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get modifiable(): boolean {
    return this.scolarite.peut('GROUPES_GERER') && !!this.annee && this.annee.etat !== 'CLOTUREE';
  }

  get semestres(): number[] {
    const formation = this.formations.find((f) => f.id === this.formationId);
    return Array.from({ length: formation?.nombreSemestres ?? 0 }, (_, i) => i + 1);
  }

  get lignes(): GroupeDto[] {
    return this.groupes.filter((g) => g.formationId === this.formationId);
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.fermer();
    this.charger();
  }

  charger(): void {
    if (!this.annee) return;
    this.chargement = true;
    this.scolarite
      .groupes(this.annee.id)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (g) => (this.groupes = g), error: (e: Error) => (this.erreur = e.message) });
  }

  fermer(): void {
    this.saisie = null;
    this.detail = null;
    this.erreur = '';
  }

  nouveau(): void {
    if (!this.annee) return;
    this.fermer();
    this.saisie = { anneeId: this.annee.id, formationId: this.formationId, semestre: 1, type: 'TD', code: '', capacite: 40 };
  }

  modifier(groupe: GroupeDto): void {
    this.fermer();
    this.saisie = { ...groupe };
  }

  enregistrer(): void {
    if (!this.saisie) return;
    this.enregistrement = true;
    this.erreur = '';
    this.scolarite
      .enregistrerGroupe(this.saisie)
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({
        next: () => {
          this.fermer();
          this.charger();
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  supprimer(groupe: GroupeDto): void {
    executer(confirmer(`Supprimer le groupe « ${groupe.code} » ?`, 'Supprimer').pipe(switchMap(() => this.scolarite.supprimerGroupe(groupe.id))), () => {
      this.fermer();
      this.charger();
    });
  }

  ouvrir(groupe: GroupeDto): void {
    executer(this.scolarite.groupe(groupe.id), (d) => {
      this.fermer();
      this.afficher(d);
    });
  }

  /** Un groupe complet demande un motif ; il est enregistré avec l'étudiant. */
  affecter(): void {
    if (!this.detail || !this.etudiantChoisi) return;
    const { groupe } = this.detail;
    const etudiant = this.etudiantChoisi;
    const action =
      groupe.effectif < groupe.capacite
        ? this.scolarite.affecter(groupe.id, etudiant, null)
        : demanderTexte(`Le groupe est complet (${groupe.capacite} places). Motif de la dérogation ?`, 'Ajouter quand même', 500).pipe(
            switchMap((motif) => this.scolarite.affecter(groupe.id, etudiant, motif))
          );
    executer(action, (d) => this.afficher(d));
  }

  retirer(inscriptionId: string): void {
    if (this.detail) executer(this.scolarite.retirer(this.detail.groupe.id, inscriptionId), (d) => this.afficher(d));
  }

  repartir(groupe: GroupeDto): void {
    const { anneeId, formationId, semestre, type } = groupe;
    executer(
      confirmer(`Répartir les étudiants dans les groupes de ${type} ?`, 'Répartir',
        `Semestre ${semestre} : chaque inscrit sans groupe va dans le groupe le moins rempli. Les affectations déjà faites ne changent pas.`).pipe(
        switchMap(() => this.scolarite.repartir({ anneeId, formationId, semestre, type })),
        switchMap((resultat) => this.scolarite.groupe(groupe.id).pipe(map((detail) => ({ resultat, detail }))))
      ),
      ({ resultat, detail }) => {
        this.afficher(detail);
        Swal.fire({
          icon: resultat.sansPlace ? 'warning' : 'success',
          title: `${resultat.affectes} étudiant(s) placé(s)`,
          text: resultat.sansPlace ? `${resultat.sansPlace} étudiant(s) sans place : agrandissez un groupe ou créez-en un autre.` : '',
        });
      }
    );
  }

  private afficher(detail: GroupeDetailDto): void {
    this.detail = detail;
    this.etudiantChoisi = '';
    this.charger();
  }
}
