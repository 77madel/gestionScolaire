import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { AnneeDto } from '../scolarite.model';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { ETATS_EC, ETATS_UE, ResultatDto, ResultatEcDto, ResultatEtudiantDto, ResultatUeDto, ResultatsSemestreDto } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

/** Étudiants qui repassent un EC. */
interface Repassage {
  code: string;
  intitule: string;
  etudiants: { etudiant: ResultatEtudiantDto; ec: ResultatEcDto }[];
}

/** Moyennes et crédits d'un semestre avant le jury, et liste de rattrapage (EF-EVA-12). */
@Component({
  selector: 'app-moyennes',
  imports: [DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './moyennes.component.html',
  styleUrls: ['../universite.scss', './evaluations.scss'],
})
export class MoyennesComponent implements OnInit {
  annee: AnneeDto | null = null;
  formations: FormationDto[] = [];
  formationId = '';
  semestre = 1;
  donnees: ResultatsSemestreDto | null = null;
  vue: 'moyennes' | 'rattrapage' = 'moyennes';
  recherche = '';
  ouvert = '';
  chargement = false;
  erreur = '';
  readonly etatsUe = ETATS_UE;
  readonly etatsEc = ETATS_EC;

  constructor(private service: EvaluationsService, private universite: UniversiteService) {}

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

  /** UE suivies par au moins un étudiant, options comprises. */
  get ues(): string[] {
    return [...new Set((this.donnees?.etudiants ?? []).flatMap((e) => e.session1.ues.map((ue) => ue.code)))].sort();
  }

  get lignes(): ResultatEtudiantDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.donnees?.etudiants ?? []).filter((e) => `${e.nom} ${e.prenom} ${e.nom} ${e.matricule}`.toLowerCase().includes(mot));
  }

  get repassages(): Repassage[] {
    const parEc = new Map<string, Repassage>();
    for (const etudiant of this.donnees?.etudiants ?? []) {
      for (const ec of etudiant.session1.ues.flatMap((ue) => ue.ecs).filter((x) => x.aRepasser)) {
        const ligne = parEc.get(ec.code) ?? { code: ec.code, intitule: ec.intitule, etudiants: [] };
        ligne.etudiants.push({ etudiant, ec });
        parEc.set(ec.code, ligne);
      }
    }
    return [...parEc.values()].sort((a, b) => a.code.localeCompare(b.code));
  }

  /** Après le rattrapage s'il a eu lieu, sinon avant. */
  resultat(e: ResultatEtudiantDto): ResultatDto {
    return e.session2 ?? e.session1;
  }

  ue(e: ResultatEtudiantDto, code: string): ResultatUeDto | undefined {
    return this.resultat(e).ues.find((ue) => ue.code === code);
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
    this.service.resultats(this.annee.id, this.formationId, this.semestre).pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
  }

  telecharger(): void {
    if (this.annee) this.service.telechargerRattrapage(this.annee.id, this.formationId, this.semestre);
  }
}
