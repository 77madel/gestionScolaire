import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { decaler } from '../bornes-dates';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { FormulaireSeanceComponent } from './formulaire-seance.component';
import { GrilleSemaineComponent } from './grille-semaine.component';
import { NavigationSemaineComponent } from './navigation-semaine.component';
import { Blocage, FiltrePlanning, IndisponibiliteDto, PlanningDto, RattrapageDto, STATUTS_SEANCE, SeanceDto, SemestrePlanningDto, groupesDe, heure, nommerGroupes } from './planning.model';
import { PlanningService } from './planning.service';
import { PropositionPlanningComponent } from './proposition-planning.component';
import { blocages, semaineInitiale } from './semaine';
import { DroitsService } from '../droits/droits.service';

type Vue = 'formation' | 'enseignant' | 'salle';

/** Emploi du temps de la semaine : par formation et groupe, par enseignant ou par salle. */
@Component({
  selector: 'app-planning-universite',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent, GrilleSemaineComponent, NavigationSemaineComponent, FormulaireSeanceComponent, PropositionPlanningComponent],
  templateUrl: './planning.component.html',
  styleUrls: ['../universite.scss'],
})
export class PlanningComponent implements OnInit {
  annee: AnneeDto | null = null;
  formations: FormationDto[] = [];
  vue: Vue = 'formation';
  formationId = '';
  semestre = 1;
  groupeId = '';
  enseignantId = '';
  salleId = '';
  lundi = '';
  donnees: SemestrePlanningDto | null = null;
  planning: PlanningDto | null = null;
  indisponibilites: IndisponibiliteDto[] = [];
  chargement = false;
  erreur = '';
  choisie: SeanceDto | null = null;
  formulaire: { donnees: SemestrePlanningDto; seance: SeanceDto | null; suivantes: boolean; depart: { date: string; heure: string } | null } | null = null;
  enseignantDuFormulaire = '';
  rattrapage: RattrapageDto | null = null;
  proposition = false;
  readonly statuts = STATUTS_SEANCE;
  readonly heure = heure;
  readonly groupes = groupesDe;
  readonly nommer = nommerGroupes;

  constructor(private service: PlanningService, private universite: UniversiteService, private droits: DroitsService) {}

