import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, finalize } from 'rxjs';
import Swal from 'sweetalert2';
import {
  DroitEcole, DroitEcoleDto, DroitPersonneDto, DroitPersonneSaisieDto, DroitsEcoleDto, DroitsEcoleService, FORMULAIRE, LIBELLES_ROLE, PersonneDroitsDto, ROLES_REGLABLES, Role, RoleDroitsDto, basculerDroit, confirmer,
  executer,
} from '@core';

/** Ce que chaque rôle, puis chaque personne, peut voir et faire dans l'école. */
@Component({
  selector: 'app-droits-ecole',
  imports: [DatePipe, FORMULAIRE, RouterLink],
  templateUrl: './droits-ecole.component.html',
  styleUrls: ['../_ui-ecole.scss', './droits-ecole.component.scss'],
})
export class DroitsEcoleComponent implements OnInit {
  readonly nomRole = LIBELLES_ROLE;
  readonly Role = Role;
  readonly bases = ROLES_REGLABLES;
  readonly min = new Date().toLocaleDateString('en-CA');
  onglet: 'roles' | 'personnes' = 'roles';
  vue: DroitsEcoleDto | null = null;
  role: RoleDroitsDto | null = null;
  choix: ReadonlySet<DroitEcole> = new Set();
  recherche = '';
  personne: PersonneDroitsDto | null = null;
  saisie: Omit<DroitPersonneSaisieDto, 'droit'> & { droit: DroitEcole | '' } = this.vide();
  envoi = false;
  erreur = '';

  constructor(private service: DroitsEcoleService) {}

  ngOnInit(): void {
    this.service.vue().subscribe({ next: (v) => this.montrer(v), error: (e: Error) => (this.erreur = e.message) });
  }

  get tous(): DroitEcoleDto[] {
    return this.vue?.modules.flatMap((m) => m.droits) ?? [];
  }

  // --- Par rôle ---

  get modifie(): boolean {
    const r = this.role;
    return !!r && (!r.id && r.nom !== null || this.choix.size !== r.droits.length || r.droits.some((d) => !this.choix.has(d)) || r.nom !== this.origine?.nom);
  }

  get nouveau(): boolean {
    return !!this.role && !this.role.id && this.role.nom !== null;
  }

  /** Le rôle tel qu'il est enregistré. */
  private get origine(): RoleDroitsDto | undefined {
    return this.vue?.roles.find((r) => (this.role!.id ? r.id === this.role!.id : r.id === null && r.role === this.role!.role));
  }

  titre(role: RoleDroitsDto): string {
    return role.nom ?? this.nomRole[role.role];
  }

  choisi(role: RoleDroitsDto): boolean {
    return !this.nouveau && role === this.origine;
  }

  choisirRole(role: RoleDroitsDto): void {
    this.role = { ...role };
    this.choix = new Set(role.droits);
  }

  creerRole(): void {
    this.choisirRole({ id: null, nom: '', role: Role.SECRETARIAT, droits: [], modifie: false, personnes: 0 });
    this.partirDe(Role.SECRETARIAT);
  }

  /** Un nouveau rôle part des droits d'un rôle connu, que l'on ajuste ensuite. */
  partirDe(base: Role): void {
    this.role!.role = base;
    this.choix = new Set(this.vue!.roles.find((r) => r.id === null && r.role === base)!.droits);
  }

  basculer(droit: DroitEcole): void {
    this.choix = basculerDroit(this.choix, droit, this.tous);
  }

  toutDecocher(): void {
    this.choix = new Set();
  }

  enregistrer(): void {
    const { id, nom, role } = this.role!;
    if (nom === null) {
      this.executer(this.service.regler(role, [...this.choix]));
      return;
    }
    this.executer(this.service.enregistrerRole(id, { nom: nom.trim(), base: role, droits: [...this.choix] }), (v) => this.choisirRole(v.roles.find((r) => r.nom === nom.trim())!));
  }

  retablir(): void {
    confirmer(`Rendre à « ${this.nomRole[this.role!.role]} » ses droits de départ ?`, 'Rendre').subscribe(() => this.executer(this.service.retablir(this.role!.role)));
  }

