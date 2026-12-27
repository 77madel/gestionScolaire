import { Component, OnInit } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { confirmer, demanderTexte } from '../confirmation';
import { EcDto, LIBELLES_NATURE_UE, MaquetteDto, NatureUe, ReglesDto, STATUTS_MAQUETTE, UeDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { ChampsReglesComponent } from '../evaluations/champs-regles.component';
import { SyllabusDto } from '../programmes/programmes.model';
import { ProgrammesService } from '../programmes/programmes.service';
import { SyllabusComponent } from '../programmes/syllabus.component';

/** Contenu d'une maquette : semestres, UE, EC, règles d'évaluation et circuit de validation. */
@Component({
  selector: 'app-maquette-detail',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, ChampsReglesComponent, SyllabusComponent],
  templateUrl: './maquette-detail.component.html',
  styleUrls: ['../universite.scss', './maquette-detail.component.scss'],
})
export class MaquetteDetailComponent implements OnInit {
  maquette: MaquetteDto | null = null;
  erreur = '';
  erreurSaisie = '';
  enregistrement = false;
  /** Un seul formulaire ouvert à la fois. */
  saisieRegles: ReglesDto | null = null;
  /** Exigé quand la maquette est déjà validée. */
  motifRegles = '';
  saisieUe: UeDto | null = null;
  saisieEc: { ueId: string; ec: EcDto } | null = null;
  /** EC dont le programme détaillé est ouvert. */
  programmeOuvert = '';
  readonly statuts = STATUTS_MAQUETTE;
  readonly libellesNature = LIBELLES_NATURE_UE;
  readonly natures = Object.keys(LIBELLES_NATURE_UE) as NatureUe[];

  constructor(readonly universite: UniversiteService, readonly programmes: ProgrammesService, private route: ActivatedRoute, private router: Router) {}

