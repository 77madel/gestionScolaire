import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, EventEmitter, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { telecharger } from '../telechargement';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { CandidatDto, CandidatsDto, SemestreDiplomeDto, TYPES_DOCUMENT, TypeDocument, Vue, editables, filtrerCandidats } from './diplomes.model';
import { DiplomesService } from './diplomes.service';

/** Étudiants en dernière année : crédits, dossier et quitus, puis édition des documents (EF-DIP-02, 06 et 09). */
@Component({
  selector: 'app-candidats',
  imports: [DatePipe, DecimalPipe, FormsModule, FeatherModule, ChoixAnneeComponent],
  templateUrl: './candidats.component.html',
  styleUrls: ['../universite.scss'],
})
export class CandidatsComponent implements OnInit {
  /** Un modèle manque : la direction va le valider. */
  @Output() modeles = new EventEmitter<void>();
  annee: AnneeDto | null = null;
  formations: FormationDto[] = [];
  formationId = '';
  donnees: CandidatsDto | null = null;
  vue: Vue = 'tous';
  recherche = '';
  coches = new Set<string>();
  type: TypeDocument = 'ATTESTATION';
  /** Semestres acquis ailleurs, pour les étudiants cochés. */
  reconnaissance: { candidats: CandidatDto[]; semestres: { numero: number; choisi: boolean }[]; reference: string; moyenne: number | null } | null = null;
  competences: string | null = null;
  chargement = false;
  occupe = false;
  erreur = '';
  readonly types = TYPES_DOCUMENT;
  readonly listeTypes = Object.keys(TYPES_DOCUMENT) as TypeDocument[];

  constructor(private service: DiplomesService, private universite: UniversiteService, readonly scolarite: ScolariteService) {}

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

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.charger();
  }

  /** garder : après une action, les étudiants cochés le restent. */
  charger(garder = false): void {
    if (!this.annee || !this.formationId) return;
    this.chargement = true;
    this.erreur = '';
    this.reconnaissance = null;
    if (!garder) {
      this.coches.clear();
      this.competences = null;
      this.donnees = null;
    }
    this.service.candidats(this.annee.id, this.formationId).pipe(finalize(() => (this.chargement = false))).subscribe({
      next: (d) => (this.donnees = d),
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  // --- Choix ---

  get affiches(): CandidatDto[] {
    return filtrerCandidats(this.donnees?.candidats ?? [], this.vue, this.recherche);
  }

  /** Seuls les étudiants affichés comptent : rien ne s'édite sans être vu. */
  get choisis(): CandidatDto[] {
    return this.affiches.filter((c) => this.coches.has(c.inscriptionId));
  }

  get imprimables(): CandidatDto[] {
    return editables(this.choisis, this.type);
  }

  get prets(): number {
    return (this.donnees?.candidats ?? []).filter((c) => !c.bloquants.length).length;
  }

  cocher(c: CandidatDto): void {
    if (!this.coches.delete(c.inscriptionId)) this.coches.add(c.inscriptionId);
    this.reconnaissance = null;
  }

  get tousCoches(): boolean {
    return this.affiches.length > 0 && this.choisis.length === this.affiches.length;
  }

  cocherTout(): void {
    const tous = this.tousCoches;
    this.affiches.forEach((c) => (tous ? this.coches.delete(c.inscriptionId) : this.coches.add(c.inscriptionId)));
    this.reconnaissance = null;
  }

  // --- Dossier ---

  get services(): string[] {
    return this.donnees?.candidats[0]?.quitus.map((q) => q.service) ?? [];
  }

  noterQuitus(candidats: CandidatDto[], service: string, donne: boolean): void {
    executer(this.service.noterQuitus(candidats.map((c) => c.inscriptionId), service, donne), () => this.charger(true));
  }

  peutReconnaitre(candidats: CandidatDto[]): boolean {
    return this.scolarite.peut('SEMESTRES_RECONNAITRE') && candidats.some((c) => c.semestres.some((s) => s.reconnaissable));
  }

  ouvrirReconnaissance(): void {
    const candidats = this.choisis;
    const semestres = candidats[0].semestres.map((s) => s.semestre).filter((n) => candidats.every((c) => c.semestres[n - 1].reconnaissable));
    this.reconnaissance = { candidats, semestres: semestres.map((numero) => ({ numero, choisi: false })), reference: '', moyenne: null };
  }

  reconnus(c: CandidatDto): SemestreDiplomeDto[] {
    return c.semestres.filter((s) => s.reconnuId);
  }

  get semestreChoisi(): boolean {
    return !!this.reconnaissance?.semestres.some((s) => s.choisi);
  }

  reconnaitre(): void {
    const r = this.reconnaissance;
    if (!r) return;
    executer(this.service.reconnaitre({ inscriptionIds: r.candidats.map((c) => c.inscriptionId), semestres: r.semestres.filter((s) => s.choisi).map((s) => s.numero), reference: r.reference, moyenne: r.moyenne }),
      () => this.charger(true));
  }

  retirer(c: CandidatDto, s: SemestreDiplomeDto): void {
    confirmer(`Ne plus reconnaître le semestre ${s.semestre} de ${c.prenom} ${c.nom} ?`, 'Retirer')
      .subscribe(() => executer(this.service.retirerReconnaissance(s.reconnuId as string), () => this.charger(true)));
  }

  enregistrerCompetences(): void {
    executer(this.service.decrireCompetences(this.formationId, this.competences ?? ''), () => {
      this.competences = null;
      this.charger(true);
    });
  }

  // --- Édition ---

  editer(): void {
    const lot = this.imprimables;
    const nouveaux = lot.filter((c) => !c.documents.some((d) => d.type === this.type)).length;
    const imprimer = () => {
      this.occupe = true;
      const fin = finalize<Blob>(() => (this.occupe = false));
      telecharger(this.service.editer(this.type, lot.map((c) => c.inscriptionId)).pipe(fin), `${this.type.toLowerCase()}s.pdf`, () => this.charger(true));
    };
    if (!nouveaux) {
      imprimer();
      return;
    }
    confirmer(`Éditer ${nouveaux} ${nouveaux > 1 ? 'documents' : 'document'} ?`, 'Éditer', 'Chaque document reçoit un numéro définitif et entre au registre. Vérifiez d’abord les noms et les dates de naissance.')
      .subscribe(imprimer);
  }
}
