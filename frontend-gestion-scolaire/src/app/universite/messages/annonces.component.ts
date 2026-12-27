import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable, finalize, forkJoin } from 'rxjs';
import Swal from 'sweetalert2';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, executer } from '../confirmation';
import { DroitsService } from '../droits/droits.service';
import { AnneeDto, GroupeDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { FormationDto, UniteDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { AnnonceSaisieDto, AnnonceUniversiteDto, ApercuAnnonceDto, CibleAnnonce } from './messages.model';
import { MessagesService } from './messages.service';

/** Annonces à toute l'université, une faculté, une formation ou un groupe (EF-POR-07). */
@Component({
  selector: 'app-annonces',
  imports: [DatePipe, FormsModule, RouterLink, ChoixAnneeComponent],
  templateUrl: './annonces.component.html',
  styleUrls: ['../universite.scss'],
})
export class AnnoncesComponent implements OnInit {
  annee: AnneeDto | null = null;
  annonces: AnnonceUniversiteDto[] | null = null;
  unites: UniteDto[] = [];
  formations: FormationDto[] = [];
  groupes: GroupeDto[] = [];
  saisie: AnnonceSaisieDto | null = null;
  /** Ce qui partira ; effacé dès que la saisie change, pour ne publier que ce qui a été vérifié. */
  apercu: ApercuAnnonceDto | null = null;
  envoi = false;
  erreur = '';

  constructor(private service: MessagesService, private universite: UniversiteService, private scolarite: ScolariteService, readonly droits: DroitsService) {}

  ngOnInit(): void {
    forkJoin([this.universite.unites(), this.universite.formations()]).subscribe({
      next: ([unites, formations]) => {
        this.unites = unites.filter((u) => !u.archivee);
        this.formations = formations.filter((f) => !f.archivee);
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get limite(): boolean {
    return this.droits.perimetre().length > 0;
  }

  /** Années d'études de la formation choisie. */
  get niveaux(): number[] {
    const semestres = this.formations.find((f) => f.id === this.saisie?.formationId)?.nombreSemestres ?? 0;
    return Array.from({ length: Math.ceil(semestres / 2) }, (_, i) => i + 1);
  }

  get groupesDeLaFormation(): GroupeDto[] {
    return this.groupes.filter((g) => g.formationId === this.saisie?.formationId);
  }

  /** La cible est choisie et il y a un public. */
  get complete(): boolean {
    const s = this.saisie!;
    const cible = { UNIVERSITE: true, UNITE: !!s.uniteId, FORMATION: !!s.formationId, GROUPE: !!s.groupeId }[s.cible];
    return cible && (s.etudiants || s.enseignants);
  }

  charger(annee: AnneeDto): void {
    this.annee = annee;
    this.annonces = null;
    this.saisie = null;
    this.erreur = '';
    forkJoin([this.service.annonces(annee.id), this.scolarite.groupes(annee.id)]).subscribe({
      next: ([annonces, groupes]) => {
        this.annonces = annonces;
        this.groupes = groupes;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  nouvelle(): void {
    this.apercu = null;
    this.saisie = {
      anneeId: this.annee!.id, titre: '', texte: '', cible: 'FORMATION', uniteId: null, formationId: null, niveau: null, groupeId: null,
      etudiants: true, enseignants: false, parEmail: false, parSms: false,
    };
  }

  viser(cible: CibleAnnonce): void {
    Object.assign(this.saisie!, { cible, uniteId: null, formationId: null, niveau: null, groupeId: null });
  }

  choisirFormation(id: string): void {
    Object.assign(this.saisie!, { formationId: id, niveau: null, groupeId: null });
  }

  verifier(): void {
    this.lancer(this.service.apercuAnnonce(this.saisie!), (a) => (this.apercu = a));
  }

  publier(): void {
    this.lancer(this.service.publier(this.saisie!), (a) => {
      this.annonces = [a, ...(this.annonces ?? [])];
      this.saisie = null;
      Swal.fire({ icon: 'success', title: 'Annonce publiée', timer: 1500, showConfirmButton: false });
    });
  }

  retirer(annonce: AnnonceUniversiteDto): void {
    confirmer('Retirer cette annonce ?', 'Retirer', "Elle disparaît de l'application. Les courriels et les SMS déjà partis ne se rattrapent pas.").subscribe(() =>
      executer(this.service.retirer(annonce.id), (a) => (this.annonces = this.annonces!.map((x) => (x.id === a.id ? a : x))))
    );
  }

  private lancer<T>(action: Observable<T>, ensuite: (resultat: T) => void): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), ensuite);
  }
}
