import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { AssiduiteEtudiantDto, AssiduiteSemestreDto, NIVEAUX_ASSIDUITE, ReglagePresenceDto } from './presences.model';
import { PresencesService } from './presences.service';

/** Assiduité d'un semestre par étudiant et par cours, et règles fixées par la direction (EF-PRE-06, EF-PRE-07). */
@Component({
  selector: 'app-assiduite',
  imports: [DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './assiduite.component.html',
  styleUrls: ['../universite.scss'],
})
export class AssiduiteComponent implements OnInit {
  annee: AnneeDto | null = null;
  formations: FormationDto[] = [];
  formationId = '';
  semestre = 1;
  donnees: AssiduiteSemestreDto | null = null;
  recherche = '';
  ouvert = '';
  chargement = false;
  erreur = '';
  reglage: ReglagePresenceDto | null = null;
  avecSeuils = false;
  readonly niveaux = NIVEAUX_ASSIDUITE;

  constructor(private service: PresencesService, private universite: UniversiteService, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.universite.formations().subscribe({
      next: (formations) => {
        this.formations = formations.filter((f) => !f.archivee);
        this.formationId = this.formations[0]?.id ?? '';
        this.charger();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get semestres(): number[] {
    return Array.from({ length: this.formations.find((f) => f.id === this.formationId)?.nombreSemestres ?? 0 }, (_, i) => i + 1);
  }

  get lignes(): AssiduiteEtudiantDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.donnees?.etudiants ?? []).filter((e) => `${e.nom} ${e.prenom} ${e.nom} ${e.matricule}`.toLowerCase().includes(mot));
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
    if (!this.annee || !this.formationId) return;
    this.chargement = true;
    this.erreur = '';
    this.ouvert = '';
    this.service.assiduite(this.annee.id, this.formationId, this.semestre).pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
  }

  // --- Règles ---

  modifierReglage(r: ReglagePresenceDto): void {
    this.reglage = { ...r };
    this.avecSeuils = r.seuilExclusion !== null;
  }

  get seuilsValides(): boolean {
    const { seuilAlerte, seuilExclusion } = this.reglage ?? {};
    return !this.avecSeuils || (!!seuilAlerte && !!seuilExclusion && seuilAlerte < seuilExclusion);
  }

  regler(): void {
    if (!this.reglage) return;
    executer(this.service.regler(this.avecSeuils ? this.reglage : { ...this.reglage, seuilAlerte: null, seuilExclusion: null }), () => {
      this.reglage = null;
      this.charger();
    });
  }
}
