import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, forkJoin, of, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { BornesAnnee, bornesAnnee } from '../bornes-dates';
import { confirmer, executer } from '../confirmation';
import { STATUT_NORMAL } from '../finances/finances.model';
import { FinancesService } from '../finances/finances.service';
import {
  AnneeDetailDto,
  AnneeDto,
  AnneeSaisieDto,
  CalendrierDto,
  ETATS_ANNEE,
  LIBELLES_PERIODE,
  PeriodeDto,
  TarifDto,
  TypePeriode,
  niveauxDe,
} from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';

interface SaisieCalendrier {
  formationId: string | null;
  titre: string;
  periodes: PeriodeDto[];
}

interface LigneTarif {
  formation: FormationDto;
  niveau: number;
  tarif: TarifDto | null;
}

/** Fiche d'une année : contrôle avant ouverture, calendriers et frais d'inscription. */
@Component({
  selector: 'app-annee-detail',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './annee-detail.component.html',
  styleUrls: ['../universite.scss'],
})
export class AnneeDetailComponent implements OnInit {
  detail: AnneeDetailDto | null = null;
  formations: FormationDto[] = [];
  autresAnnees: AnneeDto[] = [];
  tarifs: TarifDto[] = [];
  /** Statuts d'étudiants qui ont leurs propres frais, réglés par l'université. */
  statuts = [STATUT_NORMAL];
  statut = STATUT_NORMAL;
  lignesTarif: LigneTarif[] = [];
  erreur = '';
  erreurSaisie = '';
  enregistrement = false;
  saisieAnnee: AnneeSaisieDto | null = null;
  saisieCalendrier: SaisieCalendrier | null = null;
  saisieTarif: TarifDto | null = null;
  anneeSource = '';
  readonly etats = ETATS_ANNEE;
  readonly periodes = LIBELLES_PERIODE;
  private readonly destroyRef = inject(DestroyRef);

  constructor(readonly scolarite: ScolariteService, private universite: UniversiteService, private finances: FinancesService, private route: ActivatedRoute, private router: Router) {}