  ngOnInit(): void {
    this.universite.formations().subscribe({
      next: (formations) => {
        this.formations = formations.filter((f) => !f.archivee);
        this.formationId = this.formations[0]?.id ?? '';
        this.chargerSemestre();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
    this.service.indisponibilites().subscribe({ next: (i) => (this.indisponibilites = i) });
  }

  get modifiable(): boolean {
    return this.droits.peut('PLANNING_GERER') && !!this.annee && this.annee.etat !== 'CLOTUREE';
  }

  get semestres(): number[] {
    return Array.from({ length: this.formations.find((f) => f.id === this.formationId)?.nombreSemestres ?? 0 }, (_, i) => i + 1);
  }

  /** Moments où l'enseignant affiché, ou celui du formulaire, n'est pas disponible. */
  get blocages(): Blocage[] {
    const enseignant = this.formulaire ? this.enseignantDuFormulaire : this.vue === 'enseignant' ? this.enseignantId : '';
    return blocages(this.indisponibilites.filter((i) => i.enseignantId === enseignant), this.lundi);
  }

  get filtre(): FiltrePlanning {
    const formation = this.vue === 'formation';
    return {
      annee: this.annee?.id ?? '', du: this.lundi, au: decaler(this.lundi, { jours: 6 }),
      formation: formation ? this.formationId : null, semestre: formation ? this.semestre : null, groupe: formation ? this.groupeId : null,
      enseignant: this.vue === 'enseignant' ? this.enseignantId : null, salle: this.vue === 'salle' ? this.salleId : null,
    };
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.chargerSemestre();
  }

  changerFormation(): void {
    this.semestre = 1;
    this.chargerSemestre();
  }

  /** Les cours, groupes, enseignants et salles du semestre, puis la semaine à montrer. */
  chargerSemestre(): void {
    this.fermer();
    this.groupeId = '';
    this.planning = null;
    if (!this.annee || !this.formationId) return;
    this.chargement = true;
    this.service
      .semestre(this.annee.id, this.formationId, this.semestre)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({
        next: (d) => {
          this.donnees = d;
          this.enseignantId ||= d.enseignants[0]?.id ?? '';
          this.salleId ||= d.salles[0]?.id ?? '';
          this.lundi = semaineInitiale(d.periode ?? { debut: this.annee!.dateDebut, fin: this.annee!.dateFin });
          this.charger();
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  changerSemaine(lundi: string): void {
    this.lundi = lundi;
    this.choisie = null;
    this.rattrapage = null;
    this.charger();
  }

  charger(): void {
    const filtre = this.filtre;
    if (!filtre.annee || (!filtre.formation && !filtre.enseignant && !filtre.salle)) {
      this.planning = null;
      return;
    }
    this.erreur = '';
    this.service.planning(filtre).subscribe({
      next: (p) => {
        this.planning = p;
        this.choisie = p.seances.find((s) => s.id === this.choisie?.id) ?? null;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  fermer(): void {
    this.erreur = '';
    this.choisie = null;
    this.formulaire = null;
    this.rattrapage = null;
    this.proposition = false;
  }

  choisir(seance: SeanceDto): void {
    this.fermer();
    this.choisie = seance;
  }

  nouvelle(depart: { date: string; heure: string } | null = null): void {
    this.ouvrir(null, false, depart);
  }

  modifier(seance: SeanceDto, suivantes: boolean): void {
    this.ouvrir(seance, suivantes, null);
  }

  enregistree(nombre: number): void {
    this.fermer();
    this.charger();
    Swal.fire({ icon: 'success', title: nombre > 1 ? `${nombre} séances enregistrées` : 'Séance enregistrée', timer: 1600, showConfirmButton: false });
  }

  /** Une séance publiée est annulée avec un motif ; les autres disparaissent. */
  retirer(seance: SeanceDto, suivantes: boolean): void {
    const quoi = suivantes ? 'cette séance et les suivantes' : 'cette séance';
    const action = seance.publiee
      ? demanderTexte(`Annuler ${quoi} ? Indiquez le motif, il sera envoyé aux personnes concernées.`, 'Annuler la séance', 500).pipe(
          switchMap((motif) => this.service.retirer(seance.id, motif, suivantes)))
      : confirmer(`Supprimer ${quoi} ?`, 'Supprimer').pipe(switchMap(() => this.service.retirer(seance.id, null, suivantes)));
    this.agir(action);
  }

  reporter(seance: SeanceDto): void {
    this.agir(demanderTexte('Pourquoi cette séance est-elle reportée ?', 'Reporter', 500, 'Ex. enseignant malade').pipe(
      switchMap((motif) => this.service.reporter(seance.id, motif))));
  }

  declarer(seance: SeanceDto, faite: boolean): void {
    this.agir(this.service.declarer(seance.id, faite));
  }

  preparerRattrapage(seance: SeanceDto): void {
    this.rattrapage = { salleId: seance.salleId, date: '', heureDebut: heure(seance.debut), heureFin: heure(seance.fin), confirme: false };
  }

  rattraper(seance: SeanceDto): void {
    const saisie = this.rattrapage;
    if (!saisie) return;
    this.service.rattraper(seance.id, saisie).subscribe({
      next: () => this.enregistree(1),
      error: (e: Error) => {
        if (!e.message.startsWith('À confirmer')) {
          Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message });
          return;
        }
        executer(confirmer('Enregistrer quand même ?', 'Enregistrer', e.message).pipe(
          switchMap(() => this.service.rattraper(seance.id, { ...saisie, confirme: true }))), () => this.enregistree(1));
      },
    });
  }

  proposer(): void {
    this.fermer();
    this.proposition = true;
  }

  effacerBrouillons(): void {
    const annee = this.annee;
    if (!annee) return;
    executer(
      confirmer('Effacer les séances pas encore publiées ?', 'Effacer', `Toutes celles du semestre ${this.semestre} disparaissent, même celles que vous avez saisies. Les séances publiées restent.`).pipe(
        switchMap(() => this.service.effacerBrouillons(annee.id, this.formationId, this.semestre))),
      () => {
        this.fermer();
        this.charger();
      }
    );
  }

  publier(): void {
    const annee = this.annee;
    const nombre = this.planning?.aPublier ?? 0;
    if (!annee) return;
    executer(
      confirmer(`Publier ${nombre} séance${nombre > 1 ? 's' : ''} ?`, 'Publier',
        `Tout ce qui est nouveau au semestre ${this.semestre} devient visible par les étudiants et les enseignants, qui sont prévenus.`).pipe(
        switchMap(() => this.service.publier(annee.id, this.formationId, this.semestre))),
      () => this.charger()
    );
  }

  /** L'agenda reçoit tout le semestre, le PDF la semaine affichée. */
  telecharger(document: 'pdf' | 'calendrier'): void {
    const periode = this.donnees?.periode;
    this.service.telecharger(document, document === 'calendrier' && periode ? { ...this.filtre, du: periode.debut, au: periode.fin } : this.filtre);
  }

  estTerminee(seance: SeanceDto): boolean {
    return new Date(seance.fin) <= new Date();
  }

  private agir(action: Observable<unknown>): void {
    executer(action, () => this.charger());
  }

  private ouvrir(seance: SeanceDto | null, suivantes: boolean, depart: { date: string; heure: string } | null): void {
    if (!this.annee) return;
    const { formationId, semestre } = seance?.groupes[0] ?? this;
    executer(this.service.semestre(this.annee.id, formationId, semestre), (donnees) => {
      this.fermer();
      this.enseignantDuFormulaire = seance?.enseignantId ?? '';
      this.formulaire = { donnees, seance, suivantes, depart };
      window.scrollTo({ top: 0, behavior: 'smooth' });
    });
  }
}
