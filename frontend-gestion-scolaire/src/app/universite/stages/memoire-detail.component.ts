import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { confirmer, demanderTexte, executer } from '../confirmation';
import {
  ChoixMemoireDto, DIFFUSIONS, FONCTIONS, FonctionJury, GENRES, MemoireDetailDto, STATUTS_MEMOIRE, SoutenanceSaisie, erreurSoutenance, soutenanceASaisir,
} from './stages.model';
import { StagesService } from './stages.service';

/** Un mémoire, du thème à la bibliothèque. Chacun y voit les actions de son rôle à l'étape en cours. */
@Component({
  selector: 'app-memoire-detail',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './memoire-detail.component.html',
  styleUrls: ['../universite.scss'],
})
export class MemoireDetailComponent implements OnInit {
  detail: MemoireDetailDto | null = null;
  choix: ChoixMemoireDto | null = null;
  ecId: string | null = null;
  directeurId: string | null = null;
  confirme = false;
  rendezVous = { jour: '', compteRendu: '', prochain: '' };
  avis = '';
  soutenance: SoutenanceSaisie | null = null;
  note: number | null = null;
  observations = '';
  envoi = false;
  erreur = '';
  readonly aujourdhui = new Date().toLocaleDateString('en-CA');
  readonly genres = GENRES;
  readonly statuts = STATUTS_MEMOIRE;
  readonly fonctions = Object.entries(FONCTIONS) as [FonctionJury, string][];
  readonly nomFonction = FONCTIONS;
  readonly diffusions = DIFFUSIONS;
  readonly erreurSoutenance = erreurSoutenance;

  constructor(readonly service: StagesService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.route.paramMap.pipe(switchMap((p) => this.service.memoire(p.get('id') ?? ''))).subscribe({
      next: (d) => {
        this.choix = null;
        this.montrer(d);
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  private montrer(d: MemoireDetailDto): void {
    this.detail = d;
    this.soutenance = null;
    this.confirme = false;
    this.rendezVous = { jour: this.aujourdhui, compteRendu: '', prochain: '' };
    this.avis = '';
    this.note = d.memoire.soutenance?.note ?? null;
    this.observations = d.memoire.soutenance?.observations ?? '';
    if ((d.droits.decider || d.droits.planifier) && !this.choix) {
      this.service.choix(d.memoire.id).subscribe({ next: (c) => this.proposer(c), error: (e: Error) => (this.erreur = e.message) });
    } else if (this.choix) {
      this.proposer(this.choix);
    }
  }

  private proposer(c: ChoixMemoireDto): void {
    this.choix = c;
    const m = this.detail!.memoire;
    this.ecId = m.ecId ?? c.cours.find((x) => x.propose)?.id ?? null;
    this.directeurId = m.directeurId ?? m.directeurSouhaiteId;
    if (this.detail!.droits.planifier && !m.soutenance) this.soutenance = soutenanceASaisir(m, c.juryMinimum);
  }

  get toutRempli(): boolean {
    return !!this.detail?.conditions.every((c) => c.remplie);
  }

  get finaleDeposee(): boolean {
    return !!this.detail?.versions.some((v) => v.finale);
  }

  valider(): void {
    if (this.ecId && this.directeurId) {
      // Le nombre d'étudiants de chaque directeur a changé : il se relit avec le mémoire.
      this.agir(this.service.valider(this.detail!.memoire.id, this.ecId, this.directeurId, this.confirme), () => (this.choix = null));
    }
  }

  refuser(): void {
    this.agir(demanderTexte('Refuser ce thème ?', 'Refuser', 500, 'Ce que l’étudiant doit corriger').pipe(switchMap((motif) => this.service.refuser(this.detail!.memoire.id, motif))));
  }

  noterRendezVous(): void {
    const r = this.rendezVous;
    this.agir(this.service.noterRendezVous(this.detail!.memoire.id, r.jour, r.compteRendu, r.prochain));
  }

  donnerAvis(favorable: boolean): void {
    this.agir(this.service.donnerAvis(this.detail!.memoire.id, favorable, this.avis));
  }

  autoriser(): void {
    this.agir(confirmer('Autoriser la soutenance ?', 'Autoriser', 'L’étudiant ne pourra plus déposer de version avant de soutenir.')
      .pipe(switchMap(() => this.service.autoriser(this.detail!.memoire.id, null))));
  }

  deroger(): void {
    this.agir(demanderTexte('Autoriser malgré les conditions manquantes ?', 'Autoriser', 500, 'Motif de la dérogation')
      .pipe(switchMap((motif) => this.service.autoriser(this.detail!.memoire.id, motif))));
  }

  retirerAutorisation(): void {
    this.agir(demanderTexte('Retirer l’autorisation de soutenir ?', 'Retirer', 500, 'Motif').pipe(switchMap((motif) => this.service.retirerAutorisation(this.detail!.memoire.id, motif))));
  }

  deplacer(): void {
    this.soutenance = soutenanceASaisir(this.detail!.memoire, this.choix?.juryMinimum ?? 1);
  }

  planifier(): void {
    if (this.soutenance) this.agir(this.service.planifier(this.detail!.memoire.id, this.soutenance));
  }

  noter(): void {
    if (this.note !== null) this.agir(this.service.noter(this.detail!.memoire.id, this.note, this.observations));
  }

  transmettre(): void {
    this.agir(confirmer('Remettre la version finale à la bibliothèque ?', 'Remettre', 'La note et la version finale ne changeront plus.')
      .pipe(switchMap(() => this.service.transmettre(this.detail!.memoire.id))));
  }

  private agir(action: Observable<MemoireDetailDto>, avant: () => void = () => undefined): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (d) => {
      avant();
      this.montrer(d);
    });
  }
}
