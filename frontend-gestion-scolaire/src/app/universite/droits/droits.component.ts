import { DatePipe, NgTemplateOutlet } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import Swal from 'sweetalert2';
import { FORMULAIRE } from '../formulaire';
import { Role } from '../../core/models/api/enums';
import { aujourdHui, decaler } from '../bornes-dates';
import { confirmer, executer } from '../confirmation';
import { nomRole } from '../securite/securite.model';
import { FormationDto, UniteDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { CompteDroitsDto, Droit, DroitDto, DroitTemporaireDto, DroitTemporaireSaisieDto, DroitsDto, RoleDto, basculer } from './droits.model';
import { DroitsService } from './droits.service';

/** Ce que la scolarité et les responsables pédagogiques peuvent voir et faire. */
@Component({
  selector: 'app-droits',
  imports: [DatePipe, FORMULAIRE, NgTemplateOutlet, RouterLink],
  templateUrl: './droits.component.html',
  styleUrls: ['../universite.scss'],
})
export class DroitsComponent implements OnInit {
  readonly nomRole = nomRole;
  readonly bases = [Role.SECRETARIAT, Role.RESPONSABLE_PEDAGOGIQUE];
  readonly min = aujourdHui();
  readonly max = decaler(aujourdHui(), { mois: 12 });
  vue: DroitsDto | null = null;
  role: RoleDto | null = null;
  choix: ReadonlySet<Droit> = new Set();
  temporaire: DroitTemporaireSaisieDto | null = null;
  unites: UniteDto[] = [];
  formations: FormationDto[] = [];
  /** Compte dont on choisit le périmètre, et ce qui est coché. */
  limite: CompteDroitsDto | null = null;
  coches = new Set<string>();
  envoi = false;
  erreur = '';

  constructor(private service: DroitsService, private universite: UniversiteService) {}

  ngOnInit(): void {
    forkJoin([this.service.vue(), this.universite.unites(), this.universite.formations()]).subscribe({
      next: ([vue, unites, formations]) => {
        this.unites = unites;
        this.formations = formations;
        this.montrer(vue);
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get tous(): DroitDto[] {
    return this.vue?.modules.flatMap((m) => m.droits) ?? [];
  }

  get modifie(): boolean {
    return !!this.role && (this.choix.size !== this.role.droits.length || this.role.droits.some((d) => !this.choix.has(d)));
  }

  get nouveau(): boolean {
    return !!this.role && !this.role.id && this.role.nom !== null;
  }

  titre(role: RoleDto): string {
    return role.nom ?? nomRole(role.base);
  }

  rolesDe(compte: CompteDroitsDto): RoleDto[] {
    return this.vue!.roles.filter((r) => r.nom && r.base === compte.base);
  }

  choisir(role: RoleDto): void {
    this.role = { ...role };
    this.choix = new Set(role.droits);
  }

  creer(): void {
    this.choisir({ id: null, base: Role.SECRETARIAT, nom: '', droits: [], comptes: 0 });
    this.partirDe(Role.SECRETARIAT);
  }

  /** Un nouveau rôle part des droits du rôle de base, que l'on ajuste ensuite. */
  partirDe(base: Role): void {
    this.role!.base = base;
    this.choix = new Set(this.vue!.roles.find((r) => r.nom === null && r.base === base)!.droits);
  }

  basculer(droit: DroitDto): void {
    this.choix = basculer(this.choix, droit, this.tous);
  }

  toutDecocher(): void {
    this.choix = new Set();
  }

  enregistrer(): void {
    const { id, base, nom } = this.role!;
    this.executer(this.service.enregistrer({ id, base, nom: nom?.trim() ?? null, droits: [...this.choix] }), (v) => {
      this.montrer(v, v.roles.find((r) => (nom === null ? r.nom === null && r.base === base : r.nom === nom.trim())));
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }

  supprimer(role: RoleDto): void {
    const base = role.nom === null;
    confirmer(base ? `Rendre à « ${this.titre(role)} » ses droits de départ ?` : `Supprimer le rôle « ${role.nom} » ?`, base ? 'Rendre' : 'Supprimer')
      .subscribe(() => this.executer(this.service.supprimer(role.id!), (v) => this.montrer(v, base ? v.roles.find((r) => r.nom === null && r.base === role.base) : v.roles[0])));
  }

  attribuer(compte: CompteDroitsDto, roleId: string): void {
    executer(this.service.attribuer(compte.id, roleId || null), (v) => this.garder(v), () => (this.vue = { ...this.vue!, comptes: this.vue!.comptes.map((c) => ({ ...c })) }));
  }

  // --- Périmètre ---

  perimetre(compte: CompteDroitsDto): string {
    const noms = [...this.unites.filter((u) => compte.unites.includes(u.id!)), ...this.formations.filter((f) => compte.formations.includes(f.id!))].map((x) => x.intitule);
    return noms.join(', ') || "Toute l'université";
  }

  /** Ce que contient une unité, ou les facultés quand elle est absente. */
  sousUnites(parentId: string | null): UniteDto[] {
    return this.unites.filter((u) => u.parentId === parentId);
  }

  formationsDe(uniteId: string): FormationDto[] {
    return this.formations.filter((f) => f.uniteId === uniteId);
  }

  ouvrirPerimetre(compte: CompteDroitsDto): void {
    this.limite = compte;
    this.coches = new Set([...compte.unites, ...compte.formations]);
  }

  cocher(id: string): void {
    if (!this.coches.delete(id)) this.coches.add(id);
  }

  limiter(): void {
    const contenu = (id: string | null | undefined): boolean => !!id && (this.coches.has(id) || contenu(this.unites.find((u) => u.id === id)?.parentId));
    this.executer(this.service.limiter(this.limite!.id, {
      unites: this.unites.filter((u) => this.coches.has(u.id!) && !contenu(u.parentId)).map((u) => u.id!),
      formations: this.formations.filter((f) => this.coches.has(f.id!) && !contenu(f.uniteId)).map((f) => f.id!),
    }), (v) => {
      this.garder(v);
      this.limite = null;
    });
  }

  donner(): void {
    this.executer(this.service.donner(this.temporaire!), (v) => {
      this.garder(v);
      this.temporaire = null;
    });
  }

  retirer(t: DroitTemporaireDto): void {
    confirmer(`Retirer ce droit à ${t.nom} ?`, 'Retirer', t.droit).subscribe(() => executer(this.service.retirer(t.id), (v) => this.garder(v)));
  }

  private executer(action: ReturnType<DroitsService['vue']>, ensuite: (vue: DroitsDto) => void): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), ensuite);
  }

  /** Met les listes à jour sans perdre les cases en cours de modification. */
  private garder(vue: DroitsDto): void {
    this.vue = vue;
  }

  private montrer(vue: DroitsDto, role = vue.roles[0]): void {
    this.vue = vue;
    this.choisir(role);
  }
}
