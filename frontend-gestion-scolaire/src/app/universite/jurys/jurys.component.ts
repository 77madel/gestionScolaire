import { DatePipe, NgTemplateOutlet } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { AuthService, Role } from '@core';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { CompteDto, JuryDto, PvResumeDto, STATUTS_JURY, nomSession } from './jurys.model';
import { JurysService } from './jurys.service';
import { RelevesComponent } from './releves.component';

interface Formulaire {
  jury: JuryDto;
  presidentId: string;
  membreIds: string[];
}

/** Jurys d'un semestre pour le personnel ; pour un enseignant, ceux où il siège (EF-JUR-01, 02, 09 et 10). */
@Component({
  selector: 'app-jurys',
  imports: [DatePipe, NgTemplateOutlet, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent, RelevesComponent],
  templateUrl: './jurys.component.html',
  styleUrls: ['../universite.scss'],
})
export class JurysComponent implements OnInit {
  annee: AnneeDto | null = null;
  formations: FormationDto[] = [];
  formationId = '';
  semestre = 1;
  jurys: JuryDto[] | null = null;
  comptes: CompteDto[] = [];
  formulaire: Formulaire | null = null;
  /** Jury dont on choisit la date de publication. */
  publication: { jury: JuryDto; quand: 'maintenant' | 'date'; le: string } | null = null;
  /** PV dont on édite les relevés. */
  releves = '';
  occupe = false;
  chargement = false;
  erreur = '';
  readonly enseignant: boolean;
  readonly statuts = STATUTS_JURY;
  readonly nomSession = nomSession;

  constructor(private service: JurysService, private universite: UniversiteService, readonly scolarite: ScolariteService, private router: Router, auth: AuthService) {
    this.enseignant = auth.sessionValue?.role === Role.ENSEIGNANT;
  }

  ngOnInit(): void {
    if (this.enseignant) {
      this.charger();
      return;
    }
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

  /** Le jury du rattrapage n'apparaît qu'une fois le premier signé. */
  get affiches(): JuryDto[] {
    const jurys = this.jurys ?? [];
    return this.enseignant ? jurys : jurys.filter((j) => j.session === 1 || j.id || jurys[0]?.statut === 'SIGNE');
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
    if (!this.enseignant && (!this.annee || !this.formationId)) return;
    this.chargement = true;
    this.erreur = '';
    this.formulaire = null;
    this.publication = null;
    this.releves = '';
    const error = (e: Error) => {
      this.jurys = null;
      this.erreur = e.message;
    };
    if (this.enseignant) {
      this.service.miens().pipe(finalize(() => (this.chargement = false))).subscribe({ next: (j) => (this.jurys = j), error });
    } else {
      this.service.semestre(this.annee!.id, this.formationId, this.semestre).pipe(finalize(() => (this.chargement = false))).subscribe({
        next: (d) => {
          this.jurys = d.jurys;
          this.comptes = d.comptes;
        },
        error,
      });
    }
  }

  // --- Constitution ---

  /** Le jury du rattrapage reprend d'abord les personnes du premier. */
  constituer(jury: JuryDto): void {
    const modele = jury.id ? jury : (this.jurys?.find((j) => j.session === 1 && j.id) ?? jury);
    this.formulaire = { jury, presidentId: modele.presidentId ?? '', membreIds: [...modele.membreIds] };
  }

  nom(id: string): string {
    return this.comptes.find((c) => c.id === id)?.nom ?? 'Compte désactivé';
  }

  get comptesLibres(): CompteDto[] {
    return this.comptes.filter((c) => c.id !== this.formulaire?.presidentId && !this.formulaire?.membreIds.includes(c.id));
  }

  ajouterMembre(champ: HTMLSelectElement): void {
    if (champ.value) this.formulaire?.membreIds.push(champ.value);
    champ.value = '';
  }

  changerPresident(id: string): void {
    if (!this.formulaire) return;
    this.formulaire.presidentId = id;
    this.formulaire.membreIds = this.formulaire.membreIds.filter((m) => m !== id);
  }

  enregistrer(): void {
    const f = this.formulaire;
    if (!f) return;
    this.occupe = true;
    this.service.constituer({ anneeId: f.jury.anneeId, formationId: f.jury.formationId, semestre: f.jury.semestre, session: f.jury.session, presidentId: f.presidentId, membreIds: f.membreIds })
      .pipe(finalize(() => (this.occupe = false))).subscribe({
        next: (j) => {
          this.remplacer(j);
          this.formulaire = null;
        },
        error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message }),
      });
  }

  // --- Délibération, publication, réouverture ---

  ouvrir(j: JuryDto): void {
    confirmer('Ouvrir la délibération ?', 'Ouvrir', 'Les notes et les règles de calcul ne changeront plus tant que le jury délibère.')
      .subscribe(() => executer(this.service.ouvrir(j.id!), () => this.router.navigate(['/universite/jurys', j.id])));
  }

  preparerPublication(jury: JuryDto): void {
    this.publication = { jury, quand: 'maintenant', le: '' };
  }

  publier(): void {
    const p = this.publication;
    if (!p) return;
    executer(this.service.publier(p.jury.id!, p.quand === 'date' ? p.le : null), (j) => {
      this.remplacer(j);
      this.publication = null;
      Swal.fire({ icon: 'success', title: p.quand === 'date' ? 'Date enregistrée' : 'Résultats publiés', timer: 1500, showConfirmButton: false });
    });
  }

  rouvrir(j: JuryDto): void {
    demanderTexte('Pourquoi rouvrir cette délibération ?', 'Rouvrir', 500, 'Le procès-verbal suivant citera ce motif')
      .pipe(switchMap((motif) => this.service.rouvrir(j.id!, motif)))
      .subscribe({ next: (r) => this.remplacer(r), error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message }) });
  }

  telechargerPv(pv: PvResumeDto): void {
    this.service.telechargerPv(pv);
  }

  private remplacer(jury: JuryDto): void {
    this.jurys = (this.jurys ?? []).map((j) => (j.session === jury.session && j.semestre === jury.semestre && j.formationId === jury.formationId && j.anneeId === jury.anneeId ? jury : j));
  }
}