  ngOnInit(): void {
    this.route.paramMap
      .pipe(
        switchMap((p) => {
          const id = p.get('id') as string;
          return forkJoin({ detail: this.scolarite.annee(id), formations: this.universite.formations(), annees: this.scolarite.annees() });
        }),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: ({ detail, formations, annees }) => {
          this.formations = formations.filter((f) => !f.archivee);
          this.autresAnnees = annees.filter((a) => a.id !== detail.annee.id);
          this.detail = detail;
          this.chargerTarifs();
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  get modifiable(): boolean {
    return this.scolarite.peutGerer && this.detail?.annee.etat !== 'CLOTUREE';
  }

  get bornes(): BornesAnnee | null {
    return this.saisieAnnee && bornesAnnee(this.saisieAnnee, this.detail?.annee.etat === 'OUVERTE');
  }

  get formationsAuCalendrierCommun(): FormationDto[] {
    const propres = this.detail?.calendriers.map((c) => c.formationId) ?? [];
    return this.formations.filter((f) => !propres.includes(f.id as string));
  }

  periode(calendrier: CalendrierDto, semestre: number, type: TypePeriode): PeriodeDto | undefined {
    return calendrier.periodes.find((p) => p.semestre === semestre && p.type === type);
  }

  // --- Année ---

  ouvrirSaisieAnnee(annee: AnneeDto): void {
    this.fermer();
    this.saisieAnnee = { libelle: annee.libelle, dateDebut: annee.dateDebut, dateFin: annee.dateFin };
  }

  enregistrerAnnee(): void {
    if (this.detail && this.saisieAnnee) {
      this.enregistrer(this.scolarite.modifierAnnee(this.detail.annee.id, this.saisieAnnee));
    }
  }

  changer(annee: AnneeDto, action: 'ouvrir' | 'cloturer' | 'courante'): void {
    const reouverture = annee.etat === 'CLOTUREE';
    const aCorriger = reouverture && !!this.detail?.manques.length;
    const textes = {
      ouvrir: [
        `${reouverture ? 'Rouvrir' : 'Ouvrir'} l'année ${annee.libelle} ?`,
        reouverture ? 'Rouvrir' : 'Ouvrir',
        aCorriger
          ? "Elle repasse d'abord en préparation : corrigez les points signalés en rouge, puis ouvrez-la."
          : 'Les inscriptions deviennent possibles.',
      ],
      cloturer: [`Clôturer l'année ${annee.libelle} ?`, 'Clôturer', 'Ses groupes, ses frais et ses inscriptions ne se modifient plus.'],
      courante: [`Faire de ${annee.libelle} l'année courante ?`, 'Confirmer', 'Elle sera affichée par défaut. Les autres années ouvertes le restent.'],
    }[action];
    executer(confirmer(textes[0], textes[1], textes[2]).pipe(switchMap(() => this.scolarite.changerAnnee(annee.id, action))), (d) => (this.detail = d));
  }

  supprimer(annee: AnneeDto): void {
    executer(
      confirmer(`Supprimer l'année ${annee.libelle} ?`, 'Supprimer').pipe(switchMap(() => this.scolarite.supprimerAnnee(annee.id))),
      () => this.router.navigate(['/universite/annees'])
    );
  }

  reconduire(annee: AnneeDto): void {
    executer(this.scolarite.reconduire(annee.id, this.anneeSource), (d) => {
      this.detail = d;
      this.chargerTarifs();
      Swal.fire({ icon: 'success', title: 'Frais et groupes repris', text: 'Les groupes sont vides. Ce qui existait déjà n’a pas changé.' });
    });
  }

  // --- Calendrier ---

  /** Une formation qui n'a pas encore son calendrier part des dates du calendrier commun. */
  ouvrirCalendrier(formationId: string | null, titre: string): void {
    const source = this.detail?.calendriers.find((c) => c.formationId === formationId) ?? this.detail?.calendriers[0];
    this.fermer();
    this.saisieCalendrier = {
      formationId,
      titre,
      periodes: [1, 2].flatMap((semestre) =>
        (Object.keys(LIBELLES_PERIODE) as TypePeriode[]).map((type) => {
          const p = source && this.periode(source, semestre, type);
          return { semestre, type, debut: p?.debut ?? '', fin: p?.fin ?? '' };
        })
      ),
    };
  }

  choisirFormation(select: HTMLSelectElement): void {
    const formation = this.formations.find((f) => f.id === select.value);
    if (formation) this.ouvrirCalendrier(formation.id as string, formation.intitule);
    select.value = '';
  }

  enregistrerCalendrier(): void {
    if (!this.detail || !this.saisieCalendrier) return;
    const { formationId, periodes } = this.saisieCalendrier;
    if (periodes.some((p) => !!p.debut !== !!p.fin)) {
      this.erreurSaisie = 'Une période a besoin de ses deux dates.';
      return;
    }
    this.enregistrer(this.scolarite.enregistrerCalendrier(this.detail.annee.id, formationId, periodes.filter((p) => p.debut)));
  }

  retirerCalendrier(anneeId: string, calendrier: CalendrierDto): void {
    executer(
      confirmer(`Remettre « ${calendrier.formationIntitule} » au calendrier commun ?`, 'Confirmer').pipe(
        switchMap(() => this.scolarite.supprimerCalendrier(anneeId, calendrier.formationId as string))
      ),
      (d) => (this.detail = d)
    );
  }

  // --- Frais ---

  ouvrirTarif(ligne: LigneTarif): void {
    this.fermer();
    this.saisieTarif = ligne.tarif
      ? { ...ligne.tarif }
      : { formationId: ligne.formation.id as string, niveau: ligne.niveau, montant: 0, minimum: 0, statut: this.statut };
  }

  enregistrerTarif(): void {
    if (!this.detail || !this.saisieTarif) return;
    const id = this.detail.annee.id;
    this.enregistrer(this.scolarite.enregistrerTarif(id, this.saisieTarif).pipe(switchMap(() => this.scolarite.annee(id))), () => this.chargerTarifs());
  }

  afficherTarifs(): void {
    this.fermer();
    this.lignesTarif = this.formations.flatMap((formation) =>
      niveauxDe(formation.nombreSemestres).map((niveau) => ({
        formation, niveau, tarif: this.tarifs.find((t) => t.formationId === formation.id && t.niveau === niveau && t.statut === this.statut) ?? null,
      }))
    );
  }

  private chargerTarifs(): void {
    // Les frais ne sont pas communiqués aux enseignants, ni les réglages à la pédagogie.
    const tarifs = this.detail && (this.scolarite.peutGerer || this.scolarite.peutDecider) ? this.scolarite.tarifs(this.detail.annee.id) : of([]);
    const reglage = this.scolarite.peutGerer ? this.finances.reglage() : of(null);
    forkJoin({ tarifs, reglage }).subscribe({
      next: ({ tarifs: liste, reglage: r }) => {
        this.tarifs = liste;
        this.statuts = [...new Set([...(r?.statuts ?? [STATUT_NORMAL]), ...liste.map((t) => t.statut)])];
        this.afficherTarifs();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  // --- Commun ---

  fermer(): void {
    this.saisieAnnee = null;
    this.saisieCalendrier = null;
    this.saisieTarif = null;
    this.erreurSaisie = '';
  }

  private enregistrer(action: ReturnType<ScolariteService['annee']>, ensuite?: () => void): void {
    this.enregistrement = true;
    this.erreurSaisie = '';
    action.pipe(finalize(() => (this.enregistrement = false))).subscribe({
      next: (d) => {
        this.fermer();
        this.detail = d;
        ensuite?.();
      },
      error: (e: Error) => (this.erreurSaisie = e.message),
    });
  }
}