  ngOnInit(): void {
    // La page reste la même quand on passe d'une version à sa copie : l'id est suivi, pas lu une fois.
    this.route.paramMap.pipe(switchMap((p) => this.universite.maquette(p.get('id') as string))).subscribe({
      next: (m) => {
        this.fermer();
        this.maquette = m;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get modifiable(): boolean {
    return this.universite.peutComposer && this.maquette?.statut === 'BROUILLON';
  }

  /** La direction peut encore changer les règles de calcul d'une maquette validée, avec un motif (RG-EVA-12). */
  get reglesDecidables(): boolean {
    return this.universite.peutValider && ['VALIDEE', 'ARCHIVEE'].includes(this.maquette?.statut ?? '');
  }

  fermer(): void {
    this.saisieRegles = null;
    this.saisieUe = null;
    this.saisieEc = null;
    this.programmeOuvert = '';
    this.erreurSaisie = '';
  }

  ouvrirProgramme(ec: EcDto): void {
    const id = this.programmeOuvert === ec.id ? '' : (ec.id as string);
    this.fermer();
    this.programmeOuvert = id;
  }

  noterProgramme(ec: EcDto, programme: SyllabusDto): void {
    ec.syllabus = !!programme.modifieLe;
  }

  get programmesManquants(): number {
    return this.maquette!.semestres.flatMap((s) => s.ues).flatMap((u) => u.ecs).filter((ec) => !ec.syllabus).length;
  }

  /** UE des semestres précédents : celles qui peuvent être exigées. */
  uesPrecedentes(semestre: number): UeDto[] {
    return this.maquette!.semestres.filter((s) => s.numero < semestre).flatMap((s) => s.ues.map((u) => u.ue));
  }

  codes(prerequis: string[]): string {
    return this.maquette!.semestres.flatMap((s) => s.ues).filter((u) => prerequis.includes(u.ue.id as string)).map((u) => u.ue.code).join(', ');
  }

  basculerPrerequis(ue: UeDto, id: string): void {
    ue.prerequis = ue.prerequis.includes(id) ? ue.prerequis.filter((p) => p !== id) : [...ue.prerequis, id];
  }

  ouvrirRegles(regles: ReglesDto): void {
    this.fermer();
    this.saisieRegles = { promotion: regles.promotion, evaluation: { ...regles.evaluation } };
    this.motifRegles = '';
  }

  ouvrirUe(semestre: number, ue?: UeDto): void {
    this.fermer();
    this.saisieUe = ue
      ? { ...ue }
      : { semestre, code: '', intitule: '', nature: 'FONDAMENTALE', credits: 6, groupeOption: null, prerequis: [] };
  }

  ouvrirEc(ueId: string, ec?: EcDto): void {
    this.fermer();
    this.saisieEc = {
      ueId,
      ec: ec ? { ...ec } : { code: '', intitule: '', coefficient: 1, heuresCm: 0, heuresTd: 0, heuresTp: 0, heuresTpe: 0, poidsControleContinu: null },
    };
  }

  enregistrerRegles(): void {
    if (!this.maquette || !this.saisieRegles) return;
    this.enregistrer(this.modifiable ? this.universite.modifierRegles(this.maquette.id, this.saisieRegles)
      : this.universite.deciderRegles(this.maquette.id, this.motifRegles, this.saisieRegles.evaluation));
  }

  enregistrerUe(): void {
    if (!this.maquette || !this.saisieUe) return;
    const groupeOption = this.saisieUe.nature === 'OPTIONNELLE' ? this.saisieUe.groupeOption : null;
    this.enregistrer(this.universite.enregistrerUe(this.maquette.id, { ...this.saisieUe, groupeOption }));
  }

  enregistrerEc(): void {
    if (!this.saisieEc) return;
    this.enregistrer(this.universite.enregistrerEc(this.saisieEc.ueId, this.saisieEc.ec));
  }

  private enregistrer(action: Observable<MaquetteDto>): void {
    this.enregistrement = true;
    this.erreurSaisie = '';
    action.pipe(finalize(() => (this.enregistrement = false))).subscribe({
      next: (m) => {
        this.maquette = m;
        this.fermer();
      },
      error: (e: Error) => (this.erreurSaisie = e.message),
    });
  }

  supprimerUe(ue: UeDto): void {
    this.executer(
      confirmer(`Supprimer l'UE ${ue.code} ?`, 'Supprimer', 'Ses EC seront supprimés aussi.').pipe(
        switchMap(() => this.universite.supprimerUe(ue.id as string))
      )
    );
  }

  supprimerEc(ec: EcDto): void {
    this.executer(
      confirmer(`Supprimer l'EC ${ec.code} ?`, 'Supprimer').pipe(switchMap(() => this.universite.supprimerEc(ec.id as string)))
    );
  }

  soumettre(m: MaquetteDto): void {
    this.executer(
      confirmer('Soumettre la maquette à la direction ?', 'Soumettre', 'Elle ne sera plus modifiable, sauf si la direction la renvoie.').pipe(
        switchMap(() => this.universite.soumettre(m.id))
      )
    );
  }

  valider(m: MaquetteDto): void {
    this.executer(
      confirmer('Valider cette maquette ?', 'Valider', 'Elle sera verrouillée définitivement.').pipe(
        switchMap(() => this.universite.valider(m.id))
      )
    );
  }

  retourner(m: MaquetteDto): void {
    this.executer(
      demanderTexte('Que faut-il corriger ?', 'Renvoyer', 500).pipe(switchMap((motif) => this.universite.retourner(m.id, motif)))
    );
  }

  archiver(m: MaquetteDto): void {
    this.executer(
      confirmer('Archiver cette maquette ?', 'Archiver', 'Elle reste consultable, mais ne sert plus aux nouvelles promotions.').pipe(
        switchMap(() => this.universite.archiverMaquette(m.id))
      )
    );
  }

  dupliquer(m: MaquetteDto): void {
    demanderTexte('Pour quelle promotion ?', 'Dupliquer', 40, 'Ex. 2027-2028')
      .pipe(switchMap((promotion) => this.universite.dupliquerMaquette(m.id, promotion)))
      .subscribe({
        next: (copie) => this.router.navigate(['/universite/maquettes', copie.id]),
        error: (e: Error) => this.refus(e),
      });
  }

  supprimer(m: MaquetteDto): void {
    confirmer('Supprimer ce brouillon ?', 'Supprimer', 'Toutes ses UE seront supprimées.')
      .pipe(switchMap(() => this.universite.supprimerMaquette(m.id)))
      .subscribe({
        next: () => this.router.navigate(['/universite/maquettes'], { queryParams: { formation: m.formation.id } }),
        error: (e: Error) => this.refus(e),
      });
  }

  imprimer(): void {
    window.print();
  }

  private executer(action: Observable<MaquetteDto>): void {
    this.fermer();
    action.subscribe({ next: (m) => (this.maquette = m), error: (e: Error) => this.refus(e) });
  }

  private refus(e: Error): void {
    Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message });
  }
}
