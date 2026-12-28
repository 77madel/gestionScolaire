import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, of, switchMap } from 'rxjs';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { AnneeDto, GroupeDto, TypeGroupe } from '../scolarite.model';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { AffectationCoursDto, AffectationSaisieDto, EcPlanningDto, SemestrePlanningDto, VolumeDto, nommerGroupes } from './planning.model';
import { PlanningService } from './planning.service';
import { DroitsService } from '../droits/droits.service';

interface Ligne {
  ec: EcPlanningDto;
  groupe: GroupeDto;
  volume: VolumeDto;
  affectations: AffectationCoursDto[];
}

/** Qui enseigne quoi à quel groupe, et où en sont les heures (PR-15, EF-EDT-07). */
@Component({
  selector: 'app-affectations-universite',
  imports: [DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './affectations.component.html',
  styleUrls: ['../universite.scss'],
})
export class AffectationsComponent implements OnInit {
  annee: AnneeDto | null = null;
  formations: FormationDto[] = [];
  formationId = '';
  semestre = 1;
  donnees: SemestrePlanningDto | null = null;
  lignes: Ligne[] = [];
  chargement = false;
  erreur = '';
  enseignantId = '';
  ecId = '';
  groupeIds = new Set<string>();
  readonly nommer = nommerGroupes;

  constructor(private service: PlanningService, private universite: UniversiteService, private droits: DroitsService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    const adresse = this.route.snapshot.queryParamMap;
    this.semestre = Number(adresse.get('semestre')) || 1;
    this.universite.formations().subscribe({
      next: (formations) => {
        this.formations = formations.filter((f) => !f.archivee);
        this.formationId = this.formations.find((f) => f.id === adresse.get('formation'))?.id ?? this.formations[0]?.id ?? '';
        this.charger();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get modifiable(): boolean {
    return this.droits.peut('AFFECTATIONS_GERER') && !!this.annee && this.annee.etat !== 'CLOTUREE';
  }

  get semestres(): number[] {
    return Array.from({ length: this.formations.find((f) => f.id === this.formationId)?.nombreSemestres ?? 0 }, (_, i) => i + 1);
  }

  /** Groupes proposés pour l'EC choisi : les types que sa maquette prévoit. */
  get groupesPossibles(): GroupeDto[] {
    const ec = this.donnees?.ecs.find((e) => e.id === this.ecId);
    return ec ? (this.donnees?.groupes ?? []).filter((g) => this.heures(ec, g.type) > 0) : [];
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.charger();
  }

  changerFormation(): void {
    this.semestre = 1;
    this.charger();
  }

  charger(): void {
    this.groupeIds.clear();
    this.ecId = '';
    if (!this.annee || !this.formationId) return;
    this.chargement = true;
    this.erreur = '';
    this.service
      .semestre(this.annee.id, this.formationId, this.semestre)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (d) => this.afficher(d), error: (e: Error) => (this.erreur = e.message) });
  }

  basculer(groupeId: string): void {
    if (!this.groupeIds.delete(groupeId)) this.groupeIds.add(groupeId);
  }

  affecter(): void {
    const affectation: AffectationSaisieDto = { enseignantId: this.enseignantId, ecId: this.ecId, groupeIds: [...this.groupeIds], derogation: null };
    const enregistrer = this.service.charge(affectation).pipe(
      switchMap((c) =>
        c.maximum !== null && c.apres > c.maximum && c.apres > c.avant
          ? demanderTexte(`Ce service passerait à ${c.apres.toLocaleString('fr-FR')} h, pour une charge maximale de ${c.maximum} h. Pourquoi la dépasser ?`, 'Affecter quand même', 500)
          : of(null)
      ),
      switchMap((derogation) => this.service.affecter({ ...affectation, derogation }))
    );
    executer(enregistrer, () => this.charger());
  }

  retirer(affectation: AffectationCoursDto): void {
    executer(confirmer(`Retirer ${affectation.enseignant} ?`, 'Retirer').pipe(switchMap(() => this.service.retirerAffectation(affectation.id))), () => this.charger());
  }

  private afficher(donnees: SemestrePlanningDto): void {
    this.donnees = donnees;
    this.lignes = donnees.ecs.flatMap((ec) =>
      donnees.groupes.flatMap((groupe) => {
        const volume = donnees.volumes.find((v) => v.ecId === ec.id && v.groupeId === groupe.id);
        const affectations = donnees.affectations.filter((a) => a.ecId === ec.id && a.groupeId === groupe.id);
        return volume && (volume.prevues || volume.planifiees || affectations.length) ? [{ ec, groupe, volume, affectations }] : [];
      })
    );
  }

  private heures(ec: EcPlanningDto, type: TypeGroupe): number {
    return { CM: ec.heuresCm, TD: ec.heuresTd, TP: ec.heuresTp }[type];
  }
}