  supprimer(): void {
    confirmer(`Supprimer le rôle « ${this.origine!.nom} » ?`, 'Supprimer').subscribe(() => this.executer(this.service.supprimerRole(this.role!.id!)));
  }

  // --- Par personne ---

  get personnes(): PersonneDroitsDto[] {
    const mots = this.recherche.trim().toLowerCase();
    return this.vue!.personnes.filter((p) => !mots || `${p.nom} ${p.login} ${this.rolesDe(p)}`.toLowerCase().includes(mots));
  }

  rolesDe(personne: PersonneDroitsDto): string {
    return [this.rolePrincipal(personne), ...personne.rolesAjoutes.map((r) => this.nomRole[r]), ...personne.rolesCreesAjoutes.map((id) => this.nomCree(id))].join(' + ');
  }

  rolesPossibles(personne: PersonneDroitsDto): Role[] {
    return ROLES_REGLABLES.filter((r) => r !== personne.role || !!personne.roleCreeId);
  }

  rolePrincipal(personne: PersonneDroitsDto): string {
    return personne.roleCreeId ? this.nomCree(personne.roleCreeId) : this.nomRole[personne.role];
  }

  creesPossibles(personne: PersonneDroitsDto): RoleDroitsDto[] {
    return this.vue!.roles.filter((r) => r.id && r.id !== personne.roleCreeId);
  }

  private nomCree(id: string): string {
    return this.vue!.roles.find((r) => r.id === id)?.nom ?? '';
  }

  libelles(personne: PersonneDroitsDto): string[] {
    return this.tous.filter((d) => personne.droits.includes(d.code)).map((d) => d.libelle);
  }

  ouvrir(personne: PersonneDroitsDto): void {
    this.personne = this.personne?.id === personne.id ? null : personne;
    this.saisie = this.vide();
  }

  basculerRole(role: Role): void {
    this.ajouter(this.inverser(this.personne!.rolesAjoutes, role), this.personne!.rolesCreesAjoutes);
  }

  basculerCree(id: string): void {
    this.ajouter(this.personne!.rolesAjoutes, this.inverser(this.personne!.rolesCreesAjoutes, id));
  }

  private inverser<T>(liste: T[], valeur: T): T[] {
    return liste.includes(valeur) ? liste.filter((x) => x !== valeur) : [...liste, valeur];
  }

  private ajouter(roles: Role[], crees: string[]): void {
    // En cas de refus, la case revient à ce qui est enregistré.
    executer(this.service.ajouterRoles(this.personne!.id, roles, crees), (v) => this.montrer(v), () => (this.personne = { ...this.personne! }));
  }

  excepter(): void {
    const { droit, ouvert, jusquAu, motif } = this.saisie;
    this.executer(this.service.excepter(this.personne!.id, { droit: droit as DroitEcole, ouvert, jusquAu: jusquAu || null, motif: motif.trim() }), () => (this.saisie = this.vide()));
  }

  retirer(exception: DroitPersonneDto): void {
    confirmer(exception.ouvert ? 'Ne plus ouvrir ce droit ?' : 'Ne plus fermer ce droit ?', 'Oui', exception.libelle)
      .subscribe(() => this.executer(this.service.retirer(this.personne!.id, exception.droit)));
  }

  private vide(): DroitsEcoleComponent['saisie'] {
    return { droit: '', ouvert: true, jusquAu: null, motif: '' };
  }

  private executer(action: Observable<DroitsEcoleDto>, ensuite: (vue: DroitsEcoleDto) => void = () => undefined): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (v) => {
      this.montrer(v);
      ensuite(v);
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }

  /** Garde le rôle et la personne ouverts. */
  private montrer(vue: DroitsEcoleDto): void {
    this.vue = vue;
    this.choisirRole(vue.roles.find((r) => r.id === (this.role?.id ?? null) && r.role === this.role?.role) ?? vue.roles[0]);
    this.personne = vue.personnes.find((p) => p.id === this.personne?.id) ?? null;
  }
}
