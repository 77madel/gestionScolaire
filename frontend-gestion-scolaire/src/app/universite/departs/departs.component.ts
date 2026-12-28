import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import { aujourdHui, decaler } from '../bornes-dates';
import { confirmer, executer } from '../confirmation';
import { DepartDto, DepartSaisieDto, EtudiantTrouveDto, LIBELLES_MOTIF_DEPART, MotifDepart, SITUATIONS } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';

/** Aucun choix par défaut : le type et le motif d'un départ se décident (PR-10). */
type Saisie = Omit<DepartSaisieDto, 'type'> & { type: DepartSaisieDto['type'] | null };

/** Sorties, suspensions et réintégrations (EF-DOS-05, EF-DOS-06). */
@Component({
  selector: 'app-departs',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './departs.component.html',
  styleUrls: ['../universite.scss'],
})
export class DepartsComponent implements OnInit {
  departs: DepartDto[] = [];
  chargement = false;
  enregistrement = false;
  erreur = '';
  recherche = '';
  /** Par défaut, seulement ceux qui ne sont pas revenus. */
  tous = false;
  matricule = '';
  etudiant: EtudiantTrouveDto | null = null;
  erreurRecherche = '';
  saisie: Saisie | null = null;
  retour: { depart: DepartDto; date: string; decision: string } | null = null;
  readonly jour = aujourdHui();
  readonly retourMax = decaler(aujourdHui(), { mois: 36 });
  readonly situations = SITUATIONS;
  readonly motifs = LIBELLES_MOTIF_DEPART;

  constructor(readonly scolarite: ScolariteService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.charger();
    const matricule = this.route.snapshot.queryParamMap.get('matricule');
    if (matricule) {
      this.recherche = matricule;
      this.matricule = matricule;
      if (this.scolarite.peut('DEPARTS_GERER')) this.chercher();
    }
  }

  /** L'exclusion est réservée à la direction. */
  get motifsPossibles(): MotifDepart[] {
    return (Object.keys(LIBELLES_MOTIF_DEPART) as MotifDepart[]).filter((m) => m !== 'EXCLUSION' || this.scolarite.peut('DEPARTS_DECIDER'));
  }

  get lignes(): DepartDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return this.departs.filter((d) => (this.tous || !d.dateRetour) && `${d.nom} ${d.prenom} ${d.nom} ${d.matricule}`.toLowerCase().includes(mot));
  }

  /** Le terme est passé sans que le retour ait été décidé. */
  aDecider(d: DepartDto): boolean {
    return !d.dateRetour && !!d.retourPrevu && d.retourPrevu < this.jour;
  }

  // --- Départ ---

  chercher(): void {
    this.etudiant = null;
    this.saisie = null;
    this.erreurRecherche = '';
    this.scolarite.chercherEtudiant(this.matricule.trim()).subscribe({
      next: (e) => {
        this.etudiant = e;
        if (e.situation === 'PRESENT' && e.dateMin) {
          this.saisie = { eleveId: e.eleveId, type: null, motif: null, dateEffet: '', retourPrevu: null, decision: '' };
        }
      },
      error: (e: Error) => (this.erreurRecherche = e.message),
    });
  }

  /** Le lendemain du début : une suspension dure au moins un jour. */
  get retourMin(): string {
    return this.saisie?.dateEffet ? decaler(this.saisie.dateEffet, { jours: 1 }) : '';
  }

  changerType(): void {
    if (!this.saisie) return;
    this.saisie.motif = null;
    this.saisie.retourPrevu = null;
  }

  enregistrer(e: EtudiantTrouveDto): void {
    const saisie = this.saisie as DepartSaisieDto;
    const sortie = saisie.type === 'SORTIE';
    executer(
      confirmer(
        sortie ? `Enregistrer la sortie de ${e.prenom} ${e.nom} ?` : `Suspendre ${e.prenom} ${e.nom} ?`,
        sortie ? 'Enregistrer la sortie' : 'Suspendre',
        sortie
          ? 'Sa carte est annulée et il quitte ses groupes. Seule la direction peut le réintégrer.'
          : 'Il quitte ses groupes et sa carte est refusée au contrôle jusqu’à sa réintégration, décidée par la direction.'
      ).pipe(
        switchMap(() => {
          this.enregistrement = true;
          return this.scolarite.enregistrerDepart(saisie).pipe(finalize(() => (this.enregistrement = false)));
        })
      ),
      () => this.fermer()
    );
  }

  fermer(): void {
    this.etudiant = null;
    this.saisie = null;
    this.retour = null;
    this.matricule = '';
    this.recherche = '';
    this.charger();
  }

  // --- Retour ---

  ouvrirRetour(d: DepartDto): void {
    this.retour = { depart: d, date: this.jour, decision: '' };
  }

  reintegrer(): void {
    if (!this.retour) return;
    this.enregistrement = true;
    executer(
      this.scolarite.reintegrer(this.retour.depart.id, this.retour.date, this.retour.decision).pipe(finalize(() => (this.enregistrement = false))),
      () => this.fermer()
    );
  }

  private charger(): void {
    this.chargement = true;
    this.scolarite
      .departs()
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (d) => (this.departs = d), error: (e: Error) => (this.erreur = e.message) });
  }
}
