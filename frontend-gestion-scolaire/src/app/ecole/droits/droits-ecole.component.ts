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
    return !!this.role && (this.choix.size !== this.role.droits.length || this.role.droits.some((d) => !this.choix.has(d)));
  }

  choisirRole(role: RoleDroitsDto): void {
    this.role = role;
    this.choix = new Set(role.droits);
  }

  basculer(droit: DroitEcole): void {
    this.choix = basculerDroit(this.choix, droit, this.tous);
  }

  enregistrer(): void {
    this.executer(this.service.regler(this.role!.role, [...this.choix]));
  }

  retablir(): void {
    confirmer(`Rendre à « ${this.nomRole[this.role!.role]} » ses droits de départ ?`, 'Rendre').subscribe(() => this.executer(this.service.retablir(this.role!.role)));
  }

  // --- Par personne ---

  get personnes(): PersonneDroitsDto[] {
    const mots = this.recherche.trim().toLowerCase();
    return this.vue!.personnes.filter((p) => !mots || `${p.nom} ${p.login}`.toLowerCase().includes(mots));
  }

  rolesDe(personne: PersonneDroitsDto): string {
    return [personne.role, ...personne.rolesAjoutes].map((r) => this.nomRole[r]).join(' + ');
  }

  rolesPossibles(personne: PersonneDroitsDto): Role[] {
    return ROLES_REGLABLES.filter((r) => r !== personne.role);
  }

  libelles(personne: PersonneDroitsDto): string[] {
    return this.tous.filter((d) => personne.droits.includes(d.code)).map((d) => d.libelle);
  }

  ouvrir(personne: PersonneDroitsDto): void {
    this.personne = this.personne?.id === personne.id ? null : personne;
    this.saisie = this.vide();
  }

  basculerRole(role: Role): void {
    const roles = this.personne!.rolesAjoutes;
    const nouveaux = roles.includes(role) ? roles.filter((r) => r !== role) : [...roles, role];
    // En cas de refus, la case revient à ce qui est enregistré.
    executer(this.service.ajouterRoles(this.personne!.id, nouveaux), (v) => this.montrer(v), () => (this.personne = { ...this.personne! }));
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

  private executer(action: Observable<DroitsEcoleDto>, ensuite: () => void = () => undefined): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (v) => {
      this.montrer(v);
      ensuite();
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }

  /** Garde le rôle et la personne ouverts. */
  private montrer(vue: DroitsEcoleDto): void {
    this.vue = vue;
    this.choisirRole(vue.roles.find((r) => r.role === this.role?.role) ?? vue.roles[0]);
    this.personne = vue.personnes.find((p) => p.id === this.personne?.id) ?? null;
  }
}
