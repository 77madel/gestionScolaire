import { DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { confirmer, executer } from '../confirmation';
import { ChampsReglesComponent } from '../evaluations/champs-regles.component';
import { ETATS_EC, ReglesEvaluationDto, ResultatUeDto } from '../evaluations/evaluations.model';
import { DECISIONS, DecisionJury, DeliberationDto, EtudiantJuryDto, SimulationDto, UES_JUGEES, acquise, nomSession, pointsManquants, uesLimites } from './jurys.model';
import { JurysService } from './jurys.service';

export type Vue = 'tous' | 'limites' | 'adecider' | 'ecarts';

/** Étudiants d'une vue de la délibération. */
export function filtrer(etudiants: EtudiantJuryDto[], vue: Vue, recherche: string): EtudiantJuryDto[] {
  const mot = recherche.trim().toLowerCase();
  return etudiants.filter((e) => `${e.nom} ${e.prenom} ${e.nom} ${e.matricule}`.toLowerCase().includes(mot)
    && (vue === 'tous' || (vue === 'limites' && uesLimites(e).length > 0) || (vue === 'adecider' && !e.decision) || (vue === 'ecarts' && (e.points.length > 0 || !!e.motif))));
}

/** Séance du jury : décisions proposées, points de jury, simulation et signature (EF-JUR-03 à 08). */
@Component({
  selector: 'app-deliberation',
  imports: [DecimalPipe, NgTemplateOutlet, FormsModule, RouterLink, ChampsReglesComponent],
  templateUrl: './deliberation.component.html',
  styleUrls: ['../universite.scss', '../evaluations/evaluations.scss'],
})
export class DeliberationComponent implements OnInit {
  donnees: DeliberationDto | null = null;
  vue: Vue = 'tous';
  recherche = '';
  /** Étudiant dont le détail est ouvert, avec la décision et les points en cours de saisie. */
  ouvert = '';
  decision: DecisionJury | null = null;
  motif = '';
  points: { ueId: string; points: number; motif: string } | null = null;
  regles: ReglesEvaluationDto | null = null;
  simulation: SimulationDto | null = null;
  occupe = false;
  erreur = '';
  erreurDetail = '';
  readonly decisions = DECISIONS;
  readonly jugees = UES_JUGEES;
  readonly etatsEc = ETATS_EC;
  readonly acquise = acquise;
  readonly nomSession = nomSession;
  readonly vues: { cle: Vue; libelle: string }[] = [
    { cle: 'tous', libelle: 'Tous' },
    { cle: 'limites', libelle: 'Cas limites' },
    { cle: 'adecider', libelle: 'Sans décision' },
    { cle: 'ecarts', libelle: 'Avec un motif' },
  ];
  private readonly id: string;

  constructor(private service: JurysService, private router: Router, route: ActivatedRoute) {
    this.id = route.snapshot.paramMap.get('id') as string;
  }

  ngOnInit(): void {
    this.service.deliberation(this.id).subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
  }

  get enCours(): boolean {
    return this.donnees?.jury.statut === 'OUVERT';
  }

  get etudiants(): EtudiantJuryDto[] {
    return filtrer(this.donnees?.etudiants ?? [], this.vue, this.recherche);
  }

  nombre(vue: Vue): number {
    return filtrer(this.donnees?.etudiants ?? [], vue, '').length;
  }

  basculer(e: EtudiantJuryDto): void {
    this.ouvert = this.ouvert === e.inscriptionId ? '' : e.inscriptionId;
    this.preparer(e);
  }

  private preparer(e: EtudiantJuryDto): void {
    this.decision = e.decision ?? e.proposee;
    this.motif = e.motif ?? '';
    this.points = null;
    this.erreurDetail = '';
  }

  // --- Points et décisions ---

  saisirPoints(e: EtudiantJuryDto, ue: ResultatUeDto): void {
    const donnes = e.points.find((p) => p.ueId === ue.ueId);
    this.erreurDetail = '';
    this.points = { ueId: ue.ueId, points: donnes?.points ?? pointsManquants(e, ue), motif: donnes?.motif ?? '' };
  }

  pointsDe(e: EtudiantJuryDto, ue: ResultatUeDto): number {
    return e.points.find((p) => p.ueId === ue.ueId)?.points ?? 0;
  }

  enregistrerPoints(e: EtudiantJuryDto, points: number): void {
    const p = this.points;
    if (p) this.enregistrer(this.service.ajouterPoints(this.id, e.inscriptionId, p.ueId, points, p.motif.trim() || null));
  }

  decider(e: EtudiantJuryDto): void {
    if (this.decision) this.enregistrer(this.service.decider(this.id, e.inscriptionId, this.decision, this.decision === e.proposee ? null : this.motif.trim() || null));
  }

  private enregistrer(action: ReturnType<JurysService['decider']>): void {
    this.occupe = true;
    this.erreurDetail = '';
    action.pipe(finalize(() => (this.occupe = false))).subscribe({
      next: (e) => {
        if (this.donnees) this.donnees.etudiants = this.donnees.etudiants.map((x) => (x.inscriptionId === e.inscriptionId ? e : x));
        this.simulation = null;
        this.preparer(e);
      },
      error: (e: Error) => (this.erreurDetail = e.message),
    });
  }

  confirmerTout(): void {
    const n = this.nombre('adecider');
    confirmer(`Confirmer la proposition pour ${n} étudiant${n > 1 ? 's' : ''} ?`, 'Confirmer', 'Vous pourrez encore changer une décision avant la signature.')
      .subscribe(() => executer(this.service.confirmer(this.id), (d) => (this.donnees = d)));
  }

  // --- Simulation (EF-JUR-07) ---

  ouvrirSimulation(): void {
    this.simulation = null;
    if (this.donnees) this.regles = { ...this.donnees.regles };
  }

  simuler(): void {
    if (!this.regles) return;
    this.occupe = true;
    executer(this.service.simuler(this.id, this.regles).pipe(finalize(() => (this.occupe = false))), (s) => (this.simulation = s));
  }

  // --- Fin de séance ---

  suspendre(): void {
    confirmer('Suspendre la délibération ?', 'Suspendre', 'Les décisions déjà prises sont gardées. Les notes pourront de nouveau être corrigées.')
      .subscribe(() => executer(this.service.suspendre(this.id), () => this.router.navigate(['/universite/jurys'])));
  }

  signer(): void {
    confirmer('Signer le procès-verbal ?', 'Signer', 'Les résultats et les décisions ne changeront plus. Seule la direction pourra rouvrir la délibération.')
      .pipe(switchMap(() => this.service.signer(this.id)))
      .subscribe({
        next: (j) => {
          Swal.fire({ icon: 'success', title: `Procès-verbal ${j.pvs[0].numero} signé`, timer: 2000, showConfirmButton: false });
          this.router.navigate(['/universite/jurys']);
        },
        error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message }),
      });
  }
}
